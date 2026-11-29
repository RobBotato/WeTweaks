package dev.wetweaks.client.onlyplace;

import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.level.Level;

/**
 * OnlyPlace edit mode: while on, a left-click on a block adds or removes a spot instead of
 * breaking the block. Right-click is never touched. Works with OnlyPlace off, so the list can be
 * filled before the restriction is turned on.
 *
 * <p>Runtime only, never saved: a restart always comes back with left-click breaking blocks.
 * No chat messages; the spot highlights showing up is the sign that edit mode is on.
 */
public final class OnlyPlaceEdit {
    private static boolean active;

    private OnlyPlaceEdit() {}

    public static boolean isActive() {
        return active;
    }

    public static void toggle() {
        active = !active;
    }

    /**
     * Adds or removes the spot for a left-click on this block face, depending on the
     * "Edit Click Adds" setting: where a block would go (the block itself if it can be replaced,
     * like tall grass, otherwise the block in front of the face), or the block that was hit.
     */
    public static void click(Level world, BlockPos hit, Direction face) {
        Minecraft mc = Minecraft.getInstance();
        String key = OnlyPlaceSpots.INSTANCE.currentWorld();
        if (key == null || mc.player == null) return;

        BlockPos spot = hit;
        if (WeTweaksConfig.OnlyPlace.INSTANCE.getEditTarget() == 0
                && !world.getBlockState(hit).getBlock().canBeReplaced(world, hit)) {
            spot = hit.offset(face);
        }
        int dim = mc.player.dimension;
        Spot existing = OnlyPlaceSpots.INSTANCE.find(key, spot.getX(), spot.getY(), spot.getZ(), dim);
        if (existing != null) {
            OnlyPlaceSpots.INSTANCE.remove(key, existing);
        } else {
            OnlyPlaceSpots.INSTANCE.add(key, spot.getX(), spot.getY(), spot.getZ(), dim,
                    WeTweaksConfig.OnlyPlace.INSTANCE.getNewSpotPressMs());
        }
    }
}
