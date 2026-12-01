package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcextended.enchant.Ricochet;
import com.mcextended.enchant.Unnatural;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enchantements Ricochet et Contre nature. */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
	@WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mcextended$ricochet(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
		AbstractArrow self = (AbstractArrow) (Object) this;
		float damage = Ricochet.damage(self, amount);
		boolean hurt = original.call(target, source, damage);
		if (hurt) {
			Ricochet.onArrowHit(self, target, damage);
		}
		return hurt;
	}

	@ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
	private boolean mcextended$skipAlreadyHit(boolean original, Entity entity) {
		return original && !Ricochet.alreadyHit((AbstractArrow) (Object) this, entity);
	}

	@Shadow
	protected abstract boolean isInGround();

	/** Contre nature : tout droit sur 40 blocs. */
	@Inject(method = "tick", at = @At("HEAD"))
	private void mcextended$unnatural(CallbackInfo info) {
		Unnatural.tick((AbstractArrow) (Object) this, this.isInGround());
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void mcextended$expireBounce(CallbackInfo info) {
		Ricochet.tick((AbstractArrow) (Object) this);
	}
}
