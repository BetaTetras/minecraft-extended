package com.mcextended.client.mixin;

import com.mcextended.client.DrinkClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ivresse : la vue tangue. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"))
	private void mcextended$drunkSway(PoseStack pose, float partialTick, CallbackInfo info) {
		DrinkClient.sway(pose, partialTick);
	}
}
