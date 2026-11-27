package dev.wetweaks.mixins.evergreenhud;

import com.llamalad7.mixinextras.sugar.Local;
import dev.wetweaks.client.predict.NjdSpacebar;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeystrokesHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * NJD spacebar repress in EvergreenHUD 3.10.x Keystrokes.
 *
 * <p>In KeystrokesHud.update(), each normal key goes through the Kotlin local function
 * {@code poll(state, key)}, compiled to the static {@code update$poll}. It computes a 0/1 target
 * from the key's held state and hands it to {@code update$pollTo}, which fades the key toward it.
 * This changes that one target for the jump key only, so EvergreenHUD's own fades still apply.
 *
 * <p>EvergreenHUD's "Show Each Jump" option draws the spacebar through a different path
 * (jumpShown) and is intentionally left alone.
 *
 * <p>Method names are given without descriptors and remap = false: they're EvergreenHUD names,
 * not Minecraft ones, and none of the selector strings contain Minecraft types.
 */
@Mixin(value = KeystrokesHud.class, remap = false)
public abstract class KeystrokesHudSpacebarMixin {

    @ModifyArg(
            method = "update$poll",
            at = @At(value = "INVOKE", target = "Lorg/polyfrost/evergreenhud/client/hud/keystrokes/KeystrokesHud;update$pollTo(Lorg/polyfrost/evergreenhud/client/hud/keystrokes/KeystrokesHud;Lkotlin/jvm/internal/Ref$BooleanRef;FLorg/polyfrost/evergreenhud/client/hud/keystrokes/KeyFade;F)V"),
            index = 4
    )
    private static float wetweaks$njdRepress(float target, @Local(argsOnly = true) KeyMapping key) {
        if (target <= 0f) return target;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || key != mc.options.keyJump) return target;
        return NjdSpacebar.displayTarget(target);
    }
}
