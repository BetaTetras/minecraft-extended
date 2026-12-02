package com.mcextended.mixin;

import com.mcextended.elite.EliteManager;
import com.mcextended.enchant.Parry;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Quand un mob apparaît, on tire au sort s'il devient élite. */
@Mixin(Mob.class)
public abstract class MobMixin {
	/** Parade : une créature étourdie ne réfléchit plus. */
	@Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
	private void mcextended$stunned(CallbackInfo info) {
		Mob self = (Mob) (Object) this;
		if (Parry.isStunned(self)) {
			Parry.holdStill(self);
			info.cancel();
		}
	}

	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void mcextended$rollElite(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			@Nullable SpawnGroupData spawnData, CallbackInfoReturnable<SpawnGroupData> cir) {
		EliteManager.onMobSpawn((Mob) (Object) this, level, difficulty, reason);
	}
}
