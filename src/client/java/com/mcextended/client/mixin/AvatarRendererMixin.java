package com.mcextended.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.enchant.Throwing;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lancée : vu de l'extérieur, le joueur qui bande un lancer lève l'arme comme un trident. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@WrapOperation(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getUseAnimation()Lnet/minecraft/world/item/ItemUseAnimation;"))
	private static ItemUseAnimation mcextended$throwPose(ItemStack stack, Operation<ItemUseAnimation> original,
			@Local(argsOnly = true) Avatar avatar) {
		return Throwing.showsThrowPose(avatar, stack) ? ItemUseAnimation.TRIDENT : original.call(stack);
	}
}
