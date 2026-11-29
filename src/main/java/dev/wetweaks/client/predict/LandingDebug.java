package dev.wetweaks.client.predict;

import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.world.phys.AABB;

/**
 * Debug view for {@link JumpPredictor}: outlines the surface the player is predicted to land on.
 * Magenta normally, yellow when the jump fired from that landing is predicted to last 3 ticks or
 * less (headhits, slab boosts: the "tapped mode" trigger).
 *
 * <p>Draws the same prediction the spacebar display uses ({@link NjdSpacebar}), every frame.
 */
public final class LandingDebug {
    private LandingDebug() {}

    /** Called from the world render pass, camera transform still applied. */
    public static void render(float tickDelta) {
        if (!WeTweaksConfig.NoJumpDelay.INSTANCE.getDebugLandingBox()) return;
        JumpPredictor.Prediction p = NjdSpacebar.latestPrediction();
        if (p == null || p.landingSurface() == null) return;
        LocalPlayer cam = Minecraft.getInstance().player;
        if (cam == null) return;

        boolean shortNext = p.nextAirtime() > 0 && p.nextAirtime() <= NjdSpacebar.SHORT_AIRTIME;
        int r = 255, g = shortNext ? 255 : 0, b = shortNext ? 0 : 255;

        double cx = cam.xo + (cam.x - cam.xo) * tickDelta;
        double cy = cam.yo + (cam.y - cam.yo) * tickDelta;
        double cz = cam.zo + (cam.z - cam.zo) * tickDelta;
        AABB shape = p.landingSurface().inflate(0.002, 0.002, 0.002).moved(-cx, -cy, -cz);

        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture();
        GlStateManager.disableDepthTest();
        GlStateManager.depthMask(false);
        WorldRenderer.renderOutlineShape(shape, r, g, b, 255);
        GlStateManager.depthMask(true);
        GlStateManager.enableDepthTest();
        GlStateManager.enableTexture();
        GlStateManager.disableBlend();
    }
}
