package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mcextended.enchant.LongReach;
import com.mcextended.enchant.MiningEnchantments;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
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

	/** Long bras ne sert qu'à miner : au-delà de la portée normale, on ne pose rien et on n'ouvre rien. */
	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void mcextended$longReachOnlyMines(ServerPlayer player, Level level, ItemStack stack, InteractionHand hand,
			BlockHitResult hit, CallbackInfoReturnable<InteractionResult> info) {
		if (LongReach.onlyReachableByMining(player, hit.getBlockPos(), 1.0)) {
			info.setReturnValue(InteractionResult.PASS);
		}
	}

	@WrapMethod(method = "destroyBlock")
	private boolean mcextended$miningEnchantments(BlockPos pos, Operation<Boolean> original) {
		return MiningEnchantments.destroyBlock(this.player, pos, () -> original.call(pos));
	}
}
