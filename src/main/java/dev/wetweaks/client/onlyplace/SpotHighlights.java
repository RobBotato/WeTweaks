package dev.wetweaks.client.onlyplace;

import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.client.render.world.WorldRenderer;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Red boxes on OnlyPlace spots: filled see-through red plus a solid red outline, visible through
 * walls. Shown in edit mode always, otherwise only while OnlyPlace is on and "Show Highlights
 * While Not Editing" is on. Purely visual; hiding them never changes what can be placed.
 */
public final class SpotHighlights {
    private static final int FILL_ALPHA = 70;
    private static final double GROW = 0.002;
    private static final int GL_QUADS = 7;

    private SpotHighlights() {}

    /** Called from the world render pass, camera transform still applied. */
    public static void render(float tickDelta) {
        boolean show = OnlyPlaceEdit.isActive()
                || (WeTweaksConfig.OnlyPlace.INSTANCE.getEnabled() && WeTweaksConfig.OnlyPlace.INSTANCE.getShowHighlights());
        if (!show) return;
        LocalPlayer cam = Minecraft.getInstance().player;
        if (cam == null) return;
        List<Spot> spots = OnlyPlaceSpots.INSTANCE.spotsHere();
        if (spots.isEmpty()) return;

        double cx = cam.xo + (cam.x - cam.xo) * tickDelta;
        double cy = cam.yo + (cam.y - cam.yo) * tickDelta;
        double cz = cam.zo + (cam.z - cam.zo) * tickDelta;
        int dim = cam.dimension;

        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.disableDepthTest();
        GlStateManager.depthMask(false);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuffer();
        buf.begin(GL_QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Spot s : spots) {
            if (s.getDimension() != dim) continue;
            fill(buf, box(s, cx, cy, cz));
        }
        tesselator.end();

        for (Spot s : spots) {
            if (s.getDimension() != dim) continue;
            WorldRenderer.renderOutlineShape(box(s, cx, cy, cz), 255, 0, 0, 255);
        }

        GlStateManager.depthMask(true);
        GlStateManager.enableDepthTest();
        GlStateManager.enableCull();
        GlStateManager.enableTexture();
        GlStateManager.disableBlend();
    }

    private static AABB box(Spot s, double cx, double cy, double cz) {
        return new AABB(s.getX() - GROW - cx, s.getY() - GROW - cy, s.getZ() - GROW - cz,
                s.getX() + 1 + GROW - cx, s.getY() + 1 + GROW - cy, s.getZ() + 1 + GROW - cz);
    }

    private static void fill(BufferBuilder b, AABB a) {
        // bottom, top, north, south, west, east
        quad(b, a.minX, a.minY, a.minZ, a.maxX, a.minY, a.minZ, a.maxX, a.minY, a.maxZ, a.minX, a.minY, a.maxZ);
        quad(b, a.minX, a.maxY, a.minZ, a.minX, a.maxY, a.maxZ, a.maxX, a.maxY, a.maxZ, a.maxX, a.maxY, a.minZ);
        quad(b, a.minX, a.minY, a.minZ, a.minX, a.maxY, a.minZ, a.maxX, a.maxY, a.minZ, a.maxX, a.minY, a.minZ);
        quad(b, a.minX, a.minY, a.maxZ, a.maxX, a.minY, a.maxZ, a.maxX, a.maxY, a.maxZ, a.minX, a.maxY, a.maxZ);
        quad(b, a.minX, a.minY, a.minZ, a.minX, a.minY, a.maxZ, a.minX, a.maxY, a.maxZ, a.minX, a.maxY, a.minZ);
        quad(b, a.maxX, a.minY, a.minZ, a.maxX, a.maxY, a.minZ, a.maxX, a.maxY, a.maxZ, a.maxX, a.minY, a.maxZ);
    }

    private static void quad(BufferBuilder b, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4) {
        b.vertex(x1, y1, z1).color(255, 0, 0, FILL_ALPHA).nextVertex();
        b.vertex(x2, y2, z2).color(255, 0, 0, FILL_ALPHA).nextVertex();
        b.vertex(x3, y3, z3).color(255, 0, 0, FILL_ALPHA).nextVertex();
        b.vertex(x4, y4, z4).color(255, 0, 0, FILL_ALPHA).nextVertex();
    }
}
