package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcextended.drink.DrinkEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Grog et chocolat chaud : on ne gèle pas dans la neige poudreuse. */
@Mixin(LivingEntity.class)
public abstract class DrinkLivingEntityMixin {
	@ModifyReturnValue(method = "canFreeze", at = @At("RETURN"))
	private boolean mcextended$warmth(boolean canFreeze) {
		return canFreeze && !((LivingEntity) (Object) this).hasEffect(DrinkEffects.WARMTH);
	}
}
