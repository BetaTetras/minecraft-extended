package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcextended.reinforce.SecretPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Secret Désintégrateur : tout bloc cassable se casse d'un coup (côté joueur et serveur). */
@Mixin(BlockBehaviour.class)
public abstract class ReinforceSecretBlockMixin {
	@ModifyReturnValue(method = "getDestroyProgress", at = @At("RETURN"))
	private float mcextended$disintegrator(float progress, BlockState state, Player player, BlockGetter level, BlockPos pos) {
		return SecretPowers.destroyProgress(progress, state, player, level, pos);
	}
}
