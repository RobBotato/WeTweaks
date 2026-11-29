package dev.wetweaks.mixins;

import dev.wetweaks.client.onlyplace.OnlyPlaceEdit;
import net.minecraft.client.ClientPlayerInteractionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * OnlyPlace edit mode's left-click.
 *
 * Vanilla 1.8.9 (Feather names; MCP clickMouse / sendClickBlockToController):
 *   doAttack():              once per click: swing, then attack an entity or startMiningBlock(pos, face)
 *   handleMouseDown(held):   every tick: while held on a block, tickBlockMining(pos, face)
 *
 * In edit mode a click on a block marks a spot instead of mining, and holding the button never
 * mines. Clicks on entities and on air are left alone.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftOnlyPlaceEditMixin {
    @Shadow public HitResult crosshairTarget;
    @Shadow public ClientWorld world;
    @Shadow public LocalPlayer player;
    @Shadow public ClientPlayerInteractionManager interactionManager;

    private boolean wetweaks$aimingAtBlock() {
        return crosshairTarget != null && crosshairTarget.type == HitResult.Type.BLOCK
                && crosshairTarget.getPos() != null && crosshairTarget.face != null && world != null;
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void wetweaks$editClick(CallbackInfo ci) {
        if (!OnlyPlaceEdit.isActive() || !wetweaks$aimingAtBlock()) return;
        OnlyPlaceEdit.click(world, crosshairTarget.getPos(), crosshairTarget.face);
        if (player != null) player.swingArm();
        ci.cancel();
    }

    @Inject(method = "handleMouseDown", at = @At("HEAD"), cancellable = true)
    private void wetweaks$editNoMining(boolean holdingAttack, CallbackInfo ci) {
        if (!OnlyPlaceEdit.isActive() || !wetweaks$aimingAtBlock()) return;
        if (interactionManager != null) interactionManager.stopMiningBlock();
        ci.cancel();
    }
}
