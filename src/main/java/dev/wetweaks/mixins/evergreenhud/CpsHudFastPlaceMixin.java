package dev.wetweaks.mixins.evergreenhud;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.wetweaks.client.FastPlaceCps;
import org.polyfrost.evergreenhud.client.hud.CpsHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * FastPlace CPS in EvergreenHUD 3.10.x's separate "CPS" HUD.
 *
 * <p>CpsHud.getText() builds its text from {@code val nright = if (isReal) right.size else 4}.
 * In bytecode the two {@code ArrayList.size()} calls there are {@code left.size} (ordinal 0) and
 * {@code right.size} (ordinal 1); the pruning above them is inlined and uses Collection/List
 * interface calls instead, so ordinal 1 is exactly the right-click number that gets displayed.
 */
@Mixin(value = CpsHud.class, remap = false)
public abstract class CpsHudFastPlaceMixin {

    @ModifyExpressionValue(
            method = "getText",
            at = @At(value = "INVOKE", target = "Ljava/util/ArrayList;size()I", ordinal = 1)
    )
    private int wetweaks$fastPlaceRightCps(int real) {
        return FastPlaceCps.rightCps(real);
    }
}
