package dev.wetweaks.mixins;

import dev.wetweaks.client.ice.ModernIcePhysics;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modern Ice: after each move of the local player, remember its supporting block (1.20+). */
@Mixin(Entity.class)
public abstract class ModernIceSupportMixin {
    @Unique
    private double wetweaks$startX;

    @Unique
    private double wetweaks$startZ;

    @Inject(method = "move", at = @At("HEAD"))
    private void wetweaks$beforeMove(double dx, double dy, double dz, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        wetweaks$startX = self.x;
        wetweaks$startZ = self.z;
    }

    @Inject(method = "move", at = @At("RETURN"))
    private void wetweaks$afterMove(double dx, double dy, double dz, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        ModernIcePhysics.afterMove(self, self.x - wetweaks$startX, self.z - wetweaks$startZ);
    }
}
