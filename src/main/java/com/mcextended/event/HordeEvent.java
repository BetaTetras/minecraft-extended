package com.mcextended.event;

import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

/**
 * Horde de zombies : 10 à 40 zombies arrivent d'une direction, menés par un chef élite.
 * La taille, la composition et le nombre d'élites dépendent de la menace.
 * Le chef a toujours un rang au-dessus des autres élites. Tuer le chef disperse la horde.
 */
public class HordeEvent extends WorldEvent {
	private Mob leader;
	private int total;

	@Override
	public String id() {
		return "horde";
	}

	@Override
	public EventTier tier() {
		return EventTier.COMMUN;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		double menace = threat.total();
		BlockPos center = EventSpawns.findStandingPos(level, player.blockPosition(), 28, 36, random, 30);
		if (center == null) {
			return false;
		}
		int count = Math.min(40, 10 + (int) (menace * 0.3));
		int eliteCount = Math.min(6, 1 + (int) (menace / 20));
		EliteRank leaderRank = EventSpawns.atLeast(EventSpawns.maxRank(menace + 15), EliteRank.FER);
		EliteRank othersCap = EventSpawns.shift(leaderRank, -1);

		for (int i = 0; i < count; i++) {
			BlockPos pos = EventSpawns.findStandingPos(level, center, 0, 6, random, 8);
			Zombie zombie = EventSpawns.spawn(level, pickType(menace), pos != null ? pos : center, player, EntitySpawnReason.TRIGGERED);
			if (zombie == null) {
				continue;
			}
			if (menace >= 50 && random.nextFloat() < 0.10F) {
				zombie.setBaby(true);
			}
			if (menace >= 40) {
				zombie.setCanBreakDoors(true);
			}
			mobs.add(zombie);
		}
		if (mobs.isEmpty()) {
			return false;
		}
		total = mobs.size();
		leader = mobs.getFirst();
		if (leader instanceof Zombie zombie) {
			zombie.setBaby(false);
		}
		EventSpawns.makeElite(leader, leaderRank);
		for (int i = 1; i < Math.min(eliteCount, mobs.size()); i++) {
			EventSpawns.makeElite(mobs.get(i), EventSpawns.rollCapped(threat, random, othersCap));
		}

		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN, SoundSource.HOSTILE, 1.5F, 0.6F);
		broadcast(Component.translatable("mcextended.event.horde.start", total,
				EventSpawns.direction(player.position(), Vec3.atCenterOf(center)), leader.getDisplayName()));
		return true;
	}

	/** Composition selon la menace : zombies, puis zombies villageois et zombies du désert. */
	private EntityType<? extends Zombie> pickType(double menace) {
		float roll = random.nextFloat();
		if (menace >= 25 && roll < 0.20F) {
			return EntityType.HUSK;
		}
		if (menace >= 25 && roll < 0.30F) {
			return EntityType.ZOMBIE_VILLAGER;
		}
		return EntityType.ZOMBIE;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (time % 20 == 0) {
			retarget(player, 96);
		}
		if (aliveCount() == 0) {
			finish(true, Component.translatable("mcextended.event.horde.win"));
		}
	}

	@Override
	protected float progress(long time) {
		return total == 0 ? 0 : (float) aliveCount() / total;
	}

	@Override
	protected Component barTitle() {
		return Component.translatable("mcextended.event.horde.bar", aliveCount(), total);
	}

	@Override
	protected void onMobDeath(Mob mob, DamageSource source) {
		if (mob == leader) {
			ServerPlayer player = player();
			Vec3 from = player != null ? player.position() : mob.position();
			for (Mob other : mobs) {
				if (other != mob && other.isAlive()) {
					EventSpawns.flee(other, from);
				}
			}
			finish(true, Component.translatable("mcextended.event.horde.leader_slain", mob.getDisplayName()));
		}
	}

	public Mob leader() {
		return leader;
	}

	@Override
	protected void cleanup() {
		super.cleanup();
		// Une horde perdue ne reste pas indéfiniment : les zombies normaux redeviennent ordinaires,
		// les élites restent dangereux mais peuvent disparaître comme les autres.
		for (Mob mob : mobs) {
			if (mob.isAlive() && !EliteManager.isElite(mob)) {
				mob.setTarget(null);
			}
		}
	}
}
