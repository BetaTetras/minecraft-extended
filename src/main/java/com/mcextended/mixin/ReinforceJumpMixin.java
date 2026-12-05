package com.mcextended.mixin;

import com.mcextended.reinforce.SecretPowers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Secret Élan : à plein élan, les sauts portent 50 % plus loin. */
@Mixin(LivingEntity.class)
public abstract class ReinforceJumpMixin {
	@Inject(method = "jumpFromGround", at = @At("TAIL"))
	private void mcextended$momentumJump(CallbackInfo info) {
		if ((Object) this instanceof Player player) {
			SecretPowers.elanJump(player);
		}
	}
}
