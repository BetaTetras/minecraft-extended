package com.mcextended.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.enchant.Throwing;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lancée : à la première personne, l'arme se lève en arrière pendant la charge, comme un trident. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandThrowMixin {
	@WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;getUseAnimation()Lnet/minecraft/world/item/ItemUseAnimation;"))
	private ItemUseAnimation mcextended$throwPose(ItemStack stack, Operation<ItemUseAnimation> original,
			@Local(argsOnly = true) AbstractClientPlayer player) {
		return Throwing.showsThrowPose(player, stack) ? ItemUseAnimation.TRIDENT : original.call(stack);
	}
}
