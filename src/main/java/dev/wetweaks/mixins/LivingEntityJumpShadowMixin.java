package dev.wetweaks.mixins;

import dev.wetweaks.client.NjdRepressDisplay;
import dev.wetweaks.client.WeTweaksConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Feeds the local player's end-of-tick jump state into {@link NjdRepressDisplay}.
 *
 * <p>With NJD on, {@link LivingEntityNoJumpDelayMixin} zeroes jumpingCooldown at the start of
 * mobTick(), so at RETURN it is 10 exactly when vanilla's ground jump fired this tick, else 0.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityJumpShadowMixin {
    @Shadow
    private int jumpingCooldown;

    @Shadow
    protected boolean jumping;

    @Inject(method = "mobTick", at = @At("RETURN"))
    private void wetweaks$trackJumpCooldown(CallbackInfo ci) {
        if ((Object) this != Minecraft.getInstance().player) return;
        Entity self = (Entity) (Object) this;
        NjdRepressDisplay.onLocalPlayerTick(
                WeTweaksConfig.NoJumpDelay.INSTANCE.getEnabled(),
                this.jumping,
                this.jumpingCooldown == 10,
                self.onGround,
                self.isInWater(),
                self.isInLava());
    }
}
