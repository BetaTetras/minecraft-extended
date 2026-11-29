package com.mcextended.event;

import com.mcextended.elite.EliteRank;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * Siège : quand tu es près de ton lit, ta base est attaquée de toutes parts en 3 vagues.
 * Vague 1 : zombies qui cassent les portes. Vague 2 : squelettes et creepers.
 * Vague 3 : un mélange, des vindicateurs (menace 50+) et un chef élite. Tiens jusqu'au bout.
 */
public class SiegeEvent extends WorldEvent {
	private static final int WAVES = 3;
	private BlockPos base;
	private int wave;
	private int waveSize;
	private long waveStart;

	@Override
	public String id() {
		return "siege";
	}

	@Override
	public EventTier tier() {
		return EventTier.RARE;
	}

	@Override
	protected int duration() {
		return 20 * 60 * 10;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		ServerPlayer.RespawnConfig respawn = player.getRespawnConfig();
		if (respawn != null && respawn.respawnData().dimension() == level.dimension()
				&& respawn.respawnData().pos().distSqr(player.blockPosition()) <= 48 * 48) {
			base = respawn.respawnData().pos();
		} else if (forced) {
			base = player.blockPosition();
		} else {
			return false;
		}
		broadcast(Component.translatable("mcextended.event.siege.start"));
		nextWave(player);
		return wave > 0 && !mobs.isEmpty();
	}

	private void nextWave(ServerPlayer player) {
		wave++;
		waveStart = level.getGameTime();
		double menace = threat.total();
		int count = 6 + (int) (menace / 10);
		int before = mobs.size();
		for (int i = 0; i < count; i++) {
			EntityType<? extends Mob> type = switch (wave) {
				case 1 -> EntityType.ZOMBIE;
				case 2 -> random.nextBoolean() ? EntityType.SKELETON : EntityType.CREEPER;
				default -> {
					float roll = random.nextFloat();
					if (menace >= 50 && i < 2) {
						yield EntityType.VINDICATOR;
					}
					yield roll < 0.35F ? EntityType.ZOMBIE : roll < 0.65F ? EntityType.SKELETON : roll < 0.85F ? EntityType.SPIDER : EntityType.CREEPER;
				}
			};
			BlockPos pos = EventSpawns.findStandingPos(level, base, 22, 32, random, 12);
			if (pos == null) {
				continue;
			}
			// Les assiégeants peuvent être élites comme des monstres normaux.
			Mob mob = EventSpawns.spawn(level, type, pos, player, EntitySpawnReason.NATURAL);
			if (mob instanceof Zombie zombie) {
				zombie.setCanBreakDoors(true);
			}
			if (mob != null) {
				mobs.add(mob);
			}
		}
		waveSize = mobs.size() - before;
		if (wave == WAVES && waveSize > 0) {
			EliteRank leaderRank = EventSpawns.atLeast(EventSpawns.maxRank(menace + 20), EliteRank.OR);
			EventSpawns.makeElite(mobs.get(before), leaderRank);
		}
		level.playSound(null, base.getX(), base.getY(), base.getZ(), SoundEvents.RAID_HORN, SoundSource.HOSTILE, 2.0F, 0.8F + wave * 0.1F);
		broadcast(Component.translatable("mcextended.event.siege.wave", wave, WAVES));
	}

	private int waveAlive() {
		int alive = 0;
		for (int i = Math.max(0, mobs.size() - waveSize); i < mobs.size(); i++) {
			if (mobs.get(i).isAlive()) {
				alive++;
			}
		}
		return alive;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (time % 20 == 0) {
			retarget(player, 96);
		}
		int alive = waveAlive();
		if (wave < WAVES && (alive <= 2 || time - waveStart > 20 * 120)) {
			nextWave(player);
		} else if (wave == WAVES && aliveCount() == 0) {
			finish(true, Component.translatable("mcextended.event.siege.win"));
		}
	}

	@Override
	protected float progress(long time) {
		return waveSize == 0 ? 0 : (float) waveAlive() / waveSize;
	}

	public int wave() {
		return wave;
	}

	@Override
	protected Component barTitle() {
		return Component.translatable("mcextended.event.siege.bar", wave, WAVES, waveAlive());
	}
}
