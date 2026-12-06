package dev.wetweaks.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.wetweaks.client.ice.ModernIcePhysics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Modern Ice: both ground-friction reads in LivingEntity.moveRelative [moveEntityWithHeading]
 * (acceleration, then drag) use the 1.20+ block choice for the local player.
 */
@Mixin(LivingEntity.class)
public abstract class ModernIceFrictionMixin {
    @ModifyExpressionValue(
        method = "moveRelative",
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/Block;slipperiness:F")
    )
    private float wetweaks$modernIce(float vanilla) {
        return ModernIcePhysics.slipperiness((Entity) (Object) this, vanilla);
    }
}
