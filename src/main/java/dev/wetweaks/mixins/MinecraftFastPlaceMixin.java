package dev.wetweaks.mixins;

import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * FastPlace for 1.8.9.
 *
 * Vanilla 1.8.9 (Feather names; MCP calls these runTick / rightClickDelayTimer / rightClickMouse):
 *   tick():  if (useKeyCooldown > 0) useKeyCooldown--;
 *            ...
 *            while (keyUse.consumeClick()) doUse();               // fresh clicks, no cooldown check
 *            if (keyUse.isDown() && useKeyCooldown == 0 && !player.hasItemInUse()) doUse();
 *   doUse(): useKeyCooldown = 4; ...
 *
 * Zeroing the cooldown at the start of tick() makes the held-right-click repeat fire every tick
 * instead of every 4th. Separate clicks don't check the cooldown, so only holding is affected.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftFastPlaceMixin {
    @Shadow
    private int useKeyCooldown;

    @Inject(method = "tick", at = @At("HEAD"))
    private void wetweaks$fastPlace(CallbackInfo ci) {
        if (WeTweaksConfig.FastPlace.INSTANCE.getEnabled()) {
            this.useKeyCooldown = 0;
        }
    }
}
