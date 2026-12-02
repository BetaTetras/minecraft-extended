package com.mcextended.client.mixin;

import com.mcextended.client.ChargedStrikeClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enchantement Chargement : à la première personne, l'arme se baisse pendant la charge. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	/** Le premier clic droit ne doit pas faire plonger puis remonter l'épée. */
	@Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
	private void mcextended$noEquipDip(InteractionHand hand, CallbackInfo info) {
		if (hand == InteractionHand.MAIN_HAND && ChargedStrikeClient.isCharging()) {
			info.cancel();
		}
	}

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void mcextended$lowerWeapon(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
			float swing, ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector collector, int light,
			CallbackInfo info) {
		float drop = ChargedStrikeClient.drop(partialTick);
		if (hand == InteractionHand.MAIN_HAND && drop > 0.001F) {
			pose.translate(0.0F, -0.35F * drop, 0.15F * drop);
			pose.mulPose(Axis.XP.rotationDegrees(-25.0F * drop));
		}
	}
}
