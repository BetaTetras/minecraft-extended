package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.mcextended.enchant.Ricochet;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enchantement Ricochet sur le trident. */
@Mixin(ThrownTrident.class)
public abstract class ThrownTridentMixin {
	@Shadow
	private boolean dealtDamage;

	@WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mcextended$ricochetDamage(Entity target, DamageSource source, float amount, Operation<Boolean> original,
			@Share("dealt") LocalFloatRef dealt) {
		float damage = Ricochet.damage((ThrownTrident) (Object) this, amount);
		boolean hurt = original.call(target, source, damage);
		dealt.set(hurt ? damage : 0.0F);
		return hurt;
	}

	// À la fin : le jeu a fini de faire retomber le trident, on peut le relancer.
	@Inject(method = "onHitEntity", at = @At("TAIL"))
	private void mcextended$ricochetBounce(EntityHitResult hit, CallbackInfo info, @Share("dealt") LocalFloatRef dealt) {
		if (dealt.get() > 0.0F && Ricochet.onTridentHit((ThrownTrident) (Object) this, hit.getEntity(), dealt.get())) {
			this.dealtDamage = false;
		}
	}
}
