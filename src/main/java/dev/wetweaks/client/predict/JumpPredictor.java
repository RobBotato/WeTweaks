package dev.wetweaks.client.predict;

import dev.wetweaks.client.ice.ModernIcePhysics;
import dev.wetweaks.mixins.EntityAccessor;
import dev.wetweaks.client.WeTweaksConfig;
import dev.wetweaks.client.onlyplace.OnlyPlaceSpots;
import dev.wetweaks.client.onlyplace.Spot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.CobwebBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.SlimeBlock;
import net.minecraft.block.SoulSandBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.entity.living.effect.StatusEffect;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.phys.AABB;

/**
 * Predicts the local player's next landings in 1.8.9 while jump is held with NoJumpDelay on,
 * assuming the current inputs (movement keys, sneak, sprint key, aim) stay the same.
 *
 * <p>It is a copy of vanilla 1.8.9's own per-tick movement, in vanilla's order, run on a
 * scratch copy of the player's state. Nothing is reimplemented from wikis: every step below
 * names the vanilla method it mirrors (Feather names; MCP in brackets), and the world is
 * queried through the game's own {@link Level#getCollisions} and block properties, so slabs,
 * stairs, fences, ice, slime and soul sand behave exactly as they do in game.
 *
 * <p>Per tick, as LocalPlayer.mobTick() runs it:
 * <ol>
 *   <li>LocalPlayer.mobTick: sprint starts/stops (stops on a wall hit);</li>
 *   <li>LivingEntity.mobTick: velocity deadzone (0.005), then the jump (NJD: fires on any
 *       tick that starts on the ground);</li>
 *   <li>LivingEntity.moveRelative [moveEntityWithHeading]: acceleration, Entity.move, gravity,
 *       drag and friction;</li>
 *   <li>Player.mobTick: air acceleration for the next tick (sprint applies one tick late).</li>
 * </ol>
 *
 * <p>Situations it doesn't model (water, lava, ladders, vines, flying, riding, unloaded chunks)
 * make it return null, so callers fall back to the non-predictive behaviour.
 */
public final class JumpPredictor {
    /** Longest flight searched for; a sprint jump off a cliff can take a while. */
    private static final int MAX_TICKS = 80;

    private JumpPredictor() {}

    /**
     * @param ticksUntilJump  ticks from now until the next jump fires (the landing tick, counted
     *                        from the tick after the current one)
     * @param landingSurface  collision box of the surface landed on (null if none found)
     * @param nextAirtime     airtime in ticks of the jump fired on that landing, until the jump
     *                        after it fires; -1 if it doesn't land within the search limit
     */
    public record Prediction(int ticksUntilJump, AABB landingSurface, int nextAirtime) {}

    /** Null when the player isn't airborne or the situation isn't predictable. */
    public static Prediction predict(LocalPlayer player) {
        if (player == null || player.onGround || !isPredictable(player)) return null;
        Sim sim = new Sim(player);
        int firstJump = -1;
        AABB surface = null;
        for (int tick = 1; tick <= MAX_TICKS; tick++) {
            boolean jumped = sim.tick();
            if (sim.aborted) return null;
            if (!jumped) continue;
            if (firstJump < 0) {
                firstJump = tick;
                surface = sim.jumpSurface;
            } else {
                return new Prediction(firstJump, surface, tick - firstJump);
            }
        }
        return firstJump < 0 ? null : new Prediction(firstJump, surface, -1);
    }

    private static boolean isPredictable(LocalPlayer p) {
        return p.input != null && p.vehicle == null && !p.abilities.flying && !p.isSpectator()
                && !p.isInWater() && !p.isInLava() && !p.isClimbing();
    }

    /** Scratch copy of the player's movement state, stepped one vanilla tick at a time. */
    private static final class Sim {
        private final LocalPlayer player;
        private final Level world;

        // constant inputs and attributes
        private final float sideways;
        private final float forward;
        private final boolean sneaking;
        private final boolean sprintKeyDown;
        private final boolean canSprint;
        private final float yaw;
        private final float stepHeight;
        private final float walkSpeed;
        private final float sprintSpeed;
        private final double jumpVelocity;

        // evolving state
        private AABB box;
        private double x, y, z;
        private double vx, vy, vz;
        private boolean onGround;
        private boolean collidingHorizontally;
        private boolean sprinting;
        private float speedInAir;
        private boolean inCobweb;
        /** Modern Ice's supporting-block memory, stepped with the sim; null when Modern Ice is off. */
        private ModernIcePhysics.Support iceSupport;
        /**
         * Empty OnlyPlace spots treated as normal full blocks ("Predict Spots As Placed"); empty when
         * that's off. Spots the player overlaps are left out (nothing could be placed there).
         */
        private final Set<BlockPos> filled = new HashSet<>();

        boolean aborted;
        /** Surface currently stood on, found when a move lands; cleared once airborne. */
        private AABB landingSurface;
        /** Surface the most recent jump fired from. */
        AABB jumpSurface;

        Sim(LocalPlayer p) {
            this.player = p;
            this.world = p.world;
            this.sideways = p.input.movementSideways;
            this.forward = p.input.movementForward;
            this.sneaking = p.isSneaking();
            this.sprintKeyDown = Minecraft.getInstance().options.keySprint.isDown();
            this.canSprint = (p.getFoodData().getFoodLevel() > 6.0F || p.abilities.canFly)
                    && !p.hasItemInUse() && !p.hasStatusEffect(StatusEffect.BLINDNESS);
            this.yaw = p.yRot;
            this.stepHeight = p.stepHeight;

            // getSpeed() is the movement-speed attribute; sprinting multiplies it by 1.3.
            float current = p.getSpeed();
            boolean sprintingNow = p.isSprinting();
            this.walkSpeed = sprintingNow ? (float) (current / 1.3) : current;
            this.sprintSpeed = sprintingNow ? current : (float) (current * 1.3);

            // LivingEntity.jump: 0.42F, plus 0.1F per Jump Boost level.
            double jv = 0.42F;
            if (p.hasStatusEffect(StatusEffect.JUMP_BOOST)) {
                jv += (p.getEffectInstance(StatusEffect.JUMP_BOOST).getAmplifier() + 1) * 0.1F;
            }
            this.jumpVelocity = jv;

            this.box = p.getBoundingBox();
            this.x = p.x;
            this.y = p.y;
            this.z = p.z;
            this.vx = p.velocityX;
            this.vy = p.velocityY;
            this.vz = p.velocityZ;
            this.onGround = p.onGround;
            this.collidingHorizontally = p.collidingHorizontally;
            this.sprinting = sprintingNow;
            this.speedInAir = p.speedInAir;
            this.inCobweb = ((EntityAccessor) p).wetweaks$isInCobweb();
            this.iceSupport = ModernIcePhysics.appliesTo(p) ? ModernIcePhysics.state(world).copy() : null;
            if (WeTweaksConfig.OnlyPlace.INSTANCE.getPredictSpotsPlaced()) {
                for (Spot s : OnlyPlaceSpots.INSTANCE.spotsHere()) {
                    if (s.getDimension() != p.dimension) continue;
                    BlockPos pos = new BlockPos(s.getX(), s.getY(), s.getZ());
                    if (!world.getBlockState(pos).getBlock().canBeReplaced(world, pos)) continue;
                    if (intersects(pos, box)) continue;
                    filled.add(pos);
                }
            }
        }

        /** One full player tick. Returns true if the jump fired on this tick. */
        boolean tick() {
            // LocalPlayer.mobTick: sprint start/stop.
            if (!sprinting && forward >= 0.8F && canSprint && sprintKeyDown) sprinting = true;
            if (sprinting && (forward < 0.8F || collidingHorizontally || !canSprint)) sprinting = false;

            // LivingEntity.mobTick: deadzone.
            if (Math.abs(vx) < 0.005) vx = 0.0;
            if (Math.abs(vy) < 0.005) vy = 0.0;
            if (Math.abs(vz) < 0.005) vz = 0.0;

            // LivingEntity.mobTick: jump (held, NJD keeps the cooldown at 0).
            boolean jumped = false;
            if (onGround) {
                jumpSurface = landingSurface;
                jump();
                jumped = true;
            }

            // LivingEntity.mobTick: travel, with the input that LocalPlayer copied in, times 0.98F.
            travel(sideways * 0.98F, forward * 0.98F);

            // Player.mobTick, after travel: air acceleration used by the next tick.
            speedInAir = 0.02F;
            if (sprinting) speedInAir = (float) (speedInAir + 0.02F * 0.3);
            return jumped;
        }

        /** LivingEntity.jump. */
        private void jump() {
            vy = jumpVelocity;
            if (sprinting) {
                float f = yaw * (float) (Math.PI / 180.0);
                vx = vx - MathHelper.sin(f) * 0.2F;
                vz = vz + MathHelper.cos(f) * 0.2F;
            }
        }

        /** LivingEntity.moveRelative [moveEntityWithHeading], land branch. */
        private void travel(float side, float fwd) {
            float friction = 0.91F;
            if (onGround) friction = slipperinessBelow() * 0.91F;
            float accelScale = 0.16277136F / (friction * friction * friction);
            float accel = onGround ? (sprinting ? sprintSpeed : walkSpeed) * accelScale : speedInAir;
            updateVelocity(side, fwd, accel);

            move(vx, vy, vz);
            if (aborted) return;

            BlockPos column = new BlockPos((int) x, 0, (int) z);
            if (!world.isChunkLoaded(column) || !world.getChunk(column).isLoaded()) {
                aborted = true; // vanilla switches to a fake fall in unloaded chunks
                return;
            }
            vy -= 0.08;
            vy *= 0.98F;
            vx *= friction;
            vz *= friction;
        }

        private float slipperinessBelow() {
            BlockPos pos = new BlockPos(MathHelper.floor(x), MathHelper.floor(box.minY) - 1, MathHelper.floor(z));
            float vanilla = filled.contains(pos) ? ModernIcePhysics.NORMAL : world.getBlockState(pos).getBlock().slipperiness;
            // Modern Ice: the same supporting-block lookup the real movement uses.
            return iceSupport == null ? vanilla : ModernIcePhysics.pick(world, iceSupport, x, y, z, vanilla, filled);
        }

        /** Level.getCollisions, plus a full-block box for each filled spot touching {@code area}. */
        private List<AABB> collisions(AABB area) {
            List<AABB> list = world.getCollisions(player, area);
            if (filled.isEmpty()) return list;
            list = new ArrayList<>(list);
            for (BlockPos f : filled) {
                if (intersects(f, area)) {
                    list.add(new AABB(f.getX(), f.getY(), f.getZ(), f.getX() + 1, f.getY() + 1, f.getZ() + 1));
                }
            }
            return list;
        }

        private static boolean intersects(BlockPos f, AABB a) {
            return f.getX() + 1 > a.minX && f.getX() < a.maxX && f.getY() + 1 > a.minY && f.getY() < a.maxY
                    && f.getZ() + 1 > a.minZ && f.getZ() < a.maxZ;
        }

        /** Entity.updateVelocity [moveFlying]. */
        private void updateVelocity(float side, float fwd, float scale) {
            float f = side * side + fwd * fwd;
            if (f < 1.0E-4F) return;
            f = MathHelper.sqrt(f);
            if (f < 1.0F) f = 1.0F;
            f = scale / f;
            side *= f;
            fwd *= f;
            float sin = MathHelper.sin(yaw * (float) Math.PI / 180.0F);
            float cos = MathHelper.cos(yaw * (float) Math.PI / 180.0F);
            vx += side * cos - fwd * sin;
            vz += fwd * cos + side * sin;
        }

        /** Entity.move [moveEntity], player-relevant parts. */
        private void move(double dx, double dy, double dz) {
            if (inCobweb) {
                inCobweb = false;
                dx *= 0.25;
                dy *= 0.05F;
                dz *= 0.25;
                vx = 0.0;
                vy = 0.0;
                vz = 0.0;
            }

            double wantX = dx, wantY = dy, wantZ = dz;
            boolean sneakClip = onGround && sneaking;
            if (sneakClip) {
                double step = 0.05;
                while (dx != 0.0 && collisions(box.moved(dx, -1.0, 0.0)).isEmpty()) {
                    dx = shrink(dx, step);
                    wantX = dx;
                }
                while (dz != 0.0 && collisions(box.moved(0.0, -1.0, dz)).isEmpty()) {
                    dz = shrink(dz, step);
                    wantZ = dz;
                }
                while (dx != 0.0 && dz != 0.0 && collisions(box.moved(dx, -1.0, dz)).isEmpty()) {
                    dx = shrink(dx, step);
                    wantX = dx;
                    dz = shrink(dz, step);
                    wantZ = dz;
                }
            }

            List<AABB> list = collisions(box.expandTowards(dx, dy, dz));
            AABB original = box;

            // Y first, against the footprint the tick started with. On an edge landing this is the
            // box that catches you even though the X/Z move below slides you past its edge.
            AABB yStop = null;
            for (AABB c : list) {
                double clipped = c.intersectY(box, dy);
                if (clipped != dy) yStop = c;
                dy = clipped;
            }
            box = box.moved(0.0, dy, 0.0);
            boolean canStep = onGround || wantY != dy && wantY < 0.0;
            for (AABB c : list) dx = c.intersectX(box, dx);
            box = box.moved(dx, 0.0, 0.0);
            for (AABB c : list) dz = c.intersectZ(box, dz);
            box = box.moved(0.0, 0.0, dz);

            if (stepHeight > 0.0F && canStep && (wantX != dx || wantZ != dz)) {
                double plainX = dx, plainY = dy, plainZ = dz;
                AABB plainBox = box;
                AABB plainYStop = yStop;
                box = original;
                dx = wantX;
                dy = stepHeight;
                dz = wantZ;
                List<AABB> list2 = collisions(box.expandTowards(dx, dy, dz));

                // Variant A: rise measured against the box swept horizontally.
                AABB a = box;
                AABB aSwept = a.expandTowards(dx, 0.0, dz);
                double aUp = dy;
                for (AABB c : list2) aUp = c.intersectY(aSwept, aUp);
                a = a.moved(0.0, aUp, 0.0);
                double aX = dx;
                for (AABB c : list2) aX = c.intersectX(a, aX);
                a = a.moved(aX, 0.0, 0.0);
                double aZ = dz;
                for (AABB c : list2) aZ = c.intersectZ(a, aZ);
                a = a.moved(0.0, 0.0, aZ);

                // Variant B: rise measured against the unmoved box.
                AABB b = box;
                double bUp = dy;
                for (AABB c : list2) bUp = c.intersectY(b, bUp);
                b = b.moved(0.0, bUp, 0.0);
                double bX = dx;
                for (AABB c : list2) bX = c.intersectX(b, bX);
                b = b.moved(bX, 0.0, 0.0);
                double bZ = dz;
                for (AABB c : list2) bZ = c.intersectZ(b, bZ);
                b = b.moved(0.0, 0.0, bZ);

                if (aX * aX + aZ * aZ > bX * bX + bZ * bZ) {
                    dx = aX;
                    dz = aZ;
                    dy = -aUp;
                    box = a;
                } else {
                    dx = bX;
                    dz = bZ;
                    dy = -bUp;
                    box = b;
                }
                yStop = null;
                for (AABB c : list2) {
                    double clipped = c.intersectY(box, dy);
                    if (clipped != dy) yStop = c;
                    dy = clipped;
                }
                box = box.moved(0.0, dy, 0.0);

                if (plainX * plainX + plainZ * plainZ >= dx * dx + dz * dz) {
                    dx = plainX;
                    dy = plainY;
                    dz = plainZ;
                    box = plainBox;
                    yStop = plainYStop;
                }
            }

            // setPositionFromShape
            double startX = x, startZ = z;
            x = (box.minX + box.maxX) / 2.0;
            y = box.minY;
            z = (box.minZ + box.maxZ) / 2.0;

            collidingHorizontally = wantX != dx || wantZ != dz;
            boolean collidingVertically = wantY != dy;
            onGround = collidingVertically && wantY < 0.0;

            // Block under the feet, as vanilla picks it (fences/walls count from below).
            BlockPos feet = new BlockPos(MathHelper.floor(x), MathHelper.floor(y - 0.2F), MathHelper.floor(z));
            // A filled spot is a normal block (null here: not slime, not a fence).
            Block block = filled.contains(feet) ? null : world.getBlockState(feet).getBlock();
            if (block != null && block.getMaterial() == Material.AIR && !filled.contains(feet.down())) {
                Block below = world.getBlockState(feet.down()).getBlock();
                if (below instanceof FenceBlock || below instanceof WallBlock || below instanceof FenceGateBlock) {
                    block = below;
                }
            }

            if (wantX != dx) vx = 0.0;
            if (wantZ != dz) vz = 0.0;

            // Block.beforeCollision [onLanded]: zeroes vertical speed; slime bounces instead.
            if (wantY != dy) {
                if (block instanceof SlimeBlock && !sneaking) {
                    if (vy < 0.0) vy = -vy;
                } else {
                    vy = 0.0;
                }
            }

            // Block.onSteppedOn [onEntityCollidedWithBlock(world,pos,entity)]: only slime moves you.
            if (!sneakClip && onGround && block instanceof SlimeBlock && Math.abs(vy) < 0.1 && !sneaking) {
                double d = 0.4 + Math.abs(vy) * 0.2;
                vx *= d;
                vz *= d;
            }

            checkBlockCollisions();

            // Modern Ice: Entity.checkSupportingBlock at the end of the move.
            if (iceSupport != null) iceSupport.update(world, player, box, onGround, x, y, z, x - startX, z - startZ, filled);

            if (onGround && landingSurface == null) landingSurface = yStop != null ? yStop : findSurface();
            else if (!onGround) landingSurface = null;
        }

        private static double shrink(double d, double step) {
            if (d < step && d >= -step) return 0.0;
            return d > 0.0 ? d - step : d + step;
        }

        /** Entity.checkBlockCollisions [doBlockCollisions]: soul sand and cobwebs; liquids/climbables abort. */
        private void checkBlockCollisions() {
            BlockPos min = new BlockPos(box.minX + 0.001, box.minY + 0.001, box.minZ + 0.001);
            BlockPos max = new BlockPos(box.maxX - 0.001, box.maxY - 0.001, box.maxZ - 0.001);
            if (!world.isAreaLoaded(min, max)) return;
            for (int i = min.getX(); i <= max.getX(); i++) {
                for (int j = min.getY(); j <= max.getY(); j++) {
                    for (int k = min.getZ(); k <= max.getZ(); k++) {
                        Block block = world.getBlockState(new BlockPos(i, j, k)).getBlock();
                        if (block instanceof SoulSandBlock) {
                            vx *= 0.4;
                            vz *= 0.4;
                        } else if (block instanceof CobwebBlock) {
                            inCobweb = true;
                        } else if (block.getMaterial().isLiquid() || block instanceof LadderBlock || block instanceof VineBlock) {
                            aborted = true;
                        }
                    }
                }
            }
        }

        /**
         * Fallback when no single box clipped the fall (shouldn't normally happen): the collision box
         * under the current footprint with its top at the feet and the most overlap.
         */
        private AABB findSurface() {
            List<AABB> below = collisions(box.expandTowards(0.0, -0.01, 0.0));
            AABB best = null;
            double bestArea = 0.0;
            for (AABB c : below) {
                if (Math.abs(c.maxY - box.minY) > 1.0E-6) continue;
                double w = Math.min(c.maxX, box.maxX) - Math.max(c.minX, box.minX);
                double d = Math.min(c.maxZ, box.maxZ) - Math.max(c.minZ, box.minZ);
                if (w <= 0.0 || d <= 0.0) continue;
                if (w * d > bestArea) {
                    bestArea = w * d;
                    best = c;
                }
            }
            return best;
        }
    }
}
