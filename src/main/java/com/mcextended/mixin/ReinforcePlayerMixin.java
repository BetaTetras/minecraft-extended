package com.mcextended.mixin;

import com.mcextended.reinforce.ReinforceEffect;
import com.mcextended.reinforce.Reinforcement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Renforcement « Mou » : pas non plus de recul en plus (sprint, Recul). */
@Mixin(Player.class)
public abstract class ReinforcePlayerMixin {
	@Inject(method = "causeExtraKnockback", at = @At("HEAD"), cancellable = true)
	private void mcextended$softWeapon(Entity target, float strength, Vec3 movement, CallbackInfo info) {
		if (Reinforcement.has(((Player) (Object) this).getMainHandItem(), ReinforceEffect.MOU)) {
			info.cancel();
		}
	}
}
