package com.mcextended.client.mixin;

import com.mcextended.client.ChargedStrikeClient;
import com.mcextended.client.FallenKnightClient;
import net.minecraft.sounds.Music;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchantement Chargement : pas de coup ni de minage pendant la charge. Musique du Chevalier déchu. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void mcextended$noAttackWhileCharging(CallbackInfoReturnable<Boolean> info) {
		if (ChargedStrikeClient.isCharging()) {
			info.setReturnValue(false);
		}
	}

	/** Sans ça, le clic droit maintenu « réutilise » l'épée 5 fois par seconde et la fait sursauter. */
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void mcextended$noRepeatedUse(CallbackInfo info) {
		if (ChargedStrikeClient.isCharging()) {
			info.cancel();
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void mcextended$noMiningWhileCharging(boolean attacking, CallbackInfo info) {
		if (ChargedStrikeClient.isCharging()) {
			info.cancel();
		}
	}

	/** Pendant le combat contre le Chevalier déchu, sa musique remplace celle du jeu (en boucle). */
	@Inject(method = "getSituationalMusic", at = @At("HEAD"), cancellable = true)
	private void mcextended$knightMusic(CallbackInfoReturnable<Music> info) {
		Music music = FallenKnightClient.music();
		if (music != null) {
			info.setReturnValue(music);
		}
	}
}
