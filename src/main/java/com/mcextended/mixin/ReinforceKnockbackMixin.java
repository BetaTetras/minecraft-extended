package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.reinforce.ReinforceEffect;
import com.mcextended.reinforce.Reinforcement;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Renforcement « Mou » : un coup porté avec cette arme ne fait pas reculer. */
@Mixin(LivingEntity.class)
public abstract class ReinforceKnockbackMixin {
	@WrapWithCondition(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
	private boolean mcextended$softWeapon(LivingEntity target, double strength, double x, double z, @Local(argsOnly = true) DamageSource source) {
		return !(source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
				&& Reinforcement.has(attacker.getMainHandItem(), ReinforceEffect.MOU));
	}
}
