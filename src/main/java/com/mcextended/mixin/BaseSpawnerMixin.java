package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mcextended.cage.CageContent;
import com.mcextended.cage.RecoveredSpawnerBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Cage récupérée : chaque monstre apparu retire 1 à la réserve ; à 0, plus rien n'apparaît. */
@Mixin(BaseSpawner.class)
public class BaseSpawnerMixin {
	@WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean mcextended$useReserve(ServerLevel level, Entity entity, Operation<Boolean> original) {
		RecoveredSpawnerBlockEntity cage = RecoveredSpawnerBlockEntity.ticking();
		if (cage == null) {
			return original.call(level, entity);
		}
		if (!cage.hasReserve()) {
			return false;
		}
		entity.addTag(CageContent.SPAWNED_TAG);
		boolean added = original.call(level, entity);
		if (added) {
			cage.spawned();
		}
		return added;
	}
}
