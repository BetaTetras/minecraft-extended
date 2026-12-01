package com.mcextended.client.mixin;

import com.mcextended.enchant.LongReach;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Long bras : un bloc atteint seulement grâce à l'enchantement se mine, mais ne s'utilise pas. */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void mcextended$longReachOnlyMines(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
			CallbackInfoReturnable<InteractionResult> info) {
		// PASS : le jeu fait comme si on visait dans le vide (manger, lancer… restent possibles).
		if (LongReach.onlyReachableByMining(player, hit.getBlockPos(), 0.0)) {
			info.setReturnValue(InteractionResult.PASS);
		}
	}
}
