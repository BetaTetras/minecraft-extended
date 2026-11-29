package com.mcextended.event;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;

/**
 * Éclipse : en plein jour, le soleil s'éteint pendant 5 minutes. La nuit tombe d'un coup,
 * et tous les monstres qui apparaissent sont des élites. Puis le jour revient comme si de rien n'était.
 */
public class EclipseEvent extends WorldEvent {
	private static final int LENGTH = 20 * 60 * 5;
	private final Set<UUID> fallen = new HashSet<>();
	private long savedDayTime;
	private boolean darkened;

	@Override
	public String id() {
		return "eclipse";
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
		return LENGTH;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		long timeOfDay = level.getDayTime() % 24000L;
		if (timeOfDay > 11000 && timeOfDay < 23000) {
			if (!forced) {
				return false;
			}
			level.setDayTime(level.getDayTime() - timeOfDay + 6000);
			timeOfDay = 6000;
		}
		savedDayTime = level.getDayTime();
		// Même jour, mais en pleine nuit : le compteur de jours (et donc la menace) ne bouge pas.
		level.setDayTime(savedDayTime - timeOfDay + 17000);
		darkened = true;
		for (ServerPlayer other : level.players()) {
			level.playSound(null, other.getX(), other.getY(), other.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.AMBIENT, 0.5F, 0.4F);
		}
		broadcast(Component.translatable("mcextended.event.eclipse.start"));
		return true;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (time % 60 == 0) {
			for (ServerPlayer other : level.players()) {
				ExtraSpawns.around(level, other, 2, random);
			}
		}
	}

	@Override
	protected void onTimeout(ServerPlayer player) {
		finish(true, Component.translatable("mcextended.event.eclipse.win"));
	}

	@Override
	protected void onPlayerDeath(ServerPlayer player) {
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
	protected void cleanup() {
		super.cleanup();
		// Le soleil revient, à l'heure où il aurait dû être.
		if (darkened) {
			level.setDayTime(savedDayTime + (level.getGameTime() - startTime));
		}
	}

	@Override
	protected BossEvent.BossBarOverlay barOverlay() {
		return BossEvent.BossBarOverlay.NOTCHED_10;
	}
}
