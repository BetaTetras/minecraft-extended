package com.mcextended.mixin;

import com.mcextended.meteor.StarLantern;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lanterne d'étoile : aucun monstre n'apparaît tout seul autour d'elle. */
@Mixin(NaturalSpawner.class)
public class NaturalSpawnerMixin {
	@Inject(method = "isValidPositionForMob", at = @At("HEAD"), cancellable = true)
	private static void mcextended$starLantern(ServerLevel level, Mob mob, double distance, CallbackInfoReturnable<Boolean> info) {
		if (mob.getType().getCategory() == MobCategory.MONSTER && StarLantern.protects(level, mob.blockPosition())) {
			info.setReturnValue(false);
		}
	}
}
