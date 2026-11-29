package com.mcextended.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.elite.EliteManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Booste les dégâts des projectiles et explosions des élites. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcextended$eliteRangedDamage(float amount, @Local(argsOnly = true) DamageSource source) {
		return EliteManager.modifyIncomingDamage((LivingEntity) (Object) this, source, amount);
	}
}
