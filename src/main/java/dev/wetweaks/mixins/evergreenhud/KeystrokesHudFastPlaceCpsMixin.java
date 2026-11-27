package dev.wetweaks.mixins.evergreenhud;

import dev.wetweaks.client.FastPlaceCps;
import java.util.ArrayList;
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeystrokesHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * FastPlace CPS on EvergreenHUD 3.10.x Keystrokes' mouse keys ("Click Counter" setting).
 *
 * <p>KeystrokesHud.update() calls {@code pollCps(keys.attackClicks, keys.attackCps)} then
 * {@code pollCps(keys.useClicks, keys.useCps)}; pollCps (static {@code update$pollCps}) prunes the
 * list to the last second and stores its size as the number the RMB key draws. While FastPlace is
 * simulating, the second call (ordinal 1, the right-click one) is handed WeTweaks's simulated click
 * list instead, so the RMB number is the simulated CPS. LMB is never touched.
 */
@Mixin(value = KeystrokesHud.class, remap = false)
public abstract class KeystrokesHudFastPlaceCpsMixin {

    @ModifyArg(
            method = "update",
            at = @At(value = "INVOKE", target = "Lorg/polyfrost/evergreenhud/client/hud/keystrokes/KeystrokesHud;update$pollCps(Lkotlin/jvm/internal/Ref$BooleanRef;JLjava/util/ArrayList;Landroidx/compose/runtime/MutableState;)V", ordinal = 1),
            index = 2
    )
    private ArrayList<Long> wetweaks$fastPlaceUseClicks(ArrayList<Long> realUseClicks) {
        ArrayList<Long> simulated = FastPlaceCps.activeClicks();
        return simulated != null ? simulated : realUseClicks;
    }
}
