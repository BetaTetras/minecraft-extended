package com.mcextended.event;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteThreat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * Déclenche les événements aléatoires et les fait tourner.
 *
 * <p>À chaque tombée de la nuit, chaque joueur a une chance de subir un événement :
 * commun (25 %), rare (8 %, menace 20+), très rare (3 %, menace 50+).
 * L'éclipse se tire à midi.
 */
public final class EventManager {
	private static final double COMMON_CHANCE = 0.25;
	private static final double RARE_CHANCE = 0.08;
	private static final double VERY_RARE_CHANCE = 0.03;
	private static final double ECLIPSE_CHANCE = 0.04;
	/** Pas d'événement naturel les premiers jours. */
	private static final long GRACE_DAYS = 2;

	/** Quand un événement peut se déclencher tout seul. */
	public enum When { NIGHT, NOON, OWN_ROLL, /** Jamais tout seul : lancé par un objet (cloche de défi). */ MANUAL }

	public record Definition(String id, EventTier tier, int minThreat, When when, Supplier<WorldEvent> factory) {
	}

	private static final Map<String, Definition> DEFINITIONS = new LinkedHashMap<>();
	private static final List<WorldEvent> ACTIVE = new CopyOnWriteArrayList<>();
	private static final Map<ResourceKey<Level>, Long> LAST_TIME_OF_DAY = new HashMap<>();

	private EventManager() {
	}

	static {
		define("horde", EventTier.COMMUN, 0, When.NIGHT, HordeEvent::new);
		define("regiment", EventTier.COMMUN, 10, When.NIGHT, RegimentEvent::new);
		define("infestation", EventTier.COMMUN, 0, When.NIGHT, InfestationEvent::new);
		define("siege", EventTier.RARE, 20, When.NIGHT, SiegeEvent::new);
		define("festin", EventTier.RARE, 20, When.NIGHT, FeastEvent::new);
		define("breche", EventTier.RARE, 30, When.NIGHT, BreachEvent::new);
		define("lune_de_sang", EventTier.TRES_RARE, 50, When.NIGHT, BloodMoonEvent::new);
		define("revanche", EventTier.TRES_RARE, 30, When.NIGHT, RevengeEvent::new);
		define("eclipse", EventTier.TRES_RARE, 50, When.NOON, EclipseEvent::new);
		// Pas un combat : son propre tirage (10 % par nuit claire), voir rollMeteorShower.
		define("meteorites", EventTier.RARE, 0, When.OWN_ROLL, MeteorShowerEvent::new);
		// Lancé par le joueur avec la cloche de défi, jamais au hasard.
		define(ChallengeKind.OVERWORLD.eventId(), EventTier.RARE, 0, When.MANUAL, () -> new ChallengeEvent(ChallengeKind.OVERWORLD));
		define(ChallengeKind.NETHER.eventId(), EventTier.RARE, 0, When.MANUAL, () -> new ChallengeEvent(ChallengeKind.NETHER));
		define(ChallengeKind.END.eventId(), EventTier.RARE, 0, When.MANUAL, () -> new ChallengeEvent(ChallengeKind.END));
	}

	private static void define(String id, EventTier tier, int minThreat, When when, Supplier<WorldEvent> factory) {
		DEFINITIONS.put(id, new Definition(id, tier, minThreat, when, factory));
	}

	public static Map<String, Definition> definitions() {
		return DEFINITIONS;
	}

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(EventManager::onWorldTick);
		ServerLivingEntityEvents.AFTER_DEATH.register(EventManager::afterDeath);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stopAll());
	}

	// ------------------------------------------------------------------
	// Démarrer / arrêter
	// ------------------------------------------------------------------

	/** Lance un événement sur un joueur. Renvoie faux s'il ne peut pas démarrer ici. */
	public static boolean start(String id, ServerPlayer player) {
		return start(id, player, false) != null;
	}

	/**
	 * Lance un événement. {@code forced} (commande) contourne les conditions qui peuvent l'être
	 * (lit pour le siège, Nether pour la brèche, heure pour la lune de sang et l'éclipse).
	 * Renvoie l'événement lancé, ou {@code null}.
	 */
	public static WorldEvent start(String id, ServerPlayer player, boolean forced) {
		Definition definition = DEFINITIONS.get(id);
		if (definition == null || !(player.level() instanceof ServerLevel level)) {
			return null;
		}
		WorldEvent event = definition.factory().get();
		if (event.exclusive() && hasEvent(player)) {
			return null;
		}
		if (event.levelWide() && hasLevelWide(level, event.getClass())) {
			return null;
		}
		if (!event.begin(level, player, forced)) {
			return null;
		}
		ACTIVE.add(event);
		MinecraftExtended.LOGGER.info("Événement « {} » lancé sur {}", id, player.getPlainTextName());
		return event;
	}

	/** Arrête tous les événements visant ce joueur. Renvoie le nombre arrêté. */
	public static int stop(ServerPlayer player) {
		int stopped = 0;
		for (WorldEvent event : List.copyOf(ACTIVE)) {
			if (event.playerId().equals(player.getUUID())) {
				event.finish(false, null);
				stopped++;
			}
		}
		ACTIVE.removeIf(WorldEvent::isFinished);
		return stopped;
	}

	private static void stopAll() {
		for (WorldEvent event : List.copyOf(ACTIVE)) {
			event.finish(false, null);
		}
		ACTIVE.clear();
		LAST_TIME_OF_DAY.clear();
	}

	public static boolean hasEvent(ServerPlayer player) {
		for (WorldEvent event : ACTIVE) {
			if (!event.isFinished() && event.exclusive() && event.playerId().equals(player.getUUID())) {
				return true;
			}
		}
		return false;
	}

	public static List<WorldEvent> active() {
		return List.copyOf(ACTIVE);
	}

	private static boolean hasLevelWide(ServerLevel level, Class<?> type) {
		for (WorldEvent event : ACTIVE) {
			if (!event.isFinished() && event.level() == level && type.isInstance(event)) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------
	// Effets globaux (lune de sang, éclipse)
	// ------------------------------------------------------------------

	/** Multiplie la chance qu'un monstre devienne élite. L'éclipse rend tous les monstres élites. */
	public static double eliteChanceMultiplier(ServerLevel level) {
		if (hasLevelWide(level, EclipseEvent.class)) {
			return 100.0;
		}
		return hasLevelWide(level, BloodMoonEvent.class) ? 2.0 : 1.0;
	}

	/** Pendant la lune de sang, les élites évoluent deux fois plus vite. */
	public static int evolutionMultiplier(ServerLevel level) {
		return hasLevelWide(level, BloodMoonEvent.class) ? 2 : 1;
	}

	// ------------------------------------------------------------------
	// Tick et déclenchement naturel
	// ------------------------------------------------------------------

	private static void onWorldTick(ServerLevel level) {
		long time = level.getGameTime();
		if (time % 10 == 0) {
			for (WorldEvent event : List.copyOf(ACTIVE)) {
				if (event.level() == level && !event.isFinished()) {
					event.update(time);
				}
			}
			ACTIVE.removeIf(WorldEvent::isFinished);
		}

		if (level.dimension() != Level.OVERWORLD) {
			return;
		}
		long timeOfDay = level.getDayTime() % 24000L;
		Long previous = LAST_TIME_OF_DAY.put(level.dimension(), timeOfDay);
		if (previous != null && level.getDayTime() / 24000L >= GRACE_DAYS) {
			if (previous < 13000 && timeOfDay >= 13000) {
				rollFor(level, When.NIGHT);
				rollMeteorShower(level);
			}
			if (previous < 6000 && timeOfDay >= 6000) {
				rollFor(level, When.NOON);
			}
		}
	}

	private static void rollFor(ServerLevel level, When when) {
		RandomSource random = level.getRandom();
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || hasEvent(player)) {
				continue;
			}
			EliteThreat.Result threat = EliteThreat.compute(level, player.blockPosition(), level.getCurrentDifficultyAt(player.blockPosition()));
			EventTier tier = rollTier(random, threat.total(), when);
			if (tier == null) {
				continue;
			}
			List<Definition> candidates = new ArrayList<>();
			for (Definition definition : DEFINITIONS.values()) {
				if (definition.tier() == tier && definition.when() == when && threat.total() >= definition.minThreat()) {
					candidates.add(definition);
				}
			}
			// On essaie les candidats dans un ordre aléatoire : certains ne peuvent pas démarrer partout.
			while (!candidates.isEmpty()) {
				Definition picked = candidates.remove(random.nextInt(candidates.size()));
				if (start(picked.id(), player)) {
					break;
				}
			}
		}
	}

	/** La pluie de météorites : 10 % de chance par nuit claire, sur un joueur au hasard (elle touche toute la dimension). */
	private static void rollMeteorShower(ServerLevel level) {
		RandomSource random = level.getRandom();
		if (level.isRaining() || random.nextDouble() >= MeteorShowerEvent.CHANCE) {
			return;
		}
		List<ServerPlayer> players = new ArrayList<>();
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator()) {
				players.add(player);
			}
		}
		if (!players.isEmpty()) {
			start("meteorites", players.get(random.nextInt(players.size())), false);
		}
	}

	private static EventTier rollTier(RandomSource random, double threat, When when) {
		double roll = random.nextDouble();
		if (when == When.NOON) {
			return roll < ECLIPSE_CHANCE && threat >= 50 ? EventTier.TRES_RARE : null;
		}
		if (roll < VERY_RARE_CHANCE && threat >= 50) {
			return EventTier.TRES_RARE;
		}
		if (roll < VERY_RARE_CHANCE + RARE_CHANCE && threat >= 20) {
			return EventTier.RARE;
		}
		if (roll < VERY_RARE_CHANCE + RARE_CHANCE + COMMON_CHANCE) {
			return EventTier.COMMUN;
		}
		return null;
	}

	// ------------------------------------------------------------------
	// Morts
	// ------------------------------------------------------------------

	private static void afterDeath(LivingEntity entity, DamageSource source) {
		if (entity instanceof Mob mob && mob.getTags().contains(EventSpawns.TAG_EVENT_MOB)) {
			for (WorldEvent event : List.copyOf(ACTIVE)) {
				if (!event.isFinished() && event.owns(mob)) {
					event.onMobDeath(mob, source);
				}
			}
		}
		if (entity instanceof ServerPlayer player) {
			UUID id = player.getUUID();
			for (WorldEvent event : List.copyOf(ACTIVE)) {
				if (!event.isFinished() && event.playerId().equals(id)) {
					event.onPlayerDeath(player);
				}
			}
		}
	}
}
