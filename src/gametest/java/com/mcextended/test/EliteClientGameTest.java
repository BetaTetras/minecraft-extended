package com.mcextended.test;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import com.mcextended.elite.EliteThreat;
import com.mcextended.elite.EliteTrait;
import com.mcextended.elite.EliteEvolution;
import com.mcextended.elite.NemesisManager;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Test automatique en jeu (lancé par {@code gradlew runClientGameTest}).
 * Crée un monde plat, fait apparaître des élites, vérifie leurs stats et leurs traits,
 * et prend des captures d'écran dans build/run/clientGameTest/screenshots.
 */
public class EliteClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set noon");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
			context.waitTicks(10);

			testRankLineup(context, server);
			testOnHitTrait(context, server);
			testExplosionBonus(context, server);
			testDeathAndRewards(context, server);
			testOreEvolution(context, server);
			testNemesis(context, server);
			testNaturalSpawnRolls(server);
			LOGGER.info("[mcextended-test] TOUS LES TESTS SONT PASSÉS");
		}
	}

	/** Les 6 rangs alignés devant le joueur : stats, casque, nom, boss bar Netherite. */
	private void testRankLineup(ClientGameTestContext context, TestServerContext server) {
		EliteRank[] ranks = EliteRank.values();
		for (int i = 0; i < ranks.length; i++) {
			int left = 5 - i * 2;
			server.runCommand("execute as @p at @s positioned ^" + left + " ^ ^7 rotated ~180 0 run elite summon minecraft:zombie " + ranks[i].id());
		}
		server.runCommand("execute as @p at @s positioned ^7 ^ ^9 rotated ~180 0 run elite summon minecraft:skeleton diamant");
		server.runCommand("execute as @p at @s positioned ^-7 ^ ^9 rotated ~180 0 run elite summon minecraft:creeper or");
		context.waitTicks(30);
		server.runCommand("execute as @p run elite menace");
		context.waitTicks(5);
		server.runCommand("tick freeze");
		context.waitTicks(3);
		context.takeScreenshot("mcextended_1_rangs");
		server.runCommand("tick unfreeze");

		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			List<Zombie> elites = player.level().getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(20), EliteClientGameTest::isLivingElite);
			check(elites.size() == 6, "6 zombies élites attendus, trouvé " + elites.size());
			elites.sort(Comparator.comparingInt(z -> EliteManager.getRank(z).ordinal()));
			for (Zombie zombie : elites) {
				EliteRank rank = EliteManager.getRank(zombie);
				double base = zombie.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
				check(zombie.getAttribute(Attributes.MAX_HEALTH).getModifier(MinecraftExtended.id("elite_health")) != null,
						rank + " : modificateur de PV manquant");
				check(zombie.getMaxHealth() >= base * (1 + rank.healthBonus()) - 0.01, rank + " : PV max trop bas (" + zombie.getMaxHealth() + ")");
				check(zombie.getItemBySlot(EquipmentSlot.HEAD).is(rank.createHelmet().getItem()), rank + " : mauvais casque");
				check(zombie.getCustomName() != null && zombie.isCustomNameVisible(), rank + " : nom non affiché");
				check(EliteManager.getTraits(zombie).size() == rank.traitCount(), rank + " : mauvais nombre de traits");
				Component icon = EliteManager.nameIcon(zombie.getCustomName());
				check(icon != null && icon.getString().equals("◆"), rank + " : icône attendue au-dessus de la tête");
				check(zombie.getCustomName().getString().equals("◆ " + zombie.getType().getDescription().getString()),
						rank + " : nom court attendu, trouvé " + zombie.getCustomName().getString());
				LOGGER.info("[mcextended-test] {} | PV {} | armure {} | taille {} | traits {}",
						zombie.getCustomName().getString(), zombie.getMaxHealth(), zombie.getArmorValue(), zombie.getScale(), EliteManager.getTraits(zombie));
			}
		});
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
	}

	/** Un élite Enflammé qui frappe le joueur doit le mettre en feu. */
	private void testOnHitTrait(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("execute as @p at @s positioned ^ ^ ^2 run elite summon minecraft:zombie diamant enflamme");
		context.waitTicks(2);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			Zombie zombie = level.getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(6), EliteClientGameTest::isLivingElite).getFirst();
			check(EliteManager.hasTrait(zombie, EliteTrait.ENFLAMME), "le trait forcé Enflammé est absent");
			float before = player.getHealth();
			check(zombie.doHurtTarget(level, player), "le zombie n'a pas réussi à frapper");
			check(player.getHealth() < before, "le joueur n'a pas perdu de PV");
			check(player.getRemainingFireTicks() > 0, "le joueur devrait brûler (trait Enflammé)");
			LOGGER.info("[mcextended-test] Enflammé OK : PV {} -> {}, feu {} ticks", before, player.getHealth(), player.getRemainingFireTicks());
			player.clearFire();
			player.setHealth(player.getMaxHealth());
		});
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode creative @a");
		context.waitTicks(25);
	}

	/** Les explosions et projectiles d'un élite font plus mal (mixin sur hurtServer). */
	private void testExplosionBonus(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute as @p at @s positioned ^ ^ ^4 run elite summon minecraft:zombie diamant");
		server.runCommand("execute as @p at @s positioned ^2 ^ ^4 run summon minecraft:pig");
		context.waitTicks(2);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			Zombie zombie = level.getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(8), EliteClientGameTest::isLivingElite).getFirst();
			Pig pig = level.getEntitiesOfClass(Pig.class, player.getBoundingBox().inflate(8)).getFirst();
			float before = pig.getHealth();
			pig.hurtServer(level, level.damageSources().explosion(zombie, zombie), 2.0F);
			float taken = before - pig.getHealth();
			float expected = 2.0F * (float) (1 + EliteRank.DIAMANT.damageBonus());
			check(Math.abs(taken - expected) < 0.01F, "bonus d'explosion : attendu " + expected + ", reçu " + taken);
			LOGGER.info("[mcextended-test] Bonus explosion OK : 2.0 -> {}", taken);
		});
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
	}

	/** Tuer un élite Netherite Explosif : butin, message, explosion retardée. */
	private void testDeathAndRewards(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute as @p at @s positioned ^ ^ ^12 rotated ~180 0 run elite summon minecraft:zombie netherite explosif");
		context.waitTicks(30);
		context.takeScreenshot("mcextended_2_netherite");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			Zombie zombie = level.getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(16), EliteClientGameTest::isLivingElite).getFirst();
			check(zombie.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE), "Netherite : résistance au feu manquante");
			zombie.hurtServer(level, level.damageSources().playerAttack(player), 10000.0F);
			check(!zombie.isAlive(), "le zombie Netherite devrait être mort");
		});
		context.waitTicks(2);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			int orbs = player.level().getEntitiesOfClass(ExperienceOrb.class, player.getBoundingBox().inflate(20)).size();
			int items = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(20)).size();
			check(orbs > 0, "aucun orbe d'XP bonus");
			LOGGER.info("[mcextended-test] Mort Netherite OK : {} orbes d'XP, {} objets au sol", orbs, items);
		});
		context.waitTicks(20);
		context.takeScreenshot("mcextended_3_explosion");
		context.waitTicks(20);
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
	}

	/** Un élite Charbon posé sur deux minerais de diamant les dévore et évolue en Cuivre. */
	private void testOreEvolution(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute as @p at @s positioned ^ ^ ^5 run elite summon minecraft:husk charbon");
		context.waitTicks(2);
		AtomicReference<BlockPos> orePos = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			level.getGameRules().set(GameRules.MOB_GRIEFING, true, mc);
			Husk husk = level.getEntitiesOfClass(Husk.class, player.getBoundingBox().inflate(10), EliteClientGameTest::isLivingElite).getFirst();
			husk.setNoAi(true);
			BlockPos below = husk.blockPosition().below();
			level.setBlockAndUpdate(below, Blocks.DIAMOND_ORE.defaultBlockState());
			level.setBlockAndUpdate(below.east(), Blocks.DIAMOND_ORE.defaultBlockState());
			orePos.set(below);
		});
		context.waitTicks(100);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			Husk husk = level.getEntitiesOfClass(Husk.class, player.getBoundingBox().inflate(10), EliteClientGameTest::isLivingElite).getFirst();
			BlockPos below = orePos.get();
			check(!level.getBlockState(below).is(Blocks.DIAMOND_ORE) && !level.getBlockState(below.east()).is(Blocks.DIAMOND_ORE),
					"les minerais de diamant auraient dû être dévorés");
			check(EliteManager.getRank(husk) == EliteRank.CUIVRE, "évolution : rang Cuivre attendu, trouvé " + EliteManager.getRank(husk));
			check(EliteEvolution.getPoints(husk) == 6, "évolution : 6 PE restants attendus, trouvé " + EliteEvolution.getPoints(husk));
			check(husk.getItemBySlot(EquipmentSlot.HEAD).is(Items.COPPER_HELMET), "évolution : le casque devrait être en cuivre");
			LOGGER.info("[mcextended-test] Évolution OK : {} ({} PE)", husk.getCustomName().getString(), EliteEvolution.getPoints(husk));
		});
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
	}

	/** Un zombie tue le joueur : il devient son ennemi juré, vole son stuff, et le rend quand on le tue. */
	private void testNemesis(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @p armor.chest with minecraft:iron_chestplate");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
		server.runCommand("give @p minecraft:bread 16");
		server.runCommand("execute as @p at @s positioned ^ ^ ^3 rotated ~180 0 run elite summon minecraft:zombie fer");
		context.waitTicks(2);

		AtomicReference<UUID> nemesisId = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			Zombie zombie = level.getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(8), EliteClientGameTest::isLivingElite).getFirst();
			nemesisId.set(zombie.getUUID());
			// 40 dégâts : assez pour tuer, sans casser le plastron (1000 l'useraient complètement).
			player.hurtServer(level, level.damageSources().mobAttack(zombie), 40.0F);
			check(player.isDeadOrDying(), "le joueur aurait dû mourir");
			check(NemesisManager.isNemesis(zombie), "le zombie aurait dû devenir un ennemi juré");
			check(EliteManager.getRank(zombie) == EliteRank.OR, "Fer + un meurtre = Or attendu, trouvé " + EliteManager.getRank(zombie));
			check(zombie.isPersistenceRequired(), "un ennemi juré ne doit plus disparaître");
			String state = "plastron=" + zombie.getItemBySlot(EquipmentSlot.CHEST) + " main=" + zombie.getItemBySlot(EquipmentSlot.MAINHAND)
					+ " butin=" + NemesisManager.getHoard(zombie) + " sol=" + level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).stream().map(e -> e.getItem() + "@age" + e.getAge()).toList();
			check(zombie.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE), "il devrait porter le plastron volé (" + state + ")");
			check(zombie.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_SWORD), "il devrait tenir l'épée volée");
			check(NemesisManager.getHoard(zombie).stream().anyMatch(s -> s.is(Items.BREAD) && s.getCount() == 16), "le pain devrait être dans son butin");
			check(level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(5)).isEmpty(), "rien ne devrait rester au sol");
			String name = zombie.getCustomName().getString();
			check(name.equals("☠ " + zombie.getType().getDescription().getString()),
					"l'ennemi juré doit s'appeler « ☠ Zombie », trouvé : " + name);
			LOGGER.info("[mcextended-test] Ennemi juré OK : {}", name);
		});

		// Réapparition.
		context.waitForScreen(DeathScreen.class);
		context.waitTicks(30);
		context.clickScreenButton("deathScreen.respawn");
		context.waitTicks(20);
		server.runCommand("gamemode creative @a");

		// Il reconnaît sa victime et la nargue (le joueur est invulnérable pendant ce temps).
		server.runCommand("effect give @a minecraft:resistance 30 4 true");
		server.runCommand("gamemode survival @a");
		server.runCommand("execute as @p at @s facing entity @e[tag=mcextended.nemesis,limit=1] eyes run tp @s ~ ~ ~ ~ ~");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Zombie zombie = (Zombie) ((ServerLevel) player.level()).getEntity(nemesisId.get());
			zombie.setTarget(player);
		});
		context.waitTicks(25);
		context.takeScreenshot("mcextended_4_ennemi_jure");
		server.runCommand("gamemode creative @a");

		// On le tue : tout le butin revient, plus un trophée.
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			Zombie zombie = (Zombie) level.getEntity(nemesisId.get());
			zombie.hurtServer(level, level.damageSources().playerAttack(player), 10000.0F);
			check(!zombie.isAlive(), "l'ennemi juré aurait dû mourir");
		});
		context.waitTicks(2);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			List<ItemEntity> drops = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(30));
			check(drops.stream().anyMatch(e -> e.getItem().is(Items.BREAD)), "le pain aurait dû être rendu");
			check(drops.stream().anyMatch(e -> e.getItem().is(Items.DIAMOND_SWORD)), "l'épée aurait dû être rendue");
			check(drops.stream().anyMatch(e -> e.getItem().is(Items.IRON_CHESTPLATE)), "le plastron aurait dû être rendu");
			check(drops.stream().anyMatch(e -> e.getItem().is(Items.ZOMBIE_HEAD)), "le trophée (tête de zombie) aurait dû tomber");
			LOGGER.info("[mcextended-test] Vengeance OK : {} objets rendus", drops.size());
		});
		context.waitTicks(40);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		context.waitTicks(25);
	}

	/** Simule des milliers d'apparitions naturelles pour voir la répartition des rangs selon le jour. */
	private void testNaturalSpawnRolls(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			for (long day : new long[] {0, 10, 25, 60}) {
				level.setDayTime(day * 24000L + 6000L);
				DifficultyInstance difficulty = level.getCurrentDifficultyAt(player.blockPosition());
				EliteThreat.Result threat = EliteThreat.compute(level, player.blockPosition(), difficulty);
				int[] counts = new int[EliteRank.values().length];
				int elites = 0;
				int total = 4000;
				for (int i = 0; i < total; i++) {
					Skeleton skeleton = EntityType.SKELETON.create(level, EntitySpawnReason.NATURAL);
					skeleton.snapTo(player.getX() + 30, player.getY(), player.getZ(), 0.0F, 0.0F);
					skeleton.finalizeSpawn(level, difficulty, EntitySpawnReason.NATURAL, null);
					if (EliteManager.isElite(skeleton)) {
						elites++;
						counts[EliteManager.getRank(skeleton).ordinal()]++;
					}
					skeleton.discard();
				}
				StringBuilder line = new StringBuilder();
				for (EliteRank rank : EliteRank.values()) {
					line.append(rank.id()).append('=').append(counts[rank.ordinal()]).append(' ');
				}
				LOGGER.info("[mcextended-test] Jour {} : menace {} -> {}/{} élites ({}%) | {}", day,
						String.format("%.1f", threat.total()), elites, total, String.format("%.1f", 100.0 * elites / total), line);
				check(Math.abs((double) elites / total - threat.eliteChance()) < 0.03, "taux d'élites inattendu au jour " + day);
			}
			level.setDayTime(6000L);
		});
	}

	private static boolean isLivingElite(net.minecraft.world.entity.Entity entity) {
		return entity.isAlive() && EliteManager.isElite(entity);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
