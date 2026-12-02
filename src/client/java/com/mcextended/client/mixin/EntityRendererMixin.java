package com.mcextended.client.mixin;

import com.mcextended.client.PremonitionClient;
import com.mcextended.elite.EliteManager;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Au-dessus d'un élite, seule son icône est affichée (son nom reste utilisé dans les messages).
 * Prémonition : le monstre que toucherait la flèche a un contour rouge.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "getNameTag", at = @At("HEAD"), cancellable = true)
	private void mcextended$eliteIcon(Entity entity, CallbackInfoReturnable<Component> info) {
		Component icon = EliteManager.nameIcon(entity.getCustomName());
		if (icon != null) {
			info.setReturnValue(icon);
		}
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mcextended$premonition(Entity entity, EntityRenderState state, float partialTick, CallbackInfo info) {
		if (PremonitionClient.isTarget(entity)) {
			state.outlineColor = PremonitionClient.OUTLINE_COLOR;
		}
	}
}
