package dev.wetweaks.mixins;

import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NoJumpDelay for 1.8.9.
 *
 * Vanilla 1.8.9 (Feather names; MCP calls these onLivingUpdate / jumpTicks), in LivingEntity.mobTick():
 *   if (jumpingCooldown > 0) jumpingCooldown--;
 *   ...
 *   if (jumping) { ... else if (onGround && jumpingCooldown == 0) { jump(); jumpingCooldown = 10; } }
 *   else jumpingCooldown = 0;
 *
 * Zeroing the cooldown at the start of mobTick() lets a held jump fire again on the first tick
 * back on the ground. When jump isn't held vanilla already resets it to 0, so this only changes
 * anything while jump is held. Limited to the local player so mobs (including those on the
 * singleplayer integrated server) keep vanilla behaviour.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityNoJumpDelayMixin {
    @Shadow
    private int jumpingCooldown;

    @Inject(method = "mobTick", at = @At("HEAD"))
    private void wetweaks$noJumpDelay(CallbackInfo ci) {
        if (WeTweaksConfig.NoJumpDelay.INSTANCE.getEnabled() && (Object) this == Minecraft.getInstance().player) {
            this.jumpingCooldown = 0;
        }
    }
}
