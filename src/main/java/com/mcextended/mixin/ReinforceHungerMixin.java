package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mcextended.reinforce.SecretPowers;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Secret Élan : le sprint (et le saut en sprint) ne coûte pas de faim tant que l'élan est actif. */
@Mixin(ServerPlayer.class)
public abstract class ReinforceHungerMixin {
	@WrapWithCondition(method = {"checkMovementStatistics", "jumpFromGround"}, require = 2,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;causeFoodExhaustion(F)V"))
	private boolean mcextended$momentumNoHunger(ServerPlayer player, float exhaustion) {
		return SecretPowers.sprintCostsFood(player);
	}
}
