package com.mcextended.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/** Apparitions de monstres supplémentaires autour des joueurs (lune de sang, éclipse). */
final class ExtraSpawns {
	private static final int MAX_HOSTILES_NEARBY = 45;

	private ExtraSpawns() {
	}

	/** Fait apparaître {@code count} monstres dans l'obscurité, entre 20 et 40 blocs du joueur. */
	static void around(ServerLevel level, ServerPlayer player, int count, RandomSource random) {
		if (player.isSpectator() || level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64), mob -> mob instanceof Enemy).size() >= MAX_HOSTILES_NEARBY) {
			return;
		}
		for (int i = 0; i < count; i++) {
			BlockPos pos = EventSpawns.findStandingPos(level, player.blockPosition(), 20, 40, random, 6);
			if (pos == null || !EventSpawns.isDark(level, pos)) {
				continue;
			}
			float roll = random.nextFloat();
			EntityType<? extends Mob> type = roll < 0.35F ? EntityType.ZOMBIE
					: roll < 0.65F ? EntityType.SKELETON
					: roll < 0.85F ? EntityType.SPIDER
					: EntityType.CREEPER;
			Mob mob = type.create(level, EntitySpawnReason.NATURAL);
			if (mob == null) {
				continue;
			}
			mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
			if (!level.noCollision(mob)) {
				mob.discard();
				continue;
			}
			// NATURAL : ces monstres peuvent devenir élites (et le seront plus souvent pendant l'événement).
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
			level.addFreshEntityWithPassengers(mob);
		}
	}
}
