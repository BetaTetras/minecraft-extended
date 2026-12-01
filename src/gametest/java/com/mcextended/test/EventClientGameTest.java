package com.mcextended.test;

import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import com.mcextended.event.BreachEvent;
import com.mcextended.client.DevourerRenderer;
import com.mcextended.event.DevourerEntity;
import com.mcextended.event.DevourerEvent;
import com.mcextended.event.EventManager;
import com.mcextended.event.EventSpawns;
import com.mcextended.event.FeastEvent;
import com.mcextended.event.HordeEvent;
import com.mcextended.event.InfestationEvent;
import com.mcextended.event.RegimentEvent;
import com.mcextended.event.RevengeEvent;
import com.mcextended.event.SiegeEvent;
import com.mcextended.event.WorldEvent;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test automatique de chaque événement : il démarre, fait ce qu'il doit, et se gagne. */
public class EventClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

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

			testHorde(context, server);
			testRegiment(context, server);
			testInfestation(context, server);
			testSiege(context, server);
			testFeast(context, server);
			testBreach(context, server);
			testBloodMoon(context, server);
			testRevenge(context, server);
			testEclipse(context, server);
			testDevourer(context, server);
			LOGGER.info("[mcextended-test] TOUS LES ÉVÉNEMENTS SONT PASSÉS");
		}
	}

	// ------------------------------------------------------------------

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
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			BlockPos base = player.blockPosition().offset(8, -1, 0);
			for (BlockPos pos : BlockPos.betweenClosed(base.offset(0, -1, 0), base.offset(2, 0, 2))) {
				level(mc).setBlockAndUpdate(pos, Blocks.DIAMOND_ORE.defaultBlockState());
			}
		});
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

	private void testDevourer(ClientGameTestContext context, TestServerContext server) {
		// Comme un /summon : créé directement, il doit déjà être géant, avec 600 PV et la vie pleine.
		server.runOnServer(mc -> {
			DevourerEntity summoned = DevourerEntity.TYPE.create(level(mc), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			check(summoned != null && summoned.getScale() >= 4.9F, "dévoreur invoqué : taille ×5 attendue");
			check(summoned.getMaxHealth() == 600.0F && summoned.getHealth() == 600.0F, "dévoreur invoqué : 600 PV pleins attendus, trouvé " + summoned.getHealth());
			LOGGER.info("[mcextended-test] Dévoreur invoqué : taille {} et {} PV", summoned.getScale(), summoned.getHealth());
		});
		// Une arène de pierre (pour les filons) et un minerai de diamant que le prélude doit faire disparaître.
		server.runCommand("execute at @p run fill ~-14 ~-1 ~-14 ~14 ~-1 ~14 minecraft:stone");
		server.runCommand("execute at @p run setblock ~6 ~-1 ~ minecraft:diamond_ore");
		context.waitTicks(2);
		DevourerEvent devourer = (DevourerEvent) start(server, "devoreur");
		context.waitTicks(15);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(!level(mc).getBlockState(player.blockPosition().offset(6, -1, 0)).is(Blocks.DIAMOND_ORE), "dévoreur : le prélude doit dévorer les minerais proches");
			check(!devourer.isFighting(), "dévoreur : pas encore de combat pendant le prélude");
			devourer.skipPrelude();
		});
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(devourer.isFighting() && devourer.boss() != null && devourer.boss().isAlive(), "dévoreur : il doit avoir émergé");
			check(devourer.boss().getMaxHealth() == 600.0F, "dévoreur : 600 PV attendus");
			check(devourer.boss().getScale() >= 4.9F, "dévoreur : il doit être gigantesque");
			check(devourer.veins().size() >= 5, "dévoreur : des filons doivent remonter, trouvé " + devourer.veins().size());
			LOGGER.info("[mcextended-test] Dévoreur émergé : {} filons", devourer.veins().size());
		});
		server.runCommand("effect clear @a minecraft:darkness");
		server.runCommand("time set noon");
		face(server, devourer.boss());
		context.waitTicks(10);
		face(server, devourer.boss());
		context.waitTicks(3);
		context.takeScreenshot("event_6_devoreur");
		// Son propre modèle : nouveau type d'entité, dessiné par son propre renderer sans planter.
		server.runOnServer(mc -> check(devourer.boss().getType() == DevourerEntity.TYPE, "dévoreur : il doit être du type mcextended:devoreur"));
		context.waitTicks(40);
		check(context.computeOnClient(mc -> {
			for (var entity : mc.level.entitiesForRendering()) {
				if (entity.getType() == DevourerEntity.TYPE) {
					return (Object) mc.getEntityRenderDispatcher().getRenderer(entity) instanceof DevourerRenderer;
				}
			}
			return false;
		}), "dévoreur : le client doit le voir avec son propre modèle");
		LOGGER.info("[mcextended-test] Dévoreur : modèle mille-pattes affiché sans erreur");
		server.runOnServer(mc -> devourer.boss().setHealth(300.0F));
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(devourer.stage() == 2, "dévoreur : phase 2 attendue à 50 %");
			devourer.boss().setHealth(150.0F);
		});
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(devourer.stage() == 3, "dévoreur : phase 3 attendue à 25 %");
			check(devourer.boss().getAttribute(Attributes.MOVEMENT_SPEED).getModifiers().size() > 0, "dévoreur : la rage doit l'accélérer");
			devourer.boss().setInvulnerable(false);
			kill(mc, devourer.boss());
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			check(devourer.isFinished() && devourer.won(), "dévoreur : le tuer doit gagner l'événement");
			List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4));
			ItemStack jaw = drops.stream().map(ItemEntity::getItem).filter(s -> s.is(Items.NETHERITE_PICKAXE)).findFirst().orElse(ItemStack.EMPTY);
			var efficiency = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
			check(EnchantmentHelper.getItemEnchantmentLevel(efficiency, jaw) == 6, "dévoreur : la Mâchoire doit avoir Efficacité VI");
			check(drops.stream().anyMatch(e -> DevourerEvent.isHeart(e.getItem())), "dévoreur : le Cœur doit tomber");

			// Le Cœur donne 2 cœurs de vie pour toujours.
			float before = player.getMaxHealth();
			player.setItemInHand(InteractionHand.MAIN_HAND, DevourerEvent.createHeart());
			player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
			check(player.getMaxHealth() == before + 4.0F, "dévoreur : le Cœur doit donner +4 PV max (" + before + " -> " + player.getMaxHealth() + ")");
			check(player.getMainHandItem().isEmpty(), "dévoreur : le Cœur doit être consommé");
			LOGGER.info("[mcextended-test] Dévoreur OK : PV max {} -> {}", before, player.getMaxHealth());
		});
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
