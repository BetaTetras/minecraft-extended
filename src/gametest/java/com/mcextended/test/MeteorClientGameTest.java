package com.mcextended.test;

import com.mcextended.MinecraftExtended;
import com.mcextended.event.EventManager;
import com.mcextended.event.MeteorShowerEvent;
import com.mcextended.event.WorldEvent;
import com.mcextended.meteor.MeteorContent;
import com.mcextended.meteor.MeteorFall;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de la pluie de météorites, de la météorite et de l'équipement en astérite. */
public class MeteorClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set midnight");
			context.waitTicks(10);

			testContent(server);
			testBall(context, server);
			testShower(context, server);
			testFireImmunity(context, server);
			LOGGER.info("[mcextended-test] MÉTÉORITES : TOUT EST PASSÉ");
		}
	}

	/** Stats, recettes et modèle d'amélioration dans les cités de l'End. */
	private void testContent(TestServerContext server) {
		server.runOnServer(mc -> {
			check(MeteorContent.TOOL_MATERIAL.durability() == 2500, "durabilité des outils en astérite");
			double sword = attackDamage(new ItemStack(MeteorContent.ASTERITE_SWORD));
			double axe = attackDamage(new ItemStack(MeteorContent.ASTERITE_AXE));
			check(Math.abs(sword - 8.0) < 0.01, "épée en astérite : 9 dégâts attendus (8 + 1 de base), trouvé " + sword);
			check(Math.abs(axe - 9.0) < 0.01, "hache en astérite : 10 dégâts attendus (9 + 1 de base), trouvé " + axe);
			for (String recipe : new String[] {"asterite_ingot", "asterite_upgrade_smithing_template", "asterite_sword_smithing", "asterite_chestplate_smithing", "asterite_hoe_smithing"}) {
				check(mc.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MinecraftExtended.id(recipe))).isPresent(), "recette manquante : " + recipe);
			}
			ServerLevel level = level(mc);
			LootTable table = mc.reloadableRegistries().getLootTable(BuiltInLootTables.END_CITY_TREASURE);
			int templates = 0;
			for (int i = 0; i < 400; i++) {
				LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player(mc).position()).create(LootContextParamSets.CHEST);
				for (ItemStack stack : table.getRandomItems(params)) {
					if (stack.is(MeteorContent.ASTERITE_UPGRADE_SMITHING_TEMPLATE)) {
						templates++;
					}
				}
			}
			check(templates >= 20 && templates <= 90, "modèle d'amélioration : ~12 % des coffres de l'End attendus, trouvé " + templates + " / 400");
			LOGGER.info("[mcextended-test] Astérite : stats et recettes OK, {} modèles sur 400 coffres de l'End", templates);
		});
	}

	/** La boule : de la roche météorique, et 2 à 4 minerais d'astérite au cœur (0 si vide). */
	private void testBall(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			ServerPlayer player = player(mc);
			BlockPos full = ground(level, player.blockPosition().offset(30, 0, 0));
			int ores = MeteorFall.impact(level, full, false, level.getRandom());
			check(ores >= MeteorFall.MIN_ORES && ores <= MeteorFall.MAX_ORES, "météorite pleine : 2 à 4 minerais attendus, trouvé " + ores);
			int counted = count(level, full, MeteorContent.ASTERITE_ORE.defaultBlockState().getBlock());
			int rock = count(level, full, MeteorContent.METEOR_ROCK);
			check(counted == ores, "météorite pleine : " + ores + " minerais annoncés, " + counted + " posés");
			check(rock > 100, "météorite : la boule doit être surtout en roche météorique, trouvé " + rock + " blocs");
			BlockPos empty = ground(level, player.blockPosition().offset(-30, 0, 0));
			int none = MeteorFall.impact(level, empty, true, level.getRandom());
			check(none == 0 && count(level, empty, MeteorContent.ASTERITE_ORE) == 0, "météorite vide : aucun minerai attendu");
			LOGGER.info("[mcextended-test] Boule de météorite OK ({} minerais, {} blocs de roche météorique ; la vide n'a rien)", ores, rock);
		});
		context.waitTicks(10);
	}

	/** La pluie : démarre, ne bloque pas les autres événements, et (lancée par commande) fait tomber une météorite. */
	private void testShower(ClientGameTestContext context, TestServerContext server) {
		int before = server.computeOnServer(mc -> MeteorFall.impacts().size());
		MeteorShowerEvent shower = server.computeOnServer(mc -> {
			WorldEvent event = EventManager.start("meteorites", player(mc), true);
			check(event instanceof MeteorShowerEvent, "la pluie de météorites n'a pas pu démarrer");
			check(!EventManager.hasEvent(player(mc)), "la pluie ne doit pas compter comme un combat en cours");
			return (MeteorShowerEvent) event;
		});
		server.runOnServer(mc -> {
			WorldEvent horde = EventManager.start("horde", player(mc), true);
			check(horde != null, "une horde doit pouvoir démarrer pendant la pluie de météorites");
			EventManager.stop(player(mc));
			check(shower.isFinished(), "arrêter les événements arrête aussi la pluie");
		});
		server.runCommand("kill @e[type=zombie]");
		MeteorShowerEvent second = server.computeOnServer(mc -> (MeteorShowerEvent) EventManager.start("meteorites", player(mc), true));
		context.waitTicks(20 * 10 + 20);
		server.runOnServer(mc -> check(MeteorFall.isFalling(), "la météorite doit être en train de tomber 10 s après le début"));
		context.waitTicks(MeteorFall.FALL_TICKS + 20);
		server.runOnServer(mc -> {
			check(!MeteorFall.isFalling(), "la météorite doit avoir touché le sol");
			check(MeteorFall.impacts().size() == before + 1, "un impact attendu pendant la pluie");
			MeteorFall.Impact impact = MeteorFall.impacts().getLast();
			double dist = Math.sqrt(impact.center().distSqr(player(mc).blockPosition()));
			check(dist >= MeteorFall.MIN_DISTANCE - 8 && dist <= MeteorFall.MAX_DISTANCE + 8, "la météorite doit tomber entre 40 et 80 blocs, trouvé " + (int) dist);
			check(impact.ores() >= MeteorFall.MIN_ORES, "lancée par commande, la météorite n'est jamais vide");
			check(!second.isFinished(), "la pluie dure jusqu'à l'aube");
			EventManager.stop(player(mc));
			LOGGER.info("[mcextended-test] Pluie de météorites OK (impact à {} blocs, {} minerais)", (int) dist, impact.ores());
		});
	}

	/** Armure complète : insensible à la lave. Sans le casque : on brûle. */
	private void testFireImmunity(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("effect clear @a");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(MeteorContent.ASTERITE_HELMET));
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(MeteorContent.ASTERITE_CHESTPLATE));
			player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(MeteorContent.ASTERITE_LEGGINGS));
			player.setItemSlot(EquipmentSlot.FEET, new ItemStack(MeteorContent.ASTERITE_BOOTS));
			player.setHealth(player.getMaxHealth());
			BlockPos pos = player.blockPosition();
			level(mc).setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
		});
		context.waitTicks(60);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.getHealth() >= player.getMaxHealth() - 0.01F, "armure complète en astérite : aucun dégât de lave attendu, PV " + player.getHealth());
			check(!player.isOnFire(), "armure complète en astérite : le joueur ne doit pas brûler");
			player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		});
		context.waitTicks(30);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.getHealth() < player.getMaxHealth(), "sans le casque, la lave doit faire mal");
			level(mc).setBlockAndUpdate(player.blockPosition(), Blocks.AIR.defaultBlockState());
			player.clearFire();
			player.setHealth(player.getMaxHealth());
			LOGGER.info("[mcextended-test] Insensibilité à la lave OK");
		});
		server.runCommand("gamemode creative @a");
	}

	// ------------------------------------------------------------------

	private static double attackDamage(ItemStack stack) {
		double[] total = {0};
		stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			if (attribute.is(Attributes.ATTACK_DAMAGE)) {
				total[0] += modifier.amount();
			}
		});
		return total[0];
	}

	private static BlockPos ground(ServerLevel level, BlockPos pos) {
		return new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()), pos.getZ());
	}

	private static int count(ServerLevel level, BlockPos center, net.minecraft.world.level.block.Block block) {
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -6, -6), center.offset(6, 6, 6))) {
			if (level.getBlockState(pos).is(block)) {
				n++;
			}
		}
		return n;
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
