package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.enchant.Instability;
import com.mcextended.enchant.Throwing;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Malédiction d'instabilité (pas d'usure, mais une petite chance de casser d'un coup) et charge de Lancée
 * (accroupi + clic droit maintenu, comme un arc).
 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
	private int mcextended$instability(int change, @Local(argsOnly = true) ServerLevel level) {
		return Instability.durabilityChange((ItemStack) (Object) this, level, change);
	}

	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void mcextended$startThrow(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> info) {
		if (Throwing.canCharge(player, hand, (ItemStack) (Object) this)) {
			Throwing.startCharge(player, hand);
			info.setReturnValue(InteractionResult.CONSUME);
		} else if (hand == InteractionHand.MAIN_HAND) {
			Throwing.forget(player);
		}
	}

	@ModifyReturnValue(method = "getUseDuration", at = @At("RETURN"))
	private int mcextended$throwDuration(int duration, @Local(argsOnly = true) LivingEntity user) {
		return Throwing.showsThrowPose(user, (ItemStack) (Object) this) ? Throwing.USE_DURATION : duration;
	}

	/** Pendant la charge : pas d'attaque de lance ; se relever l'annule. */
	@Inject(method = "onUseTick", at = @At("HEAD"), cancellable = true)
	private void mcextended$chargeTick(Level level, LivingEntity user, int remaining, CallbackInfo info) {
		if (Throwing.isCharging(user)) {
			if (!user.isShiftKeyDown()) {
				Throwing.forget(user);
				user.stopUsingItem();
			}
			info.cancel();
		}
	}

	@Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
	private void mcextended$releaseThrow(Level level, LivingEntity user, int remaining, CallbackInfo info) {
		if (Throwing.isCharging(user)) {
			Throwing.release(user, remaining);
			info.cancel();
		}
	}
}
