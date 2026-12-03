package com.mcextended.test;

import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import com.mcextended.event.BreachEvent;
import com.mcextended.event.EventManager;
import com.mcextended.event.EventSpawns;
import com.mcextended.event.FeastEvent;
import com.mcextended.event.HordeEvent;
import com.mcextended.event.InfestationEvent;
import com.mcextended.event.RegimentEvent;
import com.mcextended.event.RevengeEvent;
import com.mcextended.event.SiegeEvent;
import com.mcextended.event.WorldEvent;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test automatique de chaque événement : il démarre, fait ce qu'il doit, et se gagne. */
public class EventClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");
	/** {@code -PonlyNew} : seulement les nouveautés (voir build.gradle). */
	private static final boolean ONLY_NEW = Boolean.getBoolean("mcextended.test.onlyNew");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set midnight");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
			context.waitTicks(10);

			testSilentChat(context, server);
			if (ONLY_NEW) {
				return;
			}
			testHorde(context, server);
			testRegiment(context, server);
			testInfestation(context, server);
			testSiege(context, server);
			testFeast(context, server);
			testBreach(context, server);
			testBloodMoon(context, server);
			testRevenge(context, server);
			testEclipse(context, server);
			LOGGER.info("[mcextended-test] TOUS LES ÉVÉNEMENTS SONT PASSÉS");
		}
	}

	// ------------------------------------------------------------------

	/** 0.23.0 : rien dans le chat, pour un événement gagné, un événement arrêté, la pluie d'étoiles filantes et le festin. */
	private void testSilentChat(ClientGameTestContext context, TestServerContext server) {
		// Témoin : un vrai message doit être vu, sinon le test ne prouverait rien.
		clearChat(context);
		server.runOnServer(mc -> player(mc).sendSystemMessage(Component.literal("témoin")));
		context.waitTicks(10);
		check(unexpectedChat(context).equals(List.of("témoin")), "chat : le message témoin doit être vu, trouvé " + unexpectedChat(context));

		clearChat(context);
		HordeEvent horde = (HordeEvent) start(server, "horde");
		context.waitTicks(20);
		server.runOnServer(mc -> kill(mc, horde.leader()));
		context.waitTicks(20);
		check(horde.isFinished() && horde.won(), "chat : la horde doit être gagnée");
		check(unexpectedChat(context).isEmpty(), "chat : la horde gagnée a écrit " + unexpectedChat(context));
		reset(context, server);

		clearChat(context);
		WorldEvent breach = start(server, "breche");
		context.waitTicks(20);
		server.runOnServer(mc -> EventManager.stop(player(mc)));
		context.waitTicks(20);
		check(breach.isFinished() && !breach.won(), "chat : la brèche doit être arrêtée sans victoire");
		check(unexpectedChat(context).isEmpty(), "chat : la brèche arrêtée a écrit " + unexpectedChat(context));
		reset(context, server);

		clearChat(context);
		start(server, "meteorites");
		context.waitTicks(20);
		check(unexpectedChat(context).isEmpty(), "chat : la pluie d'étoiles filantes a écrit " + unexpectedChat(context));
		reset(context, server);

		clearChat(context);
		fillVein(server, Blocks.DIAMOND_ORE);
		start(server, "festin");
		context.waitTicks(20);
		check(unexpectedChat(context).isEmpty(), "chat : le festin a écrit " + unexpectedChat(context));
		reset(context, server);
		fillVein(server, Blocks.DIRT);
		LOGGER.info("[mcextended-test] Chat silencieux OK (horde gagnée, brèche arrêtée, étoiles filantes, festin)");
	}

	/** Remplit l'emplacement du filon (18 blocs) à côté du joueur. */
	private void fillVein(TestServerContext server, Block block) {
		server.runOnServer(mc -> {
			BlockPos base = player(mc).blockPosition().offset(8, -1, 0);
			for (BlockPos pos : BlockPos.betweenClosed(base.offset(0, -1, 0), base.offset(2, 0, 2))) {
				level(mc).setBlockAndUpdate(pos, block.defaultBlockState());
			}
		});
	}

	private static void clearChat(ClientGameTestContext context) {
		context.waitTicks(10);
		context.runOnClient(client -> client.gui.getChat().clearMessages(false));
	}

	/** Les messages du chat, sans ceux du jeu de base (progrès obtenus, retours de commandes). */
	private static List<String> unexpectedChat(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			try {
				Field field = ChatComponent.class.getDeclaredField("allMessages");
				field.setAccessible(true);
				return ((List<?>) field.get(client.gui.getChat())).stream()
						.map(message -> ((GuiMessage) message).content())
						.filter(content -> !(content.getContents() instanceof TranslatableContents text
								&& (text.getKey().startsWith("chat.type.advancement.") || text.getKey().equals("chat.type.admin"))))
						.map(Component::getString)
						.toList();
			} catch (ReflectiveOperationException e) {
				throw new AssertionError("[mcextended-test] ÉCHEC : chat illisible", e);
			}
		});
	}

	private void testHorde(ClientGameTestContext context, TestServerContext server) {
		HordeEvent horde = (HordeEvent) start(server, "horde");
		server.runOnServer(mc -> {
			check(horde.eventMobs().size() >= 10, "horde : au moins 10 zombies attendus, trouvé " + horde.eventMobs().size());
			EliteRank leaderRank = EliteManager.getRank(horde.leader());
			check(leaderRank != null, "horde : le chef doit être élite");
			for (Mob mob : horde.eventMobs()) {
				EliteRank rank = EliteManager.getRank(mob);
				if (mob != horde.leader() && rank != null) {
					check(rank.ordinal() < leaderRank.ordinal(), "horde : un élite (" + rank + ") n'est pas sous le chef (" + leaderRank + ")");
				}
			}
			LOGGER.info("[mcextended-test] Horde : {} zombies, chef {}", horde.eventMobs().size(), horde.leader().getCustomName().getString());
		});
		context.waitTicks(30);
		face(server, horde.leader());
		context.waitTicks(5);
		context.takeScreenshot("event_1_horde");
		server.runOnServer(mc -> kill(mc, horde.leader()));
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(horde.isFinished() && horde.won(), "horde : tuer le chef doit gagner l'événement");
			for (Mob mob : horde.eventMobs()) {
				check(!mob.getTags().contains(EventSpawns.TAG_EVENT_MOB), "horde : les zombies restants doivent être libérés");
			}
			LOGGER.info("[mcextended-test] Horde OK");
		});
		reset(context, server);
	}

	private void testRegiment(ClientGameTestContext context, TestServerContext server) {
		RegimentEvent regiment = (RegimentEvent) start(server, "regiment");
		server.runOnServer(mc -> {
			check(regiment.bearer() != null && regiment.bearer().getItemBySlot(EquipmentSlot.HEAD).is(Items.BLACK_BANNER), "régiment : le porte-étendard doit porter la bannière");
			check(regiment.eventMobs().size() >= 7, "régiment : au moins 7 squelettes attendus");
		});
		context.waitTicks(25);
		server.runOnServer(mc -> {
			boolean buffed = regiment.eventMobs().stream().anyMatch(m -> m != regiment.bearer() && m.hasEffect(MobEffects.RESISTANCE));
			check(buffed, "régiment : l'étendard doit donner Résistance aux soldats");
		});
		face(server, regiment.eventMobs().getFirst());
		context.waitTicks(5);
		context.takeScreenshot("event_2_regiment");
		server.runOnServer(mc -> regiment.eventMobs().forEach(m -> kill(mc, m)));
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(regiment.isFinished() && regiment.won(), "régiment : tout tuer doit gagner l'événement");
			LOGGER.info("[mcextended-test] Régiment OK ({} squelettes)", regiment.eventMobs().size());
		});
		reset(context, server);
	}

	private void testInfestation(ClientGameTestContext context, TestServerContext server) {
		InfestationEvent infestation = (InfestationEvent) start(server, "infestation");
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			check(infestation.nests().size() >= 2, "infestation : au moins 2 nids attendus");
			for (BlockPos nest : infestation.nests()) {
				check(level.getBlockState(nest).getBlock() instanceof InfestedBlock, "infestation : un nid doit être de la pierre infestée");
			}
			check(infestation.eventMobs().size() >= 3, "infestation : des insectes doivent être apparus");
		});
		context.waitTicks(20);
		context.takeScreenshot("event_3_infestation");
		server.runOnServer(mc -> infestation.nests().forEach(nest -> level(mc).destroyBlock(nest, false)));
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(infestation.isFinished() && infestation.won(), "infestation : détruire les nids doit gagner l'événement");
			LOGGER.info("[mcextended-test] Infestation OK ({} nids, {} insectes)", infestation.nests().size(), infestation.eventMobs().size());
		});
		reset(context, server);
	}

	private void testSiege(ClientGameTestContext context, TestServerContext server) {
		SiegeEvent siege = (SiegeEvent) start(server, "siege");
		for (int wave = 1; wave <= 3; wave++) {
			int expected = wave;
			server.runOnServer(mc -> {
				check(siege.wave() == expected, "siège : vague " + expected + " attendue, trouvé " + siege.wave());
				siege.eventMobs().forEach(m -> kill(mc, m));
			});
			context.waitTicks(12);
		}
		server.runOnServer(mc -> {
			check(siege.isFinished() && siege.won(), "siège : tenir les 3 vagues doit gagner l'événement");
			LOGGER.info("[mcextended-test] Siège OK ({} assaillants)", siege.eventMobs().size());
		});
		reset(context, server);
	}

	private void testFeast(ClientGameTestContext context, TestServerContext server) {
		fillVein(server, Blocks.DIAMOND_ORE);
		FeastEvent feast = (FeastEvent) start(server, "festin");
		server.runOnServer(mc -> {
			check(feast.eventMobs().size() >= 3, "festin : au moins 3 mangeurs attendus");
			check(feast.initialOres() >= 10, "festin : le filon de 18 diamants doit être trouvé, trouvé " + feast.initialOres());
		});
		context.waitTicks(45);
		server.runOnServer(mc -> {
			check(feast.oresLeft() < feast.initialOres(), "festin : les monstres auraient dû commencer à manger");
			LOGGER.info("[mcextended-test] Festin : {} / {} minerais restants", feast.oresLeft(), feast.initialOres());
			feast.eventMobs().forEach(m -> kill(mc, m));
		});
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(feast.isFinished() && feast.won(), "festin : tuer les mangeurs doit gagner l'événement");
			LOGGER.info("[mcextended-test] Festin OK");
		});
		reset(context, server);
	}

	private void testBreach(ClientGameTestContext context, TestServerContext server) {
		BreachEvent breach = (BreachEvent) start(server, "breche");
		server.runOnServer(mc -> {
			long portals = breach.portalBlocks().stream().filter(p -> level(mc).getBlockState(p).is(Blocks.NETHER_PORTAL)).count();
			check(portals == 6, "brèche : 6 blocs de portail attendus, trouvé " + portals);
		});
		context.waitTicks(75);
		server.runOnServer(mc -> check(!breach.eventMobs().isEmpty(), "brèche : des mobs du Nether auraient dû sortir"));
		server.runCommand("execute as @p at @s facing " + coords(breach.base().above(2)) + " run tp @s ~ ~ ~ ~ ~");
		context.waitTicks(5);
		context.takeScreenshot("event_4_breche");
		// On casse l'obsidienne du bas, au milieu du cadre : le portail s'effondre.
		server.runOnServer(mc -> level(mc).destroyBlock(breach.frameBlocks().get(5), true));
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(breach.isFinished() && breach.won(), "brèche : casser le cadre doit gagner l'événement");
			LOGGER.info("[mcextended-test] Brèche OK ({} mobs du Nether)", breach.eventMobs().size());
		});
		reset(context, server);
	}

	private void testBloodMoon(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("time set noon");
		WorldEvent moon = start(server, "lune_de_sang");
		server.runOnServer(mc -> {
			long timeOfDay = level(mc).getDayTime() % 24000L;
			check(timeOfDay >= 12500 && timeOfDay < 23000, "lune de sang : il doit faire nuit, heure " + timeOfDay);
			check(EventManager.eliteChanceMultiplier(level(mc)) == 2.0, "lune de sang : chance d'élite ×2 attendue");
			check(EventManager.evolutionMultiplier(level(mc)) == 2, "lune de sang : évolution ×2 attendue");
		});
		context.waitTicks(30);
		context.takeScreenshot("event_5_lune_de_sang");
		server.runOnServer(mc -> {
			EventManager.stop(player(mc));
			check(moon.isFinished() && EventManager.eliteChanceMultiplier(level(mc)) == 1.0, "lune de sang : l'arrêt doit tout remettre à la normale");
			LOGGER.info("[mcextended-test] Lune de sang OK");
		});
		reset(context, server);
	}

	private void testRevenge(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute as @p at @s positioned ~50 ~ ~ run elite summon minecraft:zombie or");
		context.waitTicks(3);
		AtomicReference<Mob> nemesis = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Zombie zombie = level(mc).getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(60), z -> z.isAlive() && EliteManager.isElite(z)).getFirst();
			zombie.addTag("mcextended.nemesis");
			zombie.addTag("mcextended.nemesis.victim:" + player.getStringUUID());
			nemesis.set(zombie);
		});
		RevengeEvent revenge = (RevengeEvent) start(server, "revanche");
		server.runOnServer(mc -> {
			check(revenge.nemesis() == nemesis.get(), "revanche : l'ennemi juré doit être celui qui t'a tué");
			check(nemesis.get().distanceTo(player(mc)) < 40, "revanche : l'ennemi juré doit être venu jusqu'à toi");
			check(revenge.eventMobs().size() >= 3, "revanche : une escorte est attendue");
			kill(mc, nemesis.get());
		});
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(revenge.isFinished() && revenge.won(), "revanche : tuer l'ennemi juré doit gagner l'événement");
			LOGGER.info("[mcextended-test] Revanche OK ({} d'escorte)", revenge.eventMobs().size());
		});
		reset(context, server);
	}

	private void testEclipse(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("time set noon");
		WorldEvent eclipse = start(server, "eclipse");
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			long timeOfDay = level.getDayTime() % 24000L;
			check(timeOfDay >= 16000 && timeOfDay <= 18000, "éclipse : il doit faire nuit en plein jour, heure " + timeOfDay);
			Skeleton skeleton = EntityType.SKELETON.create(level, EntitySpawnReason.NATURAL);
			skeleton.snapTo(player(mc).getX() + 20, player(mc).getY(), player(mc).getZ(), 0, 0);
			skeleton.finalizeSpawn(level, level.getCurrentDifficultyAt(skeleton.blockPosition()), EntitySpawnReason.NATURAL, null);
			check(EliteManager.isElite(skeleton), "éclipse : tout monstre doit être élite");
			skeleton.discard();
		});
		context.waitTicks(20);
		server.runOnServer(mc -> {
			EventManager.stop(player(mc));
			long timeOfDay = level(mc).getDayTime() % 24000L;
			check(eclipse.isFinished() && timeOfDay >= 6000 && timeOfDay < 7000, "éclipse : l'heure doit revenir à midi, heure " + timeOfDay);
			LOGGER.info("[mcextended-test] Éclipse OK");
		});
		server.runCommand("time set midnight");
		reset(context, server);
	}

	// ------------------------------------------------------------------

	private WorldEvent start(TestServerContext server, String id) {
		return server.computeOnServer(mc -> {
			WorldEvent event = EventManager.start(id, player(mc), true);
			check(event != null, "l'événement « " + id + " » n'a pas pu démarrer");
			return event;
		});
	}

	private void reset(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> EventManager.stop(player(mc)));
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
	}

	private void face(TestServerContext server, Mob mob) {
		server.runCommand("execute as @p at @s facing " + mob.getX() + " " + (mob.getY() + 1) + " " + mob.getZ() + " run tp @s ~ ~ ~ ~ ~");
	}

	private static String coords(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	private static void kill(MinecraftServer mc, Mob mob) {
		if (mob.isAlive()) {
			mob.hurtServer(level(mc), level(mc).damageSources().playerAttack(player(mc)), 100000.0F);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static ServerLevel level(MinecraftServer server) {
		return (ServerLevel) player(server).level();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
