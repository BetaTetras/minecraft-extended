package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcextended.enchant.Gluttony;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gourmandise : l'expérience ramassée soigne d'abord le joueur blessé. */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMixin {
	@WrapOperation(method = "playerTouch", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;giveExperiencePoints(I)V"))
	private void mcextended$gluttony(Player player, int points, Operation<Void> original) {
		int left = Gluttony.heal(player, points);
		if (left > 0) {
			original.call(player, left);
		}
	}
}
