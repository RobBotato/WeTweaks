package dev.wetweaks.mixins.evergreenhud;

import com.llamalad7.mixinextras.sugar.Local;
import dev.wetweaks.client.FastPlaceCps;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeystrokesHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * FastPlace RMB strobe in EvergreenHUD 3.10.x Keystrokes.
 *
 * <p>Same single point as {@link KeystrokesHudSpacebarMixin}: the 0/1 target {@code update$poll}
 * hands to {@code update$pollTo}, here for the use key only. While FastPlace is placing, RMB is
 * drawn pressed for the first 25 ms of each tick and released for the rest, like AutoKeystrokes'
 * FastPlacePulse. Otherwise the real button state is left as is.
 */
@Mixin(value = KeystrokesHud.class, remap = false)
public abstract class KeystrokesHudFastPlaceRmbMixin {

    @ModifyArg(
            method = "update$poll",
            at = @At(value = "INVOKE", target = "Lorg/polyfrost/evergreenhud/client/hud/keystrokes/KeystrokesHud;update$pollTo(Lorg/polyfrost/evergreenhud/client/hud/keystrokes/KeystrokesHud;Lkotlin/jvm/internal/Ref$BooleanRef;FLorg/polyfrost/evergreenhud/client/hud/keystrokes/KeyFade;F)V"),
            index = 4
    )
    private static float wetweaks$fastPlaceRmbStrobe(float target, @Local(argsOnly = true) KeyMapping key) {
        if (target <= 0f) return target;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || key != mc.options.keyUse) return target;
        Boolean pressed = FastPlaceCps.rmbStrobe();
        if (pressed == null) return target;
        return pressed ? 1f : 0f;
    }
}
