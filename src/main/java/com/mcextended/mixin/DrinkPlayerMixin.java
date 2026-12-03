package com.mcextended.mixin;

import com.mcextended.drink.DrinkEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Jus de melon : la faim descend deux fois moins vite. */
@Mixin(Player.class)
public abstract class DrinkPlayerMixin {
	@ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
	private float mcextended$slowHunger(float exhaustion) {
		return ((Player) (Object) this).hasEffect(DrinkEffects.SLOW_HUNGER) ? exhaustion * 0.5F : exhaustion;
	}
}
