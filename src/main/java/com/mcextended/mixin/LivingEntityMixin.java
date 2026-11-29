package com.mcextended.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.elite.EliteManager;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.enchant.Parry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dégâts modifiés : projectiles et explosions des élites, enchantements (dont Parade). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "applyItemBlocking", at = @At("RETURN"))
	private void mcextended$parry(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Float> info) {
		if (info.getReturnValueF() > 0 && (Object) this instanceof ServerPlayer player
				&& source.getDirectEntity() instanceof LivingEntity attacker) {
			Parry.onBlocked(player, attacker);
		}
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcextended$modifyDamage(float amount, @Local(argsOnly = true) DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		return ModEnchantments.modifyDamage(self, source, EliteManager.modifyIncomingDamage(self, source, amount));
	}
}
