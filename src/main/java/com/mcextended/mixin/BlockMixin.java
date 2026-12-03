package com.mcextended.mixin;

import com.mcextended.cooking.SoupCauldronBlock;
import com.mcextended.enchant.MiningEnchantments;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Magnétisme : les objets des blocs vont dans l'inventaire, l'expérience apparaît sur le joueur.
 * Marmite : le chaudron d'eau plein et chauffé bout.
 */
@Mixin(Block.class)
public abstract class BlockMixin {
	@Inject(method = "popResource(Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At("HEAD"), cancellable = true)
	private static void mcextended$magnetItems(Level level, Supplier<ItemEntity> entity, ItemStack stack, CallbackInfo info) {
		ServerPlayer player = MiningEnchantments.collector();
		if (player != null && player.level() == level && !stack.isEmpty()) {
			// Ce qui ne rentre pas reste dans la pile et tombe normalement.
			player.getInventory().add(stack);
			if (stack.isEmpty()) {
				info.cancel();
			}
		}
	}

	@ModifyArg(method = "popExperience", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"),
			index = 1)
	private Vec3 mcextended$magnetExperience(Vec3 position) {
		ServerPlayer player = MiningEnchantments.collector();
		return player != null ? player.position() : position;
	}

	@Inject(method = "animateTick", at = @At("HEAD"))
	private void mcextended$boilWaterCauldron(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo info) {
		SoupCauldronBlock.animateWaterCauldron(state, level, pos, random);
	}
}
