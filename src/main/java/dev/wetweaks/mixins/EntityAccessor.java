package dev.wetweaks.mixins;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read access to Entity.inCobweb (protected) for the jump predictor's starting state. */
@Mixin(Entity.class)
public interface EntityAccessor {
    @Accessor("inCobweb")
    boolean wetweaks$isInCobweb();
}
