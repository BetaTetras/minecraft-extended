package com.mcextended.client.mixin;

import com.mcextended.meteor.MeteorContent;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Casque en astérite : on voit clair sous la lave (comme un spectateur). */
@Mixin(LavaFogEnvironment.class)
public abstract class LavaFogEnvironmentMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private void mcextended$asteriteLavaVision(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker delta, CallbackInfo info) {
		if (camera.entity() instanceof LivingEntity living && !living.isSpectator() && MeteorContent.hasHelmet(living)) {
			fog.environmentalStart = -8.0F;
			fog.environmentalEnd = renderDistance * 0.5F;
			fog.skyEnd = fog.environmentalEnd;
			fog.cloudEnd = fog.environmentalEnd;
		}
	}
}
