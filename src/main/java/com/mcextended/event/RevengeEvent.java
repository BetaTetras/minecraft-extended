package com.mcextended.event;

import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import com.mcextended.elite.NemesisManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Revanche : un ennemi juré qui t'a déjà tué ne t'attend plus. Il vient te chercher,
 * accompagné d'une escorte de sa propre espèce. Le tuer met fin à l'événement.
 */
public class RevengeEvent extends WorldEvent {
	private Mob nemesis;

	@Override
	public String id() {
		return "revanche";
	}

	@Override
	public EventTier tier() {
		return EventTier.TRES_RARE;
	}

	@Override
	protected int duration() {
		return 20 * 60 * 8;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		nemesis = findNemesis(player);
		if (nemesis == null) {
			return false;
		}
		BlockPos pos = EventSpawns.findStandingPos(level, player.blockPosition(), 24, 32, random, 30);
		if (pos == null) {
			return false;
		}
		Vec3 from = nemesis.position();
		level.sendParticles(ParticleTypes.SOUL, from.x, from.y + 1.0, from.z, 30, 0.5, 1.0, 0.5, 0.05);
		nemesis.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		nemesis.getNavigation().stop();
		nemesis.setTarget(player);
		level.sendParticles(ParticleTypes.SOUL, nemesis.getX(), nemesis.getY() + 1.0, nemesis.getZ(), 30, 0.5, 1.0, 0.5, 0.05);

		EliteRank nemesisRank = EliteManager.getRank(nemesis);
		EliteRank escortCap = EventSpawns.shift(nemesisRank != null ? nemesisRank : EliteRank.FER, -1);
		int escorts = 3 + (int) (threat.total() / 20);
		@SuppressWarnings("unchecked")
		EntityType<? extends Mob> type = (EntityType<? extends Mob>) nemesis.getType();
		for (int i = 0; i < escorts; i++) {
			BlockPos escortPos = EventSpawns.findStandingPos(level, pos, 1, 5, random, 8);
			Mob escort = EventSpawns.spawn(level, type, escortPos != null ? escortPos : pos, player, EntitySpawnReason.TRIGGERED);
			if (escort != null) {
				EventSpawns.makeElite(escort, EventSpawns.rollCapped(threat, random, escortCap));
				mobs.add(escort);
			}
		}

		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 0.6F);
		broadcast(Component.translatable("mcextended.event.revanche.start", nemesis.getDisplayName(),
				EventSpawns.direction(player.position(), nemesis.position())));
		return true;
	}

	/** Un ennemi juré chargé dans le monde, qui a déjà tué ce joueur. */
	private Mob findNemesis(ServerPlayer player) {
		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(256), NemesisManager::isNemesis)) {
			if (mob.isAlive() && NemesisManager.hasKilled(mob, player)) {
				return mob;
			}
		}
		return null;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (nemesis == null || !nemesis.isAlive()) {
			finish(true, Component.translatable("mcextended.event.revanche.win"));
			return;
		}
		if (time % 20 == 0) {
			retarget(player, 96);
			if (nemesis.getTarget() == null && !player.isCreative()) {
				nemesis.setTarget(player);
			}
		}
	}

	@Override
	protected void onMobDeath(Mob mob, DamageSource source) {
		// L'ennemi juré n'est pas un mob d'événement (il existait avant) : sa mort est vue dans tick().
	}

	@Override
	protected float progress(long time) {
		return nemesis == null ? 0 : nemesis.getHealth() / nemesis.getMaxHealth();
	}

	@Override
	protected Component barTitle() {
		return nemesis == null ? super.barTitle() : Component.translatable("mcextended.event.revanche.bar", nemesis.getDisplayName());
	}

	public Mob nemesis() {
		return nemesis;
	}
}
