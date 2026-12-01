package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.elite.EliteManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcextended.enchant.AirAffinity;
import com.mcextended.enchant.Collector;
import com.mcextended.enchant.Gluttony;
import com.mcextended.enchant.Discretion;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.enchant.Parry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dégâts modifiés : projectiles et explosions des élites, enchantements (dont Parade). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/** Discrétion : les monstres repèrent le porteur de moins loin. */
	@ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
	private double mcextended$discretion(double visibility, @Local(argsOnly = true) Entity looker) {
		return (Object) this instanceof Player player ? visibility * Discretion.visibility(player, looker) : visibility;
	}

	@Inject(method = "applyItemBlocking", at = @At("RETURN"))
	private void mcextended$parry(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Float> info) {
		if (info.getReturnValueF() > 0 && (Object) this instanceof ServerPlayer player
				&& source.getDirectEntity() instanceof LivingEntity attacker) {
			Parry.onBlocked(player, attacker);
		}
	}

	/** Affinité aérienne : un peu moins de freinage en vol plané. */
	@ModifyReturnValue(method = "updateFallFlyingMovement", at = @At("RETURN"))
	private Vec3 mcextended$airAffinity(Vec3 result, @Local(argsOnly = true) Vec3 before) {
		return AirAffinity.adjust((LivingEntity) (Object) this, before, result);
	}

	/** Collectionneur : le butin du mob tué part dans l'inventaire du tueur. */
	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
	private void mcextended$collectorStart(ServerLevel level, DamageSource source, CallbackInfo info) {
		Collector.start((LivingEntity) (Object) this, source);
	}

	@Inject(method = "dropAllDeathLoot", at = @At("TAIL"))
	private void mcextended$collectorStop(ServerLevel level, DamageSource source, CallbackInfo info) {
		Collector.stop();
	}

	/** Collectionneur : l'expérience arrive directement (en passant par Gourmandise). */
	@WrapOperation(method = "dropExperience", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
	private void mcextended$collectorXp(ServerLevel level, Vec3 pos, int amount, Operation<Void> original) {
		ServerPlayer collector = Collector.collectorOf((LivingEntity) (Object) this);
		if (collector != null) {
			Gluttony.give(collector, amount);
		} else {
			original.call(level, pos, amount);
		}
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float mcextended$modifyDamage(float amount, @Local(argsOnly = true) DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		return ModEnchantments.modifyDamage(self, source, EliteManager.modifyIncomingDamage(self, source, amount));
	}
}
