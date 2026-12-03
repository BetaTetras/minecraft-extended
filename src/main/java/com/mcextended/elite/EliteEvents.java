package com.mcextended.elite;

import com.mcextended.event.ChallengeEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Tout ce qui se passe en jeu autour des élites : traits, boss bar, mort, récompenses. */
public final class EliteEvents {
	/** Fréquence de mise à jour des élites (en ticks, 20 ticks = 1 seconde). */
	private static final int UPDATE_INTERVAL = 10;
	private static final double BOSS_BAR_RANGE = 48.0;

	/** Élites actuellement chargés dans le monde. */
	private static final Set<Mob> TRACKED = new HashSet<>();
	private static final Map<Mob, EliteState> STATES = new HashMap<>();
	private static final Map<Mob, ServerBossEvent> BOSS_BARS = new HashMap<>();
	private static final List<PendingExplosion> PENDING_EXPLOSIONS = new ArrayList<>();

	/** État temporaire d'un élite (temps de recharge de ses capacités). */
	private static final class EliteState {
		long nextSummon = -1;
		int summons;
		long nextTeleport;
		long nextOreBite;
	}

	private record PendingExplosion(ServerLevel level, Vec3 pos, float power, long explodeAt) {
	}

	private EliteEvents() {
	}

	public static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mob mob && EliteManager.isElite(mob)) {
				TRACKED.add(mob);
				// Garde les noms à jour si le format change entre deux versions du mod.
				EliteManager.refreshName(mob);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof Mob mob) {
				untrack(mob);
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(EliteEvents::onWorldTick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register(EliteEvents::afterDamage);
		ServerLivingEntityEvents.AFTER_DEATH.register(EliteEvents::afterDeath);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BOSS_BARS.values().forEach(ServerBossEvent::removeAllPlayers);
			BOSS_BARS.clear();
			TRACKED.clear();
			STATES.clear();
			PENDING_EXPLOSIONS.clear();
		});
	}

	private static void untrack(Mob mob) {
		TRACKED.remove(mob);
		STATES.remove(mob);
		ServerBossEvent bar = BOSS_BARS.remove(mob);
		if (bar != null) {
			bar.removeAllPlayers();
		}
	}

	// ------------------------------------------------------------------
	// Tick
	// ------------------------------------------------------------------

	private static void onWorldTick(ServerLevel level) {
		long time = level.getGameTime();
		tickExplosions(level, time);
		if (time % UPDATE_INTERVAL != 0) {
			return;
		}
		for (Mob mob : new ArrayList<>(TRACKED)) {
			if (mob.isRemoved()) {
				untrack(mob);
				continue;
			}
			if (mob.level() != level || !mob.isAlive()) {
				continue;
			}
			EliteRank rank = EliteManager.getRank(mob);
			if (rank == null) {
				continue;
			}
			EliteState state = STATES.computeIfAbsent(mob, m -> new EliteState());
			spawnRankParticles(level, mob, rank);
			if (EliteManager.hasTrait(mob, EliteTrait.REGENERANT) && time % 20 == 0 && mob.getHealth() < mob.getMaxHealth()) {
				mob.heal(mob.getMaxHealth() * 0.02F);
			}
			if (EliteManager.hasTrait(mob, EliteTrait.INVOCATEUR)) {
				tickSummoner(level, mob, state, time);
			}
			if (EliteManager.hasTrait(mob, EliteTrait.TELEPORTEUR)) {
				tickTeleporter(level, mob, state, time);
			}
			state.nextOreBite = EliteEvolution.tickOreEating(level, mob, time, state.nextOreBite);
			boolean nemesis = NemesisManager.isNemesis(mob);
			if (nemesis) {
				NemesisManager.tickTaunt(level, mob, time);
			}
			if (rank == EliteRank.NETHERITE || nemesis) {
				updateBossBar(level, mob, rank, nemesis);
			} else {
				removeBossBar(mob);
			}
		}
	}

	private static void spawnRankParticles(ServerLevel level, Mob mob, EliteRank rank) {
		ParticleOptions particle = switch (rank) {
			case OR -> ParticleTypes.WAX_ON;
			case DIAMANT -> ParticleTypes.END_ROD;
			case NETHERITE -> ParticleTypes.SOUL_FIRE_FLAME;
			default -> null;
		};
		if (particle == null) {
			return;
		}
		double width = mob.getBbWidth() * 0.6;
		level.sendParticles(particle, mob.getX(), mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(),
				rank == EliteRank.NETHERITE ? 3 : 1, width, mob.getBbHeight() * 0.4, width, 0.01);
		if (rank == EliteRank.NETHERITE) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + 0.2, mob.getZ(), 1, width, 0.1, width, 0.0);
		}
	}

	private static void tickSummoner(ServerLevel level, Mob mob, EliteState state, long time) {
		LivingEntity target = mob.getTarget();
		if (target == null || state.summons >= 3) {
			return;
		}
		if (state.nextSummon < 0) {
			state.nextSummon = time + 40; // 2 secondes de préparation après avoir repéré sa cible
			return;
		}
		if (time < state.nextSummon) {
			return;
		}
		state.nextSummon = time + 240;
		state.summons++;
		int summoned = 0;
		for (int i = 0; i < 2; i++) {
			if (summonMinion(level, mob, target)) {
				summoned++;
			}
		}
		if (summoned > 0) {
			level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.0F, 0.8F);
			level.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + 1.0, mob.getZ(), 20, 0.6, 0.6, 0.6, 0.05);
		}
	}

	private static boolean summonMinion(ServerLevel level, Mob mob, LivingEntity target) {
		EntityType<?> type = mob.getType();
		RandomSource random = mob.getRandom();
		for (int attempt = 0; attempt < 6; attempt++) {
			Entity entity = type.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (!(entity instanceof Mob minion)) {
				return false;
			}
			double x = mob.getX() + (random.nextDouble() - 0.5) * 5.0;
			double z = mob.getZ() + (random.nextDouble() - 0.5) * 5.0;
			minion.snapTo(x, mob.getY(), z, random.nextFloat() * 360.0F, 0.0F);
			if (!level.noCollision(minion)) {
				continue;
			}
			minion.finalizeSpawn(level, level.getCurrentDifficultyAt(minion.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
			minion.addTag(EliteManager.TAG_MINION);
			ChallengeEvent.joinChallenge(mob, minion);
			minion.setTarget(target);
			level.addFreshEntityWithPassengers(minion);
			level.sendParticles(ParticleTypes.POOF, minion.getX(), minion.getY() + 0.5, minion.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
			return true;
		}
		return false;
	}

	private static void tickTeleporter(ServerLevel level, Mob mob, EliteState state, long time) {
		LivingEntity target = mob.getTarget();
		if (target == null || time < state.nextTeleport) {
			return;
		}
		double distance = mob.distanceToSqr(target);
		if (distance < 7 * 7 || distance > 32 * 32) {
			return;
		}
		state.nextTeleport = time + 160;
		RandomSource random = mob.getRandom();
		double fromX = mob.getX();
		double fromY = mob.getY();
		double fromZ = mob.getZ();
		for (int attempt = 0; attempt < 10; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double radius = 2.0 + random.nextDouble() * 2.0;
			double x = target.getX() + Math.cos(angle) * radius;
			double z = target.getZ() + Math.sin(angle) * radius;
			if (mob.randomTeleport(x, target.getY(), z, true)) {
				level.playSound(null, fromX, fromY, fromZ, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.7F);
				level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.7F);
				level.sendParticles(ParticleTypes.PORTAL, fromX, fromY + 1.0, fromZ, 30, 0.4, 0.8, 0.4, 0.2);
				return;
			}
		}
	}

	private static void removeBossBar(Mob mob) {
		ServerBossEvent bar = BOSS_BARS.remove(mob);
		if (bar != null) {
			bar.removeAllPlayers();
		}
	}

	/** Boss bar rouge pour les Netherite, violette pour les ennemis jurés. */
	private static void updateBossBar(ServerLevel level, Mob mob, EliteRank rank, boolean nemesis) {
		ServerBossEvent bar = BOSS_BARS.computeIfAbsent(mob, m ->
				new ServerBossEvent(m.getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));
		bar.setName(mob.getDisplayName());
		bar.setColor(rank == EliteRank.NETHERITE ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
		bar.setProgress(Math.max(0.0F, Math.min(1.0F, mob.getHealth() / mob.getMaxHealth())));
		Component warning = Component.translatable(nemesis ? "mcextended.message.nemesis_nearby" : "mcextended.message.netherite_nearby");

		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) {
			if (player.isRemoved() || player.level() != level) {
				bar.removePlayer(player);
			}
		}
		for (ServerPlayer player : level.players()) {
			boolean near = !player.isSpectator() && player.distanceToSqr(mob) < BOSS_BAR_RANGE * BOSS_BAR_RANGE;
			boolean shown = bar.getPlayers().contains(player);
			if (near && !shown) {
				bar.addPlayer(player);
				player.displayClientMessage(warning, true);
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.35F, 0.6F);
			} else if (!near && shown) {
				bar.removePlayer(player);
			}
		}
	}

	private static void tickExplosions(ServerLevel level, long time) {
		Iterator<PendingExplosion> it = PENDING_EXPLOSIONS.iterator();
		List<PendingExplosion> ready = new ArrayList<>();
		while (it.hasNext()) {
			PendingExplosion explosion = it.next();
			if (explosion.level() != level) {
				continue;
			}
			if (time >= explosion.explodeAt()) {
				ready.add(explosion);
				it.remove();
			} else if (time % 4 == 0) {
				Vec3 p = explosion.pos();
				level.sendParticles(ParticleTypes.SMOKE, p.x, p.y + 0.5, p.z, 6, 0.3, 0.3, 0.3, 0.02);
				level.sendParticles(ParticleTypes.FLAME, p.x, p.y + 0.5, p.z, 2, 0.2, 0.2, 0.2, 0.01);
			}
		}
		for (PendingExplosion explosion : ready) {
			Vec3 p = explosion.pos();
			// NONE = ne casse pas les blocs, mais fait très mal.
			level.explode(null, p.x, p.y, p.z, explosion.power(), Level.ExplosionInteraction.NONE);
		}
	}

	// ------------------------------------------------------------------
	// Dégâts et mort
	// ------------------------------------------------------------------

	private static void afterDamage(LivingEntity victim, DamageSource source, float baseDamage, float damageTaken, boolean blocked) {
		if (damageTaken <= 0 || !(victim.level() instanceof ServerLevel level) || source.is(DamageTypes.THORNS)) {
			return;
		}
		Entity attacker = source.getEntity();

		// Un élite frappe quelqu'un : effets à l'impact.
		if (attacker instanceof Mob mob && mob.isAlive() && attacker != victim && EliteManager.isElite(mob)) {
			EliteRank rank = EliteManager.getRank(mob);
			if (EliteManager.hasTrait(mob, EliteTrait.VAMPIRIQUE)) {
				mob.heal(Math.max(1.0F, damageTaken * 0.5F));
				level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 4, 0.3, 0.2, 0.3, 0.1);
			}
			if (EliteManager.hasTrait(mob, EliteTrait.ENFLAMME)) {
				victim.igniteForSeconds(4.0F + (rank == null ? 0 : rank.ordinal()));
			}
			if (EliteManager.hasTrait(mob, EliteTrait.GLACIAL)) {
				victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), mob);
				level.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(), victim.getY() + 1.0, victim.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
			}
			if (EliteManager.hasTrait(mob, EliteTrait.TOXIQUE)) {
				boolean wither = rank != null && rank.isAtLeast(EliteRank.DIAMANT);
				victim.addEffect(new MobEffectInstance(wither ? MobEffects.WITHER : MobEffects.POISON, 80, 0), mob);
			}
		}

		// On frappe un élite épineux au corps à corps : il renvoie une partie des dégâts.
		if (EliteManager.isElite(victim) && EliteManager.hasTrait(victim, EliteTrait.EPINEUX)
				&& attacker instanceof LivingEntity living && attacker != victim && source.getDirectEntity() == attacker) {
			living.hurtServer(level, level.damageSources().thorns(victim), Math.max(1.0F, damageTaken * 0.3F));
		}
	}

	private static void afterDeath(LivingEntity entity, DamageSource source) {
		// Un élite qui tue un villageois ou un golem de fer gagne des points d'évolution.
		if (source.getEntity() instanceof Mob killer && killer.isAlive() && EliteManager.isElite(killer)
				&& killer.level() instanceof ServerLevel killerLevel) {
			if (entity instanceof AbstractVillager) {
				EliteEvolution.addPoints(killerLevel, killer, 5);
			} else if (entity instanceof IronGolem) {
				EliteEvolution.addPoints(killerLevel, killer, 8);
			}
		}

		if (!(entity instanceof Mob mob) || !EliteManager.isElite(mob) || !(mob.level() instanceof ServerLevel level)) {
			return;
		}
		EliteRank rank = EliteManager.getRank(mob);
		if (rank == null) {
			return;
		}
		ServerBossEvent bar = BOSS_BARS.remove(mob);
		if (bar != null) {
			bar.removeAllPlayers();
		}

		if (EliteManager.hasTrait(mob, EliteTrait.EXPLOSIF)) {
			float power = 2.0F + rank.ordinal() * 0.3F;
			PENDING_EXPLOSIONS.add(new PendingExplosion(level, mob.position(), power, level.getGameTime() + 30));
			level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 1.0F, 1.0F);
		}

		// Récompenses seulement si c'est un joueur qui l'a tué (pas de ferme automatique).
		if (source.getEntity() instanceof Player player) {
			EliteRewards.drop(level, mob, rank);
			if (rank == EliteRank.NETHERITE && !NemesisManager.isNemesis(mob)) {
				level.getServer().getPlayerList().broadcastSystemMessage(
						Component.translatable("mcextended.message.netherite_slain", player.getDisplayName(), mob.getDisplayName()), false);
			}
		}
	}
}
