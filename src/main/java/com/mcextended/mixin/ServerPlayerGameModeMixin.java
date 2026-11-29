package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mcextended.enchant.MiningEnchantments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Magnétisme, Excavation et Timber entourent la destruction d'un bloc par un joueur. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
	@Shadow
	@Final
	protected ServerPlayer player;

	@WrapMethod(method = "destroyBlock")
	private boolean mcextended$miningEnchantments(BlockPos pos, Operation<Boolean> original) {
		return MiningEnchantments.destroyBlock(this.player, pos, () -> original.call(pos));
	}
}
