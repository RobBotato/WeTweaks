package dev.wetweaks.client.ice;

import dev.wetweaks.client.WeTweaksConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/**
 * Modern Ice: which block's slipperiness counts while the local player is on the ground, the way
 * Minecraft 1.20+ picks it.
 *
 * <p>1.8.9 reads the block under the centre of the player (x, floor(minY) - 1, z), so once the
 * centre passes the edge of an ice block the player gets normal friction while still standing on
 * the ice. 1.20+ remembers the "supporting block" after every move (Entity.checkSupportingBlock:
 * the colliding block right under the feet closest to the player's position, falling back to the
 * footprint before this move's horizontal part) and reads friction at that block's x/z, at
 * y = floor(y - 0.500001F) (Entity.getOnPos), or at the block itself for walls and fence gates.
 *
 * <p>Only ice-level slipperiness (ice, packed ice) switches to the modern lookup: when either the
 * 1.8.9 block or the modern block is that slippery, the modern one wins; otherwise 1.8.9's value is
 * kept, so slime and normal blocks are unchanged. Friction timing (read once before the move) is
 * already the same in 1.8.9 and modern versions.
 */
public final class ModernIcePhysics {
    private static final float ICE = 0.98F;
    /** Slipperiness of a normal block (Block's default). */
    public static final float NORMAL = 0.6F;

    private ModernIcePhysics() {}

    /** Supporting-block memory, the 1.20+ Entity fields mainSupportingBlockPos and onGroundNoBlocks. */
    public static final class Support {
        public BlockPos block;
        public boolean noBlocks;

        public Support copy() {
            Support s = new Support();
            s.block = block;
            s.noBlocks = noBlocks;
            return s;
        }

        /** Entity.checkSupportingBlock, after a move. {@code moveX/moveZ}: the move actually made. */
        public void update(Level world, Entity entity, AABB box, boolean onGround,
                           double x, double y, double z, double moveX, double moveZ) {
            update(world, entity, box, onGround, x, y, z, moveX, moveZ, Collections.emptySet());
        }

        /**
         * As above, with {@code filled}: empty positions to treat as normal full blocks (the jump
         * predictor's "Predict Spots As Placed").
         */
        public void update(Level world, Entity entity, AABB box, boolean onGround,
                           double x, double y, double z, double moveX, double moveZ, Set<BlockPos> filled) {
            if (!onGround) {
                noBlocks = false;
                block = null;
                return;
            }
            AABB feet = new AABB(box.minX, box.minY - 1.0E-6, box.minZ, box.maxX, box.minY, box.maxZ);
            BlockPos found = findSupporting(world, entity, feet, x, y, z, filled);
            if (found != null || noBlocks) {
                block = found;
            } else {
                found = findSupporting(world, entity, feet.moved(-moveX, 0.0, -moveZ), x, y, z, filled);
                block = found;
            }
            noBlocks = found == null;
        }
    }

    private static final Support STATE = new Support();
    private static Level stateWorld;

    /** Modern Ice applies to this entity's ground movement right now. */
    public static boolean appliesTo(Entity entity) {
        if (!WeTweaksConfig.ModernIce.INSTANCE.getEnabled()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (entity != mc.player) return false;
        LocalPlayer p = (LocalPlayer) entity;
        return p.world != null && !p.noClip && p.vehicle == null && !p.abilities.flying;
    }

    /** The local player's supporting-block memory (fresh after a world change). */
    public static Support state(Level world) {
        if (world != stateWorld) {
            stateWorld = world;
            STATE.block = null;
            STATE.noBlocks = false;
        }
        return STATE;
    }

    /** After the local player's Entity.move: remember the supporting block. */
    public static void afterMove(Entity entity, double moveX, double moveZ) {
        if (!appliesTo(entity)) return;
        state(entity.world).update(entity.world, entity, entity.getBoundingBox(), entity.onGround,
                entity.x, entity.y, entity.z, moveX, moveZ);
    }

    /** Slipperiness for the local player's ground friction, given the 1.8.9 value. */
    public static float slipperiness(Entity entity, float vanilla) {
        if (!appliesTo(entity) || !entity.onGround) return vanilla;
        return pick(entity.world, state(entity.world), entity.x, entity.y, entity.z, vanilla, Collections.emptySet());
    }

    /** The modern block's slipperiness when either it or the 1.8.9 one is ice; else the 1.8.9 one. */
    public static float pick(Level world, Support support, double x, double y, double z, float vanilla,
                             Set<BlockPos> filled) {
        BlockPos pos = frictionPos(world, support.block, x, y, z, filled);
        if (!world.isChunkLoaded(pos)) return vanilla;
        float modern = filled.contains(pos) ? NORMAL : world.getBlockState(pos).getBlock().slipperiness;
        return vanilla >= ICE || modern >= ICE ? modern : vanilla;
    }

    /** Entity.getBlockPosBelowThatAffectsMyMovement = getOnPos(0.500001F). */
    private static BlockPos frictionPos(Level world, BlockPos supporting, double x, double y, double z,
                                        Set<BlockPos> filled) {
        int belowY = MathHelper.floor(y - (double) 0.500001F);
        if (supporting == null) return new BlockPos(MathHelper.floor(x), belowY, MathHelper.floor(z));
        if (filled.contains(supporting)) return new BlockPos(supporting.getX(), belowY, supporting.getZ());
        Block block = world.getBlockState(supporting).getBlock();
        if (block instanceof WallBlock || block instanceof FenceGateBlock) return supporting;
        return new BlockPos(supporting.getX(), belowY, supporting.getZ());
    }

    /**
     * CollisionGetter.findSupportingBlock: of the blocks whose collision touches {@code area}, the
     * one whose centre is closest to (x, y, z); ties go to the greater position (y, then z, then x).
     */
    private static BlockPos findSupporting(Level world, Entity entity, AABB area, double x, double y, double z,
                                           Set<BlockPos> filled) {
        int minX = MathHelper.floor(area.minX - 1.0E-7) - 1;
        int maxX = MathHelper.floor(area.maxX + 1.0E-7) + 1;
        int minY = MathHelper.floor(area.minY - 1.0E-7) - 1;
        int maxY = MathHelper.floor(area.maxY + 1.0E-7) + 1;
        int minZ = MathHelper.floor(area.minZ - 1.0E-7) - 1;
        int maxZ = MathHelper.floor(area.maxZ + 1.0E-7) + 1;
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        List<AABB> boxes = new ArrayList<>(2);
        for (int by = minY; by <= maxY; by++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                for (int bx = minX; bx <= maxX; bx++) {
                    BlockPos pos = new BlockPos(bx, by, bz);
                    if (!world.isChunkLoaded(pos)) continue;
                    if (filled.contains(pos)) {
                        if (!(bx + 1 > area.minX && bx < area.maxX && by + 1 > area.minY && by < area.maxY
                                && bz + 1 > area.minZ && bz < area.maxZ)) continue;
                    } else {
                        BlockState state = world.getBlockState(pos);
                        boxes.clear();
                        state.getBlock().addCollisions(world, pos, state, area, boxes, entity);
                        if (boxes.isEmpty()) continue;
                    }
                    double dx = bx + 0.5 - x, dy = by + 0.5 - y, dz = bz + 0.5 - z;
                    double dist = dx * dx + dy * dy + dz * dz;
                    if (dist < bestDist || (dist == bestDist && (best == null || compare(best, pos) < 0))) {
                        best = pos;
                        bestDist = dist;
                    }
                }
            }
        }
        return best;
    }

    /** Vec3i.compareTo in modern versions: y, then z, then x. */
    private static int compare(BlockPos a, BlockPos b) {
        if (a.getY() != b.getY()) return a.getY() - b.getY();
        if (a.getZ() != b.getZ()) return a.getZ() - b.getZ();
        return a.getX() - b.getX();
    }
}
