package dev.wetweaks.mixins;

import dev.wetweaks.client.onlyplace.SpotHighlights;
import dev.wetweaks.client.predict.LandingDebug;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws world overlays: OnlyPlace spot highlights and the predicted-landing debug box. 1.8.9's world pass, GameRenderer.render(int, float, long)
 * [EntityRenderer.renderWorldPass], switches the profiler to "hand" right after the world, clouds
 * and particles are drawn and before the held item; the camera transform is still applied there.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererLandingDebugMixin {

    @Inject(
            method = "render(IFJ)V",
            at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V", args = "ldc=hand")
    )
    private void wetweaks$renderLandingDebug(int pass, float tickDelta, long finishTime, CallbackInfo ci) {
        SpotHighlights.render(tickDelta);
        LandingDebug.render(tickDelta);
    }
}
