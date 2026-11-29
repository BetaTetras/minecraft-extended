package com.mcextended.event;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;

/**
 * Lune de sang : toute une nuit rouge. Deux fois plus de monstres, deux fois plus d'élites,
 * et les élites évoluent deux fois plus vite. Ceux qui survivent jusqu'à l'aube sans mourir sont récompensés.
 */
public class BloodMoonEvent extends WorldEvent {
	private final Set<UUID> fallen = new HashSet<>();

	@Override
	public String id() {
		return "lune_de_sang";
	}

	@Override
	public EventTier tier() {
		return EventTier.TRES_RARE;
	}

	@Override
	public boolean levelWide() {
		return true;
	}

	@Override
	protected int duration() {
		return 20 * 60 * 12;
	}

	private long timeOfDay() {
		return level.getDayTime() % 24000L;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		long time = timeOfDay();
		if (time < 12500 || time > 22000) {
			if (!forced) {
				return false;
			}
			level.setDayTime(level.getDayTime() - time + 13000);
		}
		for (ServerPlayer other : level.players()) {
			level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.6F, 0.5F);
		}
		broadcast(Component.translatable("mcextended.event.lune_de_sang.start"));
		return true;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		long timeOfDay = timeOfDay();
		if (timeOfDay >= 23000 || timeOfDay < 12000) {
			finish(true, Component.translatable("mcextended.event.lune_de_sang.win"));
			return;
		}
		if (time % 20 == 0) {
			for (ServerPlayer other : level.players()) {
				level.sendParticles(ParticleTypes.CRIMSON_SPORE, other.getX(), other.getY() + 2.0, other.getZ(), 40, 10.0, 4.0, 10.0, 0.0);
			}
		}
		if (time % 60 == 0) {
			for (ServerPlayer other : level.players()) {
				ExtraSpawns.around(level, other, 2, random);
			}
		}
	}

	@Override
	protected void onPlayerDeath(ServerPlayer player) {
		// La lune de sang continue : celui qui meurt perd juste sa récompense.
		fallen.add(player.getUUID());
	}

	@Override
	protected void reward(ServerPlayer player) {
		for (ServerPlayer other : level.players()) {
			if (!fallen.contains(other.getUUID()) && other.isAlive()) {
				super.reward(other);
			}
		}
	}

	@Override
	protected float progress(long time) {
		long timeOfDay = timeOfDay();
		return Math.max(0.0F, Math.min(1.0F, (23000 - timeOfDay) / 10000.0F));
	}

	@Override
	protected BossEvent.BossBarOverlay barOverlay() {
		return BossEvent.BossBarOverlay.NOTCHED_10;
	}
}
