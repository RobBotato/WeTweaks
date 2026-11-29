package dev.wetweaks.client.onlyplace;

import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.item.BannerItem;
import net.minecraft.item.BedItem;
import net.minecraft.item.BlockItem;
import net.minecraft.item.CropItem;
import net.minecraft.item.DoorItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PlaceableItem;
import net.minecraft.item.RedstoneItem;
import net.minecraft.item.SeedsItem;
import net.minecraft.item.SignItem;
import net.minecraft.item.SkullItem;
import net.minecraft.util.math.Direction;
import net.minecraft.world.HitResult;
import net.minecraft.world.level.Level;

/**
 * OnlyPlace's one decision: may this block placement happen? Only placements are judged; every
 * other right-click (eating, chests, doors, bows, pearls) is never touched.
 *
 * <p>Where a placement lands, per 1.8.9's {@code useOn} of each placeable item (checked in bytecode):
 * the clicked block if it can be replaced (air, water, tall grass, 1-layer snow), otherwise the
 * block in front of the clicked face. Signs, banners, seeds and carrots/potatoes always use the
 * block in front. Beds count their foot block.
 *
 * <p>Not covered: lily pads (placed by aiming at water, a different code path).
 */
public final class OnlyPlaceGate {
    private OnlyPlaceGate() {}

    /** Items whose right-click on a block face puts a block into the world. */
    public static boolean isPlaceable(ItemStack stack) {
        if (stack == null) return false;
        Item item = stack.getItem();
        return item instanceof BlockItem || item instanceof PlaceableItem || item instanceof SignItem
                || item instanceof DoorItem || item instanceof BedItem || item instanceof RedstoneItem
                || item instanceof SkullItem || item instanceof SeedsItem || item instanceof CropItem;
    }

    /** The block a placement on this face would fill. */
    public static BlockPos target(Level world, BlockPos clicked, Direction face, ItemStack stack) {
        Item item = stack.getItem();
        boolean alwaysInFront = item instanceof SignItem || item instanceof BannerItem
                || item instanceof SeedsItem || item instanceof CropItem;
        if (!alwaysInFront && world.getBlockState(clicked).getBlock().canBeReplaced(world, clicked)) {
            return clicked;
        }
        return clicked.offset(face);
    }

    /** Whether the spot is on the current world's list (in the player's dimension). */
    public static boolean whitelisted(BlockPos spot) {
        String world = OnlyPlaceSpots.INSTANCE.currentWorld();
        Minecraft mc = Minecraft.getInstance();
        if (world == null || mc.player == null) return false;
        return OnlyPlaceSpots.INSTANCE.find(world, spot.getX(), spot.getY(), spot.getZ(), mc.player.dimension) != null;
    }

    /** True when OnlyPlace is on and this placement isn't into a listed spot. */
    public static boolean blocks(Level world, ItemStack stack, BlockPos clicked, Direction face) {
        if (!WeTweaksConfig.OnlyPlace.INSTANCE.getEnabled() || !isPlaceable(stack)) return false;
        return !whitelisted(target(world, clicked, face, stack));
    }

    /**
     * Whether a right-click right now would be a placement into a listed spot: aiming at a block
     * face with a placeable in hand, and that face resolves to a whitelisted spot. Used to let a
     * held right-click repeat every tick there (OnlyPlace without FastPlace).
     */
    public static boolean aimingAtListedSpot() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.world == null || mc.player == null) return false;
        HitResult hit = mc.crosshairTarget;
        if (hit == null || hit.type != HitResult.Type.BLOCK || hit.getPos() == null || hit.face == null) return false;
        ItemStack stack = mc.player.inventory.getSelectedItem();
        if (!isPlaceable(stack)) return false;
        return whitelisted(target(mc.world, hit.getPos(), hit.face, stack));
    }
}
