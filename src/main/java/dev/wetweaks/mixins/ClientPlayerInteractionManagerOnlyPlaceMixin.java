package dev.wetweaks.mixins;

import com.llamalad7.mixinextras.sugar.Local;
import dev.wetweaks.client.onlyplace.OnlyPlaceDisplay;
import dev.wetweaks.client.onlyplace.OnlyPlaceGate;
import dev.wetweaks.client.onlyplace.Spot;
import net.minecraft.client.ClientPlayerInteractionManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * OnlyPlace's gate, and the placements the keystrokes display counts.
 *
 * Vanilla 1.8.9 useBlock (MCP PlayerControllerMP.onPlayerRightClick), Feather names:
 *   boolean activated = false;
 *   ... if (!sneaking-with-item && block.use(...)) activated = true;   // chest, door, lever, ...
 *   ... if (!activated && item is BlockItem && !blockItem.onPlace(...)) return false;
 *   networkHandler.sendPacket(new PlayerUseC2SPacket(...));          // <- gate here
 *   if (activated) return true; ... return itemInHand.useOn(...);    // the actual placement
 *
 * Stopping right before the packet, only when the block was NOT activated, keeps every other
 * right-click working. Returning false makes Minecraft.doUse fall back to a plain "use item",
 * which for a block in hand does nothing (the same as right-clicking air), and there's no swing.
 *
 * A placement into a listed spot is reported when useBlock returns true (useOn placed the block);
 * the spot is looked up before the placement, while it still resolves to the same coordinate.
 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerOnlyPlaceMixin {
    /** Press length of the listed spot the current useBlock is placing into, or -1. */
    @Unique
    private int wetweaks$pendingPressMs = -1;

    @Inject(method = "useBlock", at = @At("HEAD"))
    private void wetweaks$resetPending(LocalPlayer player, ClientWorld world, ItemStack itemInHand, BlockPos pos,
                                       Direction face, Vec3d facePos, CallbackInfoReturnable<Boolean> cir) {
        wetweaks$pendingPressMs = -1;
    }

    @Inject(
        method = "useBlock",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/network/handler/ClientPlayNetworkHandler;sendPacket(Lnet/minecraft/network/packet/Packet;)V"
        ),
        cancellable = true
    )
    private void wetweaks$onlyPlace(LocalPlayer player, ClientWorld world, ItemStack itemInHand, BlockPos pos,
                                    Direction face, Vec3d facePos, CallbackInfoReturnable<Boolean> cir,
                                    @Local(ordinal = 0) boolean activated) {
        OnlyPlaceGate.recordUse(pos, activated);
        if (activated) return;
        if (OnlyPlaceGate.blocks(world, itemInHand, pos, face)) {
            cir.setReturnValue(false);
            return;
        }
        Spot spot = OnlyPlaceGate.listedSpot(world, itemInHand, pos, face);
        if (spot != null) wetweaks$pendingPressMs = spot.getPressMs();
    }

    @Inject(method = "useBlock", at = @At("RETURN"))
    private void wetweaks$reportPlacement(LocalPlayer player, ClientWorld world, ItemStack itemInHand, BlockPos pos,
                                          Direction face, Vec3d facePos, CallbackInfoReturnable<Boolean> cir) {
        int pressMs = wetweaks$pendingPressMs;
        wetweaks$pendingPressMs = -1;
        if (pressMs >= 0 && Boolean.TRUE.equals(cir.getReturnValue())) {
            OnlyPlaceDisplay.onPlaced(pressMs);
        }
    }
}
