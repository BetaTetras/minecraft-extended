package com.mcextended.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.elite.EliteManager;
import com.mcextended.enchant.ModEnchantments;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Dégâts modifiés : projectiles et explosions des élites, enchantement Exécution. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcextended$modifyDamage(float amount, @Local(argsOnly = true) DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		return ModEnchantments.modifyDamage(self, source, EliteManager.modifyIncomingDamage(self, source, amount));
	}
}
