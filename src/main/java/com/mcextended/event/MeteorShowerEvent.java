package com.mcextended.event;

import com.mcextended.meteor.MeteorFall;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Pluie d'étoiles filantes : toute la nuit, des traînées lumineuses traversent le ciel.
 * Ce n'est pas un combat : elle a son propre tirage et ne bloque pas les autres événements.
 * Une pluie sur 4, une vraie météorite tombe près du joueur (voir {@link MeteorFall}).
 * Lancée par commande, la météorite tombe à coup sûr, 10 secondes après le début.
 */
public class MeteorShowerEvent extends WorldEvent {
	/** Chance de pluie à chaque tombée d'une nuit claire. */
	public static final double CHANCE = 0.10;
	/** Une pluie sur 4 fait tomber une vraie météorite. */
	public static final double METEOR_CHANCE = 0.25;

	private int length;
	/** Moment (en ticks depuis le début) où la météorite tombe, ou -1 s'il n'y en a pas. */
	private long meteorAt = -1;

	@Override
	public String id() {
		return "meteorites";
	}

	@Override
	public EventTier tier() {
		return EventTier.RARE;
	}

	@Override
	public boolean levelWide() {
		return true;
	}

	@Override
	public boolean exclusive() {
		return false;
	}

	@Override
	protected int duration() {
		return length;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		if (level.dimension() != Level.OVERWORLD) {
			return false;
		}
		long timeOfDay = level.getDayTime() % 24000L;
		if (timeOfDay < 12500 || timeOfDay > 22000) {
			if (!forced) {
				return false;
			}
			// Lancée de jour par commande : la nuit tombe.
			level.setDayTime(level.getDayTime() - timeOfDay + 13000);
			timeOfDay = 13000;
		}
		if (forced && level.isRaining()) {
			level.setWeatherParameters(20 * 60 * 10, 0, false, false);
		}
		length = (int) Math.max(20 * 60, 23000 - timeOfDay);
		if (forced) {
			meteorAt = 20 * 10;
		} else if (random.nextDouble() < METEOR_CHANCE) {
			meteorAt = (long) (length * (0.1 + random.nextDouble() * 0.6));
		}
		// Un carillon cristallin annonce les étoiles filantes.
		for (ServerPlayer other : level.players()) {
			level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 1.5F, 1.4F);
		}
		return true;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (!level.isRaining()) {
			for (ServerPlayer other : level.players()) {
				if (random.nextFloat() < 0.6F) {
					shootingStar(other);
				}
			}
		}
		if (meteorAt >= 0 && time - startTime >= meteorAt) {
			meteorAt = -1;
			BlockPos target = MeteorFall.findTarget(level, player, random);
			if (target != null) {
				MeteorFall.launch(level, target, !forced && random.nextFloat() < MeteorFall.EMPTY_CHANCE, random);
			}
		}
	}

	/** Une étoile filante : une traînée de particules qui file en travers du ciel, loin au-dessus du joueur. */
	private void shootingStar(ServerPlayer player) {
		double angle = random.nextDouble() * Math.PI * 2.0;
		double dist = 30 + random.nextDouble() * 70;
		double height = Math.max(player.getY() + 50 + random.nextDouble() * 40, level.getSeaLevel() + 90);
		Vec3 start = new Vec3(player.getX() + Math.cos(angle) * dist, height, player.getZ() + Math.sin(angle) * dist);
		double dir = random.nextDouble() * Math.PI * 2.0;
		Vec3 motion = new Vec3(Math.cos(dir), -0.25 - random.nextDouble() * 0.2, Math.sin(dir)).normalize();
		int points = 14 + random.nextInt(10);
		for (int i = 0; i < points; i++) {
			Vec3 p = start.add(motion.scale(i * 0.9));
			double speed = 1.2 + i * 0.05;
			// Avec un compte de 0, les trois valeurs suivantes sont la direction : la traînée file dans le ciel.
			level.sendParticles(player, ParticleTypes.END_ROD, true, true, p.x, p.y, p.z, 0, motion.x, motion.y, motion.z, speed);
		}
		level.sendParticles(player, ParticleTypes.FIREWORK, true, true, start.x, start.y, start.z, 0, motion.x, motion.y, motion.z, 1.6);
	}

	@Override
	protected void onTimeout(ServerPlayer player) {
		finish(false);
	}

	/** Mourir ne fait rien : ce n'est pas un combat. */
	@Override
	protected void onPlayerDeath(ServerPlayer player) {
	}

	@Override
	protected void reward(ServerPlayer player) {
	}

	@Override
	protected BossEvent.BossBarOverlay barOverlay() {
		return BossEvent.BossBarOverlay.PROGRESS;
	}

	/** Pour les tests : vrai si une météorite doit encore tomber pendant cette pluie. */
	public boolean meteorPending() {
		return meteorAt >= 0;
	}
}
