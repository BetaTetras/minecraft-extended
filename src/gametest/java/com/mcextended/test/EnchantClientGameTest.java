package com.mcextended.test;

import com.mcextended.MinecraftExtended;
import com.mcextended.client.ChargedStrikeClient;
import com.mcextended.enchant.Liftoff;
import com.mcextended.enchant.Parry;
import com.mcextended.enchant.Throwing;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.lwjgl.glfw.GLFW;
import com.mcextended.enchant.DoubleJump;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.enchant.RubyEnchanting;
import com.mcextended.enchant.RubyEnchantmentMenu;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import com.mcextended.enchant.Cooldowns;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de la table en rubis (fenêtre, tirage, paiement) et des enchantements du mod. */
public class EnchantClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");
	/** {@code -PonlyNew} : seulement les nouveautés (voir build.gradle). */
	private static final boolean ONLY_NEW = Boolean.getBoolean("mcextended.test.onlyNew");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode survival @a");
			context.waitTicks(5);
			if (ONLY_NEW) {
				LOGGER.info("[mcextended-test] Seulement les tests du lot 6 (-PonlyNew)");
				testLot6(context, server);
				return;
			}
			testTable(context, server);
			testSmelting(server);
			testCombat(context, server);
			testMining(context, server);
			testFarming(server);
			testRicochet(context, server);
			testDoubleJump(context, server);
			testSecondWind(server);
			server.runCommand("gamemode survival @a");
			context.waitTicks(40);
			testNightOwlAndSwiftness(context, server);
			testResonance(context, server);
			testHuntersMark(context, server);
			testChargedStrike(context, server);
			testParry(context, server);
			testLiftoff(context, server);
			testVeinMiner(server);
			testDiscretion(context, server);
			testSoulBond(context, server);
			testLightness(context, server);
			testLongReach(context, server);
			testMegaJump(context, server);
			testHotAir(context, server);
			testLot5(context, server);
			testLot6(context, server);
		}
		LOGGER.info("[mcextended-test] ENCHANTEMENTS : TOUS LES TESTS SONT PASSÉS");
	}

	/** Les tests du lot 5 (0.17.0). */
	private void testLot5(ClientGameTestContext context, TestServerContext server) {
		testLot5Rules(server);
		testThrowingCharge(context, server);
		testThrowing(context, server);
		testFrostbite(context, server);
		testGourmet(server);
		testPhotosynthesis(context, server);
		testMonolith(server);
		testCurses(server);
		testPremonition(context, server);
		testAirAffinityAndHotAirFlames(context, server);
	}

	private void testTable(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			BlockPos pos = player.blockPosition().relative(Direction.NORTH, 2);
			level.setBlockAndUpdate(pos, RubyEnchanting.TABLE.defaultBlockState());
			for (BlockPos shelf : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
				level.setBlockAndUpdate(pos.offset(shelf.getX() / 2, shelf.getY(), shelf.getZ() / 2), Blocks.AIR.defaultBlockState());
				level.setBlockAndUpdate(pos.offset(shelf), Blocks.BOOKSHELF.defaultBlockState());
			}
			check(level.getBlockEntity(pos) != null, "la table doit avoir son livre (entité de bloc)");
			check(mc.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MinecraftExtended.id("ruby_enchanting_table"))).isPresent(), "recette de la table manquante");
			List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos), player, new ItemStack(Items.DIAMOND_PICKAXE));
			check(drops.size() == 1 && drops.getFirst().is(RubyEnchanting.TABLE_ITEM), "la table doit se récupérer, trouvé " + drops);
			player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
		});
		context.waitTicks(10);
		check(context.computeOnClient(mc -> mc.screen instanceof EnchantmentScreen screen && screen.getMenu() instanceof RubyEnchantmentMenu),
				"la fenêtre de la table en rubis doit s'ouvrir côté joueur");
		check(context.computeOnClient(mc -> mc.screen.getTitle().equals(Component.translatable("container.enchant"))),
				"le titre doit être celui de la table du jeu");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.containerMenu instanceof RubyEnchantmentMenu, "menu serveur attendu");
			RubyEnchantmentMenu menu = (RubyEnchantmentMenu) player.containerMenu;
			check(menu.stillValid(player), "la fenêtre doit rester valide près de la table");
			check(MinecraftExtended.id("container/slot/echo_shard").equals(menu.getSlot(1).getNoItemIcon()), "silhouette d'éclat d'écho attendue");
			check(!menu.getSlot(1).mayPlace(new ItemStack(Items.LAPIS_LAZULI)), "le lapis doit être refusé");
			check(menu.getSlot(1).mayPlace(new ItemStack(Items.ECHO_SHARD)), "les éclats d'écho doivent être acceptés");

			Set<String> seen = new HashSet<>();
			for (ItemStack tried : List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_AXE),
					new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.DIAMOND_HOE), new ItemStack(Items.BOW),
					new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_BOOTS),
					new ItemStack(Items.CROSSBOW), new ItemStack(Items.TRIDENT),
					new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_LEGGINGS),
					new ItemStack(Items.ELYTRA), new ItemStack(Items.SHIELD), new ItemStack(Items.FISHING_ROD))) {
				for (int attempt = 0; attempt < 30; attempt++) {
					player.setExperienceLevels(60);
					menu.getSlot(1).set(new ItemStack(Items.ECHO_SHARD, 8));
					menu.getSlot(0).set(tried.copy());
					check(menu.costs[2] > 0, "aucune proposition pour " + tried);
					check(menu.clickMenuButton(player, 2), "enchantement refusé pour " + tried);
					ItemStack result = menu.getSlot(0).getItem();
					check(!result.getEnchantments().isEmpty(), "objet non enchanté : " + result);
					for (var holder : result.getEnchantments().keySet()) {
						String id = holder.getRegisteredName();
						check(id.startsWith("mcextended:"), "enchantement vanilla sorti de la table en rubis : " + id);
						seen.add(id);
					}
					check(menu.getSlot(1).getItem().getCount() == 5, "la 3e proposition doit coûter 3 éclats");
				}
			}
			check(seen.size() == 39, "les 39 enchantements doivent pouvoir sortir, trouvé " + seen);

			// La table normale ne doit jamais proposer les nouveaux.
			EnchantmentMenu vanilla = new EnchantmentMenu(99, player.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(level(mc), player.blockPosition()));
			for (int attempt = 0; attempt < 20; attempt++) {
				player.setExperienceLevels(60);
				vanilla.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 8));
				vanilla.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
				vanilla.clickMenuButton(player, 2);
				for (var holder : vanilla.getSlot(0).getItem().getEnchantments().keySet()) {
					check(holder.getRegisteredName().startsWith("minecraft:"), "la table normale propose " + holder.getRegisteredName());
				}
			}
			for (net.minecraft.world.item.Item rubyOnly : List.of(Items.ELYTRA, Items.SHIELD)) {
				vanilla.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 8));
				vanilla.getSlot(0).set(new ItemStack(rubyOnly));
				check(vanilla.costs[0] == 0 && vanilla.costs[2] == 0, "la table normale ne doit rien proposer pour " + rubyOnly);
			}
			vanilla.getSlot(0).set(ItemStack.EMPTY);
			vanilla.getSlot(1).set(ItemStack.EMPTY);
			menu.getSlot(0).set(ItemStack.EMPTY);
			menu.getSlot(1).set(ItemStack.EMPTY);
			player.closeContainer();
			player.getInventory().clearContent();

			forbid(mc, ModEnchantments.SMELTING, Enchantments.SILK_TOUCH, Enchantments.FORTUNE);
			forbid(mc, ModEnchantments.FROST_ASPECT, Enchantments.FIRE_ASPECT, ModEnchantments.VENOM);
			forbid(mc, ModEnchantments.VENOM, Enchantments.FIRE_ASPECT);
			forbid(mc, ModEnchantments.VAMPIRISM, Enchantments.SWEEPING_EDGE);
			forbid(mc, ModEnchantments.EXECUTION, Enchantments.SHARPNESS, Enchantments.SMITE, Enchantments.BANE_OF_ARTHROPODS);
			forbid(mc, ModEnchantments.RICOCHET, Enchantments.INFINITY, Enchantments.MULTISHOT);
			forbid(mc, ModEnchantments.SECOND_WIND, Enchantments.PROTECTION, Enchantments.FIRE_PROTECTION,
					Enchantments.BLAST_PROTECTION, Enchantments.PROJECTILE_PROTECTION);
			forbid(mc, ModEnchantments.GUST, Enchantments.FEATHER_FALLING);
			forbid(mc, ModEnchantments.NIGHT_OWL, Enchantments.RESPIRATION, ModEnchantments.RESONANCE);
			forbid(mc, ModEnchantments.SWIFTNESS, Enchantments.SWIFT_SNEAK);
			forbid(mc, ModEnchantments.HUNTERS_MARK, ModEnchantments.RICOCHET);
			forbid(mc, ModEnchantments.CHARGED_STRIKE, Enchantments.SWEEPING_EDGE);
			forbid(mc, ModEnchantments.VEIN_MINER, ModEnchantments.SMELTING);
			forbid(mc, ModEnchantments.DISCRETION, ModEnchantments.SWIFTNESS);
			forbid(mc, ModEnchantments.SOUL_BOND, Enchantments.MENDING);
			forbid(mc, ModEnchantments.LONG_REACH, ModEnchantments.VEIN_MINER, ModEnchantments.EXCAVATION, ModEnchantments.TIMBER);
			forbid(mc, ModEnchantments.MEGA_JUMP, ModEnchantments.GUST, Enchantments.FEATHER_FALLING);
			forbid(mc, ModEnchantments.LIGHTNESS, ModEnchantments.CHARGED_STRIKE, ModEnchantments.EXECUTION, Enchantments.SWEEPING_EDGE);
			forbid(mc, ModEnchantments.HOT_AIR, ModEnchantments.LIFTOFF);
			check(Enchantment.areCompatible(holder(mc, ModEnchantments.HOT_AIR), holder(mc, Enchantments.MENDING)),
					"Air chaud reste compatible avec Raccommodage");
			for (var pair : List.of(List.of(Items.DIAMOND_PICKAXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_AXE), List.of(Items.DIAMOND_HOE, Items.DIAMOND_SWORD))) {
				for (net.minecraft.world.item.Item tool : pair) {
					boolean supported = holder(mc, ModEnchantments.LONG_REACH).value().isSupportedItem(new ItemStack(tool));
					check(supported == (pair.size() == 3), "Long bras sur " + tool + " : " + supported);
				}
			}
			check(holder(mc, ModEnchantments.LIGHTNESS).value().isSupportedItem(new ItemStack(Items.DIAMOND_AXE))
					&& !holder(mc, ModEnchantments.LIGHTNESS).value().isSupportedItem(new ItemStack(Items.DIAMOND_PICKAXE)),
					"Légèreté : épée et hache seulement");
			for (ResourceKey<Enchantment> key : List.of(ModEnchantments.LONG_REACH, ModEnchantments.MEGA_JUMP,
					ModEnchantments.LIGHTNESS, ModEnchantments.HOT_AIR, ModEnchantments.VEIN_MINER, ModEnchantments.DISCRETION,
					ModEnchantments.SOUL_BOND, ModEnchantments.LIFTOFF, ModEnchantments.CHARGED_STRIKE,
					ModEnchantments.PARRY, ModEnchantments.NIGHT_OWL, ModEnchantments.SWIFTNESS,
					ModEnchantments.RESONANCE, ModEnchantments.HUNTERS_MARK)) {
				Holder<Enchantment> added = holder(mc, key);
				check(added.is(EnchantmentTags.ON_RANDOM_LOOT) && added.is(EnchantmentTags.TRADEABLE)
						&& added.is(EnchantmentTags.ON_TRADED_EQUIPMENT) && !added.is(EnchantmentTags.IN_ENCHANTING_TABLE),
						key.identifier() + " : butin et commerce, mais pas la table normale");
			}
			check(Enchantment.areCompatible(holder(mc, ModEnchantments.SECOND_WIND), holder(mc, Enchantments.MENDING)),
					"Second souffle reste compatible avec Raccommodage");
			LOGGER.info("[mcextended-test] Table en rubis OK : {}", seen);
		});
		context.waitTicks(5);
	}

	private void testSmelting(TestServerContext server) {
		server.runOnServer(mc -> {
			check(drop(mc, Blocks.IRON_ORE, 0).is(Items.RAW_IRON), "sans enchantement : fer brut");
			check(drop(mc, Blocks.DEEPSLATE_IRON_ORE, 1).is(Items.IRON_INGOT), "Fonderie I : lingot de fer");
			check(drop(mc, Blocks.COPPER_ORE, 1).is(Items.COPPER_INGOT), "Fonderie I : lingot de cuivre");
			check(drop(mc, Blocks.GOLD_ORE, 1).is(Items.RAW_GOLD), "Fonderie I ne cuit pas l'or");
			check(drop(mc, Blocks.GOLD_ORE, 2).is(Items.GOLD_INGOT), "Fonderie II : lingot d'or");
			check(drop(mc, Blocks.ANCIENT_DEBRIS, 2).is(Items.ANCIENT_DEBRIS), "Fonderie II ne cuit pas les débris");
			check(drop(mc, Blocks.ANCIENT_DEBRIS, 3).is(Items.NETHERITE_SCRAP), "Fonderie III : fragment de netherite");
			LOGGER.info("[mcextended-test] Fonderie OK");
		});
	}

	private void testCombat(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			hold(mc, Items.DIAMOND_SWORD, ModEnchantments.VAMPIRISM, 3);
			player.setHealth(10.0F);
			LivingEntity victim = spawn(mc, EntityType.PIG);
			victim.setHealth(1.0F);
			victim.hurtServer(level(mc), level(mc).damageSources().playerAttack(player), 20.0F);
			check(!victim.isAlive() && player.getHealth() == 13.0F, "Vampirisme III : 10 -> 13 PV attendu, trouvé " + player.getHealth());

			hold(mc, Items.DIAMOND_SWORD, ModEnchantments.FROST_ASPECT, 2);
			LivingEntity frozen = spawn(mc, EntityType.IRON_GOLEM);
			player.attack(frozen);
			check(frozen.hasEffect(MobEffects.SLOWNESS), "Aura de glace : ralentissement attendu");
			check(frozen.isFullyFrozen(), "Aura de glace : la cible doit geler (" + frozen.getTicksFrozen() + ")");
			frozen.discard();

			hold(mc, Items.DIAMOND_SWORD, ModEnchantments.VENOM, 1);
			LivingEntity poisoned = spawn(mc, EntityType.IRON_GOLEM);
			player.attack(poisoned);
			check(poisoned.hasEffect(MobEffects.POISON), "Venin : poison attendu");
			poisoned.discard();

			hold(mc, Items.DIAMOND_AXE, ModEnchantments.EXECUTION, 3);
			LivingEntity target = spawn(mc, EntityType.IRON_GOLEM);
			float healthy = hit(mc, target, 100.0F);
			float dying = hit(mc, target, 25.0F);
			check(Math.abs(healthy - 8.0F) < 0.01F && Math.abs(dying - 14.0F) < 0.01F,
					"Exécution III : 8 dégâts puis 14 attendus, trouvé " + healthy + " puis " + dying);
			target.discard();
			LOGGER.info("[mcextended-test] Vampirisme, Aura de glace, Venin et Exécution OK");
		});
		context.waitTicks(2);
	}

	private void testMining(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute at @a run fill ~-8 ~ ~-14 ~8 ~30 ~4 air");
		server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 180 0");
		context.waitTicks(10);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			BlockPos feet = player.blockPosition();

			// Magnétisme : l'objet va dans l'inventaire.
			player.getInventory().clearContent();
			hold(mc, Items.DIAMOND_PICKAXE, ModEnchantments.MAGNETISM, 1);
			BlockPos ore = feet.offset(0, 1, -2);
			level.setBlockAndUpdate(ore, Blocks.COAL_ORE.defaultBlockState());
			// La viande du test de combat traîne encore là.
			level.getEntitiesOfClass(ItemEntity.class, new AABB(ore).inflate(8)).forEach(Entity::discard);
			check(player.gameMode.destroyBlock(ore), "le minerai doit se casser");
			check(player.getInventory().countItem(Items.COAL) > 0, "Magnétisme : charbon attendu dans l'inventaire");
			check(level.getEntitiesOfClass(ItemEntity.class, new AABB(ore).inflate(3)).isEmpty(), "Magnétisme : rien au sol");

			// Excavation : 3×3, un seul bloc accroupi, 1 durabilité par bloc.
			hold(mc, Items.DIAMOND_SHOVEL, ModEnchantments.EXCAVATION, 1);
			for (boolean sneaking : new boolean[] {false, true}) {
				for (BlockPos pos : BlockPos.betweenClosed(ore.offset(-1, -1, 0), ore.offset(1, 1, 0))) {
					level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
				}
				player.setShiftKeyDown(sneaking);
				player.getMainHandItem().setDamageValue(0);
				player.gameMode.destroyBlock(ore);
				int broken = 0;
				for (BlockPos pos : BlockPos.betweenClosed(ore.offset(-1, -1, 0), ore.offset(1, 1, 0))) {
					broken += level.getBlockState(pos).isAir() ? 1 : 0;
					level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
				}
				int expected = sneaking ? 1 : 9;
				check(broken == expected && player.getMainHandItem().getDamageValue() == expected,
						"Excavation : " + expected + " attendu, cassés " + broken + ", usure " + player.getMainHandItem().getDamageValue());
			}
			player.setShiftKeyDown(false);

			// Timber : limite par niveau, et les constructions sans feuilles sont épargnées.
			BlockPos trunk = feet.offset(3, 0, -3);
			check(chop(mc, trunk, 1, true) == 16, "Timber I : 16 bûches");
			check(chop(mc, trunk, 2, true) == 20, "Timber II : les 20 bûches");
			check(chop(mc, trunk, 3, false) == 1, "Timber : sans feuilles naturelles, une seule bûche");
			LOGGER.info("[mcextended-test] Magnétisme, Excavation et Timber OK");
		});
	}

	/** Dresse 20 bûches, coupe celle du bas et renvoie le nombre de bûches disparues. */
	private static int chop(MinecraftServer mc, BlockPos base, int timber, boolean leaves) {
		ServerLevel level = level(mc);
		for (int y = 0; y < 20; y++) {
			level.setBlockAndUpdate(base.above(y), Blocks.OAK_LOG.defaultBlockState());
		}
		level.setBlockAndUpdate(base.above(20), leaves ? Blocks.OAK_LEAVES.defaultBlockState()
				: Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
		hold(mc, Items.DIAMOND_AXE, ModEnchantments.TIMBER, timber);
		player(mc).gameMode.destroyBlock(base);
		int gone = 0;
		for (int y = 0; y < 20; y++) {
			gone += level.getBlockState(base.above(y)).isAir() ? 1 : 0;
			level.setBlockAndUpdate(base.above(y), Blocks.AIR.defaultBlockState());
		}
		level.setBlockAndUpdate(base.above(20), Blocks.AIR.defaultBlockState());
		return gone;
	}

	private void testFarming(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			BlockPos center = player.blockPosition().offset(0, 0, -4);
			CropBlock wheat = (CropBlock) Blocks.WHEAT;
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 0, 2))) {
				level.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState(), 2);
				level.setBlock(pos, wheat.getStateForAge(7), 2);
			}
			player.getInventory().clearContent();
			player.getInventory().add(new ItemStack(Items.STONE));
			hold(mc, Items.DIAMOND_HOE, ModEnchantments.GREEN_HAND, 1);
			player.getInventory().add(new ItemStack(Items.WHEAT_SEEDS, 9));
			player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(center), Direction.UP, center, false));
			int young = 0;
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 0, 2))) {
				young += level.getBlockState(pos).is(wheat) && wheat.getAge(level.getBlockState(pos)) == 0 ? 1 : 0;
			}
			check(young == 9, "Green Hand I : 9 plants replantés, trouvé " + young);
			check(player.getMainHandItem().getDamageValue() == 9, "Green Hand : 9 d'usure");
			check(!level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(3)).isEmpty(), "Green Hand : récolte au sol");
			level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(6)).forEach(Entity::discard);
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 0, 2))) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
			}
			LOGGER.info("[mcextended-test] Green Hand OK");
		});
	}

	private void testRicochet(ClientGameTestContext context, TestServerContext server) {
		for (net.minecraft.world.item.Item weapon : List.of(Items.BOW, Items.CROSSBOW, Items.TRIDENT)) {
			List<LivingEntity> husks = new java.util.ArrayList<>();
			server.runOnServer(mc -> {
				ServerPlayer player = player(mc);
				ServerLevel level = level(mc);
				player.getInventory().clearContent();
				BlockPos feet = player.blockPosition();
				for (int i = 0; i < 4; i++) {
					Mob husk = (Mob) EntityType.HUSK.spawn(level, feet.offset(i * 3 - 4, 0, -8), EntitySpawnReason.COMMAND);
					husk.setNoAi(true);
					husk.setBaby(false);
					husks.add(husk);
				}
				ItemStack stack = new ItemStack(weapon);
				stack.enchant(holder(mc, ModEnchantments.RICOCHET), 2);
				AbstractArrow projectile;
				if (weapon == Items.TRIDENT) {
					stack.enchant(holder(mc, Enchantments.LOYALTY), 3);
					projectile = new ThrownTrident(level, player, stack);
				} else {
					projectile = new Arrow(level, player, new ItemStack(Items.ARROW), stack);
				}
				Vec3 target = husks.getFirst().getBoundingBox().getCenter();
				projectile.setPos(target.x, target.y, target.z + 2);
				projectile.shoot(0, 0.02, -1, 2.0F, 0.0F);
				level.addFreshEntity(projectile);
			});
			context.waitTicks(100);
			server.runOnServer(mc -> {
				List<Float> health = husks.stream().map(LivingEntity::getHealth).toList();
				check(health.get(0) < 20 && health.get(1) < 20 && health.get(2) < 20 && health.get(3) == 20,
						"Ricochet II (" + weapon + ") : 3 monstres touchés sur 4, vies " + health);
				check(20 - health.get(1) < 20 - health.get(0) && 20 - health.get(2) < 20 - health.get(1),
						"Ricochet (" + weapon + ") : les dégâts diminuent à chaque rebond, vies " + health);
				if (weapon == Items.TRIDENT) {
					check(player(mc).getInventory().countItem(Items.TRIDENT) == 1, "le trident doit revenir avec Loyauté");
				}
				husks.forEach(Entity::discard);
				LOGGER.info("[mcextended-test] Ricochet {} OK : {}", weapon, health);
			});
			context.waitTicks(5);
		}
		server.runOnServer(mc -> {
			// Bourrasque n'efface que 20 blocs de chute.
			ServerPlayer player = player(mc);
			ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
			boots.enchant(holder(mc, ModEnchantments.GUST), 1);
			player.setItemSlot(EquipmentSlot.FEET, boots);
			player.fallDistance = 30.0;
			DoubleJump.onServer(player);
			check(player.fallDistance == 10.0, "Bourrasque : 30 blocs -> 10 attendus, trouvé " + player.fallDistance);
			player.fallDistance = 12.0;
			DoubleJump.onServer(player);
			check(player.fallDistance == 0.0, "Bourrasque : 12 blocs effacés en entier");
			player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		});
	}

	private void testDoubleJump(ClientGameTestContext context, TestServerContext server) {
		double without = jumpHeight(context);
		server.runOnServer(mc -> {
			ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
			boots.enchant(holder(mc, ModEnchantments.GUST), 1);
			player(mc).setItemSlot(EquipmentSlot.FEET, boots);
		});
		context.waitTicks(10);
		double with = jumpHeight(context);
		check(without < 1.4 && with > 1.8, "Bourrasque : hauteur " + without + " sans, " + with + " avec");
		LOGGER.info("[mcextended-test] Bourrasque OK : {} -> {}", without, with);
	}

	/** Saute, rappuie en l'air, et renvoie la hauteur maximale atteinte. */
	private static double jumpHeight(ClientGameTestContext context) {
		context.waitTicks(20);
		double start = context.computeOnClient(mc -> mc.player.getY());
		double best = 0;
		for (int tick = 0; tick < 30; tick++) {
			if (tick == 0 || tick == 6) {
				context.getInput().holdKey(options -> options.keyJump);
			} else if (tick == 2 || tick == 8) {
				context.getInput().releaseKey(options -> options.keyJump);
			}
			context.waitTick();
			best = Math.max(best, context.computeOnClient(mc -> mc.player.getY()) - start);
		}
		return best;
	}

	private void testSecondWind(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
			chestplate.enchant(holder(mc, ModEnchantments.SECOND_WIND), 2);
			player.setItemSlot(EquipmentSlot.CHEST, chestplate);
			player.setHealth(20.0F);
			player.invulnerableTime = 0;
			player.hurtServer(level(mc), level(mc).damageSources().generic(), 1000.0F);
			check(player.isAlive() && player.getHealth() == 4.0F, "Second souffle II : 4 PV, trouvé " + player.getHealth());
			check(chestplate.getDamageValue() == 132, "Second souffle : 25 % d'usure, trouvé " + chestplate.getDamageValue());
			check(Cooldowns.SECOND_WIND.remaining(player) == Cooldowns.SECOND_WIND.ticks(), "recharge de 5 min");
			// Pendant la recharge, plus de sauvetage.
			player.invulnerableTime = 0;
			player.hurtServer(level(mc), level(mc).damageSources().generic(), 1000.0F);
			check(player.isDeadOrDying(), "Second souffle : pas de second sauvetage pendant la recharge");
			LOGGER.info("[mcextended-test] Second souffle OK");
		});
	}

	private void testNightOwlAndSwiftness(ClientGameTestContext context, TestServerContext server) {
		// Le test précédent finit par la mort du joueur.
		context.runOnClient(mc -> {
			if (mc.player.isDeadOrDying()) {
				mc.player.respawn();
				mc.setScreen(null);
			}
		});
		context.waitTicks(40);
		double base = server.computeOnServer(mc -> player(mc).getAttributeValue(Attributes.MOVEMENT_SPEED));
		server.runOnServer(mc -> {
			ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
			helmet.enchant(holder(mc, ModEnchantments.NIGHT_OWL), 1);
			player(mc).setItemSlot(EquipmentSlot.HEAD, helmet);
			ItemStack leggings = new ItemStack(Items.DIAMOND_LEGGINGS);
			leggings.enchant(holder(mc, ModEnchantments.SWIFTNESS), 3);
			player(mc).setItemSlot(EquipmentSlot.LEGS, leggings);
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			check(player(mc).hasEffect(MobEffects.NIGHT_VISION), "Nyctalope : vision nocturne attendue");
			double speed = player(mc).getAttributeValue(Attributes.MOVEMENT_SPEED);
			check(Math.abs(speed / base - 1.2) < 0.001, "Rapidité III : +20 % attendus, trouvé " + speed / base);
		});
		// La touche éteint puis rallume.
		context.getInput().pressKey(GLFW.GLFW_KEY_N);
		context.waitTicks(10);
		server.runOnServer(mc -> check(!player(mc).hasEffect(MobEffects.NIGHT_VISION), "Nyctalope : la touche doit éteindre"));
		context.getInput().pressKey(GLFW.GLFW_KEY_N);
		context.waitTicks(10);
		server.runOnServer(mc -> {
			check(player(mc).hasEffect(MobEffects.NIGHT_VISION), "Nyctalope : la touche doit rallumer");
			player(mc).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			player(mc).setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			check(!player(mc).hasEffect(MobEffects.NIGHT_VISION), "Nyctalope : sans casque, plus de vision");
			// Un effet venu d'ailleurs n'est pas retiré.
			player(mc).addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600));
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			check(player(mc).hasEffect(MobEffects.NIGHT_VISION), "la potion doit rester");
			player(mc).removeAllEffects();
		});
		LOGGER.info("[mcextended-test] Nyctalope et Rapidité OK");
	}

	private void testResonance(ClientGameTestContext context, TestServerContext server) {
		List<LivingEntity> husks = new java.util.ArrayList<>();
		server.runOnServer(mc -> {
			level(mc).getEntitiesOfClass(Mob.class, player(mc).getBoundingBox().inflate(40)).forEach(Entity::discard);
			for (int distance : new int[] {10, 16}) {
				Mob husk = (Mob) EntityType.HUSK.spawn(level(mc), player(mc).blockPosition().east(distance), EntitySpawnReason.COMMAND);
				husk.setNoAi(true);
				husk.setNoGravity(true);
				husks.add(husk);
			}
			ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
			helmet.enchant(holder(mc, ModEnchantments.RESONANCE), 1);
			player(mc).setItemSlot(EquipmentSlot.HEAD, helmet);
		});
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(20);
		server.runOnServer(mc -> check(!husks.get(0).hasEffect(MobEffects.GLOWING), "Résonance : pas avant 2 s"));
		context.waitTicks(40);
		server.runOnServer(mc -> {
			check(husks.get(0).hasEffect(MobEffects.GLOWING), "Résonance I : le monstre à 10 blocs doit briller");
			check(!husks.get(1).hasEffect(MobEffects.GLOWING), "Résonance I : portée de 12 blocs seulement");
		});
		// La lueur s'éteint et la recharge empêche de recommencer tout de suite.
		context.waitTicks(100);
		server.runOnServer(mc -> check(!husks.get(0).hasEffect(MobEffects.GLOWING), "Résonance : recharge de 15 s"));
		context.getInput().releaseKey(options -> options.keyShift);
		String tooltip = context.computeOnClient(mc -> {
			ItemStack helmet = mc.player.getItemBySlot(EquipmentSlot.HEAD);
			return helmet.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player,
					net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(Component::getString).toList().toString();
		});
		check(tooltip.matches("(?s).*(recharge|ready in) \\d+ s.*"), "infobulle de recharge attendue : " + tooltip);
		LOGGER.info("[mcextended-test] Infobulle OK : {}", tooltip);
		server.runOnServer(mc -> {
			husks.forEach(Entity::discard);
			player(mc).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Résonance OK");
	}

	private void testHuntersMark(ClientGameTestContext context, TestServerContext server) {
		List<LivingEntity> husks = new java.util.ArrayList<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			for (int i = 0; i < 2; i++) {
				Mob husk = (Mob) EntityType.HUSK.spawn(level, player.blockPosition().offset(i * 6 - 3, 0, -8), EntitySpawnReason.COMMAND);
				husk.setNoAi(true);
				husk.setBaby(false);
				husks.add(husk);
			}
		});
		for (int i = 0; i < 2; i++) {
			int index = i;
			server.runOnServer(mc -> {
				ItemStack bow = new ItemStack(Items.BOW);
				bow.enchant(holder(mc, ModEnchantments.HUNTERS_MARK), 3);
				Arrow arrow = new Arrow(level(mc), player(mc), new ItemStack(Items.ARROW), bow);
				Vec3 target = husks.get(index).getBoundingBox().getCenter();
				arrow.setPos(target.x, target.y, target.z + 2);
				arrow.shoot(0, 0.02, -1, 2.0F, 0.0F);
				level(mc).addFreshEntity(arrow);
			});
			context.waitTicks(30);
			server.runOnServer(mc -> check(husks.get(index).hasEffect(MobEffects.GLOWING), "Traque : la cible doit briller"));
		}
		server.runOnServer(mc -> {
			// La seconde cible a pris la marque : la première ne subit plus de bonus.
			float old = hit(mc, husks.get(0), 20.0F);
			float marked = hit(mc, husks.get(1), 20.0F);
			check(old > 0 && Math.abs(marked / old - 1.3F) < 0.01F, "Traque III : +30 % attendus, " + old + " puis " + marked);
		});
		context.waitTicks(130);
		server.runOnServer(mc -> {
			float after = hit(mc, husks.get(1), 20.0F);
			float other = hit(mc, husks.get(0), 20.0F);
			check(Math.abs(after - other) < 0.01F, "Traque : la marque dure 6 s, " + after + " contre " + other);
			husks.forEach(Entity::discard);
			LOGGER.info("[mcextended-test] Traque OK");
		});
	}

	private void testChargedStrike(ClientGameTestContext context, TestServerContext server) {
		List<LivingEntity> husks = new java.util.ArrayList<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			player.getInventory().setSelectedSlot(0);
			player.teleportTo(level(mc), player.getX(), player.getY(), player.getZ(), Set.of(), 180.0F, 15.0F, true);
			hold(mc, Items.IRON_SWORD, ModEnchantments.CHARGED_STRIKE, 3);
			Mob husk = (Mob) EntityType.HUSK.spawn(level(mc), player.blockPosition().relative(Direction.NORTH, 2), EntitySpawnReason.COMMAND);
			husk.setNoAi(true);
			husk.setBaby(false);
			husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
			husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
			husks.add(husk);
		});
		context.waitTicks(30);
		float tooShort = strike(context, server, husks.getFirst(), 5);
		check(tooShort == 0, "Chargement : rien avant le premier palier, trouvé " + tooShort);
		float first = strike(context, server, husks.getFirst(), 14);
		float full = strike(context, server, husks.getFirst(), 40);
		check(first > 0 && Math.abs(full / first - 2.0F / 1.5F) < 0.05F,
				"Chargement III : palier 1 (×1,5) puis palier 3 (×2), trouvé " + first + " et " + full);
		// Le clic gauche reste un coup normal et immédiat.
		server.runOnServer(mc -> {
			husks.getFirst().setHealth(200.0F);
			husks.getFirst().invulnerableTime = 0;
		});
		context.waitTicks(25);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(5);
		float normal = server.computeOnServer(mc -> 200.0F - husks.getFirst().getHealth());
		check(normal > 0 && Math.abs(full / normal - 2.0F) < 0.1F, "Chargement : coup normal " + normal + ", chargé " + full);
		// Pendant la charge : ralenti, et un coup reçu l'annule.
		double base = server.computeOnServer(mc -> player(mc).getAttributeValue(Attributes.MOVEMENT_SPEED));
		// L'attaque précédente doit être rechargée : l'épée est alors en place.
		context.waitTicks(30);
		context.getInput().holdKey(options -> options.keyUse);
		float lowest = 0;
		for (int tick = 0; tick < 35; tick++) {
			context.waitTick();
			float drop = context.computeOnClient(mc -> ChargedStrikeClient.drop(1.0F));
			check(drop >= lowest, "Chargement : l'arme ne doit que descendre, " + lowest + " puis " + drop);
			check(drop - lowest <= 1.0F / 30 + 0.001F, "Chargement : descente régulière attendue, saut de " + (drop - lowest));
			check(handHeight(context) > 0.99F, "Chargement : l'épée ne doit pas sursauter, hauteur " + handHeight(context));
			lowest = drop;
		}
		check(lowest == 1.0F, "Chargement : l'arme doit arriver en bas, trouvé " + lowest);
		float before = server.computeOnServer(mc -> husks.getFirst().getHealth());
		server.runOnServer(mc -> {
			double slowed = player(mc).getAttributeValue(Attributes.MOVEMENT_SPEED);
			check(Math.abs(slowed / base - 0.5) < 0.001, "Chargement : vitesse divisée par 2, trouvé " + slowed / base);
			player(mc).invulnerableTime = 0;
			player(mc).hurtServer(level(mc), level(mc).damageSources().generic(), 1.0F);
		});
		context.waitTicks(10);
		// Touché : l'animation s'arrête, même si le clic droit reste maintenu.
		for (int tick = 0; tick < 10; tick++) {
			context.waitTick();
			check(context.computeOnClient(mc -> ChargedStrikeClient.drop(1.0F)) == 0.0F && handHeight(context) > 0.99F,
					"Chargement : l'animation doit s'arrêter après un coup reçu");
		}
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(mc -> {
			check(husks.getFirst().getHealth() == before, "Chargement : un coup reçu doit annuler la charge");
			check(player(mc).getAttributeValue(Attributes.MOVEMENT_SPEED) == base, "Chargement : vitesse rendue");
			husks.forEach(Entity::discard);
			player(mc).setHealth(20.0F);
		});
		LOGGER.info("[mcextended-test] Chargement OK : normal {}, paliers {} et {}", normal, first, full);
	}

	/** Hauteur de la main principale à l'écran (1 : arme en place). */
	private static float handHeight(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			try {
				var renderer = mc.gameRenderer.itemInHandRenderer;
				var field = renderer.getClass().getDeclaredField("mainHandHeight");
				field.setAccessible(true);
				return field.getFloat(renderer);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** Maintient le clic droit {@code held} ticks et renvoie les dégâts infligés. */
	private static float strike(ClientGameTestContext context, TestServerContext server, LivingEntity target, int held) {
		server.runOnServer(mc -> {
			target.setHealth(200.0F);
			target.invulnerableTime = 0;
		});
		context.waitTicks(25);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(held);
		server.runOnServer(mc -> check(target.getHealth() == 200.0F, "Chargement : rien avant le relâchement"));
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(8);
		return server.computeOnServer(mc -> 200.0F - target.getHealth());
	}

	private void testParry(ClientGameTestContext context, TestServerContext server) {
		List<LivingEntity> mobs = new java.util.ArrayList<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			ItemStack shield = new ItemStack(Items.SHIELD);
			shield.enchant(holder(mc, ModEnchantments.PARRY), 2);
			player.setItemInHand(InteractionHand.OFF_HAND, shield);
			player.teleportTo(level(mc), player.getX(), player.getY(), player.getZ(), Set.of(), 180.0F, 0.0F, true);
			Mob husk = (Mob) EntityType.HUSK.spawn(level(mc), player.blockPosition().relative(Direction.NORTH, 3), EntitySpawnReason.COMMAND);
			husk.setNoAi(true);
			husk.setBaby(false);
			mobs.add(husk);
		});
		context.waitTicks(10);
		// Au bon moment : l'attaquant est étourdi et ne peut plus blesser.
		context.getInput().holdKey(options -> options.keyUse);
		waitForShield(context, server);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			LivingEntity husk = mobs.getFirst();
			player.invulnerableTime = 0;
			player.hurtServer(level(mc), level(mc).damageSources().mobAttack(husk), 4.0F);
			check(player.getHealth() == 20.0F, "le bouclier doit bloquer");
			check(Parry.isStunned(husk), "Parade : attaquant étourdi attendu (ticks " + player.getTicksUsingItem() + ")");
		});
		context.waitTicks(45);
		server.runOnServer(mc -> check(!Parry.isStunned(mobs.getFirst()), "Parade II : 2 s d'étourdissement"));
		// Trop tard : le bouclier bloque mais n'étourdit pas.
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.invulnerableTime = 0;
			player.hurtServer(level(mc), level(mc).damageSources().mobAttack(mobs.getFirst()), 4.0F);
			check(!Parry.isStunned(mobs.getFirst()), "Parade : pas d'étourdissement après la fenêtre");
		});
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(10);
		// Juste après la fenêtre de 0,15 s : bloqué, sans étourdissement.
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(11);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.invulnerableTime = 0;
			player.hurtServer(level(mc), level(mc).damageSources().mobAttack(mobs.getFirst()), 4.0F);
			check(player.getHealth() == 20.0F && !Parry.isStunned(mobs.getFirst()), "Parade : fenêtre trop large");
		});
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(10);
		// Un projectile paré repart vers son tireur.
		context.getInput().holdKey(options -> options.keyUse);
		waitForShield(context, server);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			LivingEntity husk = mobs.getFirst();
			husk.setHealth(20.0F);
			Arrow arrow = new Arrow(level(mc), husk, new ItemStack(Items.ARROW), null);
			arrow.setPos(player.getX(), player.getEyeY() - 0.2, player.getZ() - 1.6);
			arrow.shoot(0, 0, 1, 1.6F, 0.0F);
			level(mc).addFreshEntity(arrow);
		});
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyUse);
		server.runOnServer(mc -> {
			check(mobs.getFirst().getHealth() < 20.0F, "Parade : la flèche renvoyée doit toucher son tireur");
			check(player(mc).getHealth() == 20.0F, "Parade : le joueur ne doit rien subir");
			mobs.forEach(Entity::discard);
			player(mc).setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Parade OK");
	}

	/** Attend le premier tick où le bouclier du joueur protège, vu par le serveur. */
	private static void waitForShield(ClientGameTestContext context, TestServerContext server) {
		for (int i = 0; i < 40 && server.computeOnServer(mc -> player(mc).getTicksUsingItem()) < 5; i++) {
			context.waitTick();
		}
		int ticks = server.computeOnServer(mc -> player(mc).getTicksUsingItem());
		LOGGER.info("[mcextended-test] bouclier prêt depuis {} ticks", ticks);
	}

	private void testLiftoff(ClientGameTestContext context, TestServerContext server) {
		for (int level : new int[] {1, 3}) {
			server.runOnServer(mc -> {
				ItemStack elytra = new ItemStack(Items.ELYTRA);
				elytra.enchant(holder(mc, ModEnchantments.LIFTOFF), level);
				player(mc).setItemSlot(EquipmentSlot.CHEST, elytra);
				player(mc).removeAttached(Cooldowns.LIFTOFF.readyAt());
				player(mc).setHealth(20.0F);
			});
			context.waitTicks(40);
			double start = context.computeOnClient(mc -> mc.player.getY());
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(25);
			context.getInput().holdKey(options -> options.keyJump);
			context.waitTicks(2);
			context.getInput().releaseKey(options -> options.keyJump);
			context.getInput().releaseKey(options -> options.keyShift);
			double best = 0;
			boolean glided = false;
			for (int tick = 0; tick < 70; tick++) {
				context.waitTick();
				best = Math.max(best, context.computeOnClient(mc -> mc.player.getY()) - start);
				glided |= context.computeOnClient(mc -> mc.player.isFallFlying());
			}
			int wanted = level == 1 ? 15 : 35;
			check(Math.abs(best - wanted) < wanted * 0.15, "Envol " + level + " : environ " + wanted + " blocs, trouvé " + best);
			check(glided, "Envol : les élytres doivent s'ouvrir");
			server.runOnServer(mc -> {
				ItemStack elytra = player(mc).getItemBySlot(EquipmentSlot.CHEST);
				check(elytra.getDamageValue() >= 30, "Envol : 30 de durabilité, trouvé " + elytra.getDamageValue());
				check(!Liftoff.launch(player(mc)), "Envol : pas de second envol pendant la recharge ou en l'air");
				player(mc).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
				player(mc).teleportTo(player(mc).getX(), start, player(mc).getZ());
				player(mc).fallDistance = 0;
			});
			LOGGER.info("[mcextended-test] Envol {} OK : {} blocs", level, best);
		}
	}

	private void testVeinMiner(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			player.getInventory().clearContent();
			BlockPos start = player.blockPosition().offset(3, 3, 0);
			for (int[] limit : new int[][] {{1, 8}, {2, 16}, {3, 20}}) {
				// Une veine de 20 blocs qui mélange pierre et ardoise, et un minerai différent au bout.
				for (int i = 0; i < 20; i++) {
					level.setBlockAndUpdate(start.east(i), (i % 2 == 0 ? Blocks.IRON_ORE : Blocks.DEEPSLATE_IRON_ORE).defaultBlockState());
				}
				level.setBlockAndUpdate(start.above(), Blocks.GOLD_ORE.defaultBlockState());
				hold(mc, Items.DIAMOND_PICKAXE, ModEnchantments.VEIN_MINER, limit[0]);
				player.gameMode.destroyBlock(start);
				int broken = 0;
				for (int i = 0; i < 20; i++) {
					broken += level.getBlockState(start.east(i)).isAir() ? 1 : 0;
				}
				check(broken == limit[1], "Mineur de veine " + limit[0] + " : " + limit[1] + " blocs attendus, trouvé " + broken);
				check(level.getBlockState(start.above()).is(Blocks.GOLD_ORE), "Mineur de veine : un autre minerai doit rester");
				check(player.getMainHandItem().getDamageValue() == limit[1], "Mineur de veine : 1 durabilité par bloc, trouvé " + player.getMainHandItem().getDamageValue());
			}
			// Accroupi, ou avec une pioche trop faible : un seul bloc.
			for (boolean sneaking : new boolean[] {true, false}) {
				level.setBlockAndUpdate(start, Blocks.DIAMOND_ORE.defaultBlockState());
				level.setBlockAndUpdate(start.east(), Blocks.DIAMOND_ORE.defaultBlockState());
				hold(mc, sneaking ? Items.DIAMOND_PICKAXE : Items.STONE_PICKAXE, ModEnchantments.VEIN_MINER, 3);
				player.setShiftKeyDown(sneaking);
				player.gameMode.destroyBlock(start);
				player.setShiftKeyDown(false);
				check(level.getBlockState(start.east()).is(Blocks.DIAMOND_ORE), "Mineur de veine : un seul bloc attendu (accroupi " + sneaking + ")");
			}
			level.setBlockAndUpdate(start.east(), Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(start.above(), Blocks.AIR.defaultBlockState());
			player.getInventory().clearContent();
			LOGGER.info("[mcextended-test] Mineur de veine OK");
		});
	}

	private void testDiscretion(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			LivingEntity husk = spawn(mc, EntityType.HUSK);
			double normal = player.getVisibilityPercent(husk);
			double[] expected = {0.8, 0.65, 0.5};
			for (int level = 1; level <= 3; level++) {
				ItemStack legs = new ItemStack(Items.DIAMOND_LEGGINGS);
				legs.enchant(holder(mc, ModEnchantments.DISCRETION), level);
				player.setItemSlot(EquipmentSlot.LEGS, legs);
				double ratio = player.getVisibilityPercent(husk) / normal;
				check(Math.abs(ratio - expected[level - 1]) < 0.01, "Discrétion " + level + " : " + expected[level - 1] + " attendu, trouvé " + ratio);
			}
			LivingEntity warden = spawn(mc, EntityType.WARDEN);
			check(Math.abs(player.getVisibilityPercent(warden) - normal) < 0.01, "Discrétion : sans effet sur le Warden");
			warden.discard();
			husk.addTag("mcextended.nemesis");
			check(Math.abs(player.getVisibilityPercent(husk) - normal) < 0.01, "Discrétion : sans effet sur l'ennemi juré");
			husk.removeTag("mcextended.nemesis");
			husk.hurtServer(level(mc), level(mc).damageSources().playerAttack(player), 1.0F);
			check(Math.abs(player.getVisibilityPercent(husk) - normal) < 0.01, "Discrétion : frapper doit révéler");
			husk.discard();
		});
		// La discrétion revient après 5 s sans frapper.
		context.waitTicks(110);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			LivingEntity husk = spawn(mc, EntityType.HUSK);
			double hidden = player.getVisibilityPercent(husk);
			player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
			check(Math.abs(hidden / player.getVisibilityPercent(husk) - 0.5) < 0.01, "Discrétion : doit revenir après 5 s");
			husk.discard();
			player.getInventory().clearContent();
			LOGGER.info("[mcextended-test] Discrétion OK");
		});
	}

	private void testSoulBond(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamerule keep_inventory false");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			sword.enchant(holder(mc, ModEnchantments.SOUL_BOND), 1);
			ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
			chest.enchant(holder(mc, ModEnchantments.SOUL_BOND), 1);
			chest.setDamageValue(chest.getMaxDamage() - 10);
			player.getInventory().setItem(3, sword);
			player.setItemSlot(EquipmentSlot.CHEST, chest);
			player.getInventory().setItem(5, new ItemStack(Items.DIRT, 7));
			player.kill(level(mc));
			List<ItemEntity> dropped = level(mc).getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8.0));
			check(dropped.stream().anyMatch(item -> item.getItem().is(Items.DIRT)), "Lien d'âme : le reste doit tomber");
			check(dropped.stream().noneMatch(item -> item.getItem().is(Items.DIAMOND_SWORD) || item.getItem().is(Items.DIAMOND_CHESTPLATE)),
					"Lien d'âme : les objets liés ne doivent pas tomber");
		});
		context.waitTicks(25);
		context.runOnClient(mc -> mc.player.respawn());
		context.waitTicks(20);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack sword = player.getInventory().getItem(3);
			ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
			check(player.isAlive() && sword.is(Items.DIAMOND_SWORD), "Lien d'âme : l'épée doit revenir à sa place, trouvé " + sword);
			check(sword.getDamageValue() == (int) Math.ceil(sword.getMaxDamage() * 0.25F), "Lien d'âme : -25 % attendu, trouvé " + sword.getDamageValue());
			check(chest.is(Items.DIAMOND_CHESTPLATE) && chest.getDamageValue() == chest.getMaxDamage() - 1,
					"Lien d'âme : le plastron usé doit revenir avec 1 de durabilité, trouvé " + chest);
			check(player.getInventory().getItem(5).isEmpty(), "Lien d'âme : le reste ne revient pas");
			player.getInventory().clearContent();
			LOGGER.info("[mcextended-test] Lien d'âme OK");
		});
		context.setScreen(() -> null);
	}

	private void testLightness(ClientGameTestContext context, TestServerContext server) {
		for (net.minecraft.world.item.Item weapon : List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE)) {
			server.runOnServer(mc -> player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon)));
			context.waitTicks(3);
			double base = server.computeOnServer(mc -> player(mc).getAttributeValue(Attributes.ATTACK_SPEED));
			for (int level = 1; level <= 3; level++) {
				int lvl = level;
				server.runOnServer(mc -> hold(mc, weapon, ModEnchantments.LIGHTNESS, lvl));
				context.waitTicks(3);
				double speed = server.computeOnServer(mc -> player(mc).getAttributeValue(Attributes.ATTACK_SPEED));
				check(Math.abs(speed / base - (1 + 0.1 * lvl)) < 0.001,
						"Légèreté " + lvl + " (" + weapon + ") : +" + 10 * lvl + " % attendus, trouvé " + speed / base);
			}
		}
		server.runOnServer(mc -> player(mc).getInventory().clearContent());
		LOGGER.info("[mcextended-test] Légèreté OK");
	}

	private void testLongReach(ClientGameTestContext context, TestServerContext server) {
		BlockPos[] targets = new BlockPos[2];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			player.teleportTo(level(mc), Math.floor(player.getX()) + 0.5, player.getY(), Math.floor(player.getZ()) + 0.5, Set.of(), 180.0F, 0.0F, true);
		});
		server.runCommand("execute at @a run fill ~-3 ~ ~-9 ~3 ~4 ~-1 air");
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			BlockPos eye = BlockPos.containing(player.getEyePosition());
			targets[0] = eye.north(7);
			targets[1] = eye.north(3).east();
			level(mc).setBlockAndUpdate(targets[0], Blocks.STONE.defaultBlockState());
			level(mc).setBlockAndUpdate(targets[1], Blocks.STONE.defaultBlockState());
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
		});
		context.waitTicks(5);
		check(!aimsAt(context, targets[0]), "Long bras : sans enchantement, le bloc à 7 blocs est trop loin");
		server.runOnServer(mc -> {
			hold(mc, Items.DIAMOND_PICKAXE, ModEnchantments.LONG_REACH, 3);
			player(mc).setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIRT, 4));
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(Math.abs(player.blockInteractionRange() - 7.5) < 0.001, "Long bras III : portée 7,5 attendue, trouvé " + player.blockInteractionRange());
			// Côté serveur : le bloc proche s'utilise, le bloc lointain non.
			ItemStack dirt = player.getOffhandItem();
			InteractionResult far = player.gameMode.useItemOn(player, level(mc), dirt, InteractionHand.OFF_HAND,
					new BlockHitResult(Vec3.atCenterOf(targets[0]).add(0, 0, 0.5), Direction.SOUTH, targets[0], false));
			check(!far.consumesAction() && level(mc).getBlockState(targets[0].south()).isAir(), "Long bras : pas de pose au-delà de la portée normale");
			InteractionResult near = player.gameMode.useItemOn(player, level(mc), dirt, InteractionHand.OFF_HAND,
					new BlockHitResult(Vec3.atCenterOf(targets[1]).add(0, 0, 0.5), Direction.SOUTH, targets[1], false));
			check(near.consumesAction() && level(mc).getBlockState(targets[1].south()).is(Blocks.DIRT), "Long bras : la pose reste normale de près");
			level(mc).setBlockAndUpdate(targets[1].south(), Blocks.AIR.defaultBlockState());
			level(mc).setBlockAndUpdate(targets[1], Blocks.AIR.defaultBlockState());
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIRT, 4));
		});
		context.waitTicks(3);
		check(aimsAt(context, targets[0]), "Long bras III : le bloc à 7 blocs doit être visé");
		// Clic droit pour de vrai : rien n'est posé.
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(5);
		server.runOnServer(mc -> check(level(mc).getBlockState(targets[0].south()).isAir()
				&& player(mc).getOffhandItem().getCount() == 4, "Long bras : le clic droit lointain ne doit rien poser"));
		// Clic gauche maintenu : le bloc lointain se mine.
		context.getInput().holdKey(options -> options.keyAttack);
		context.waitTicks(40);
		context.getInput().releaseKey(options -> options.keyAttack);
		server.runOnServer(mc -> {
			check(level(mc).getBlockState(targets[0]).isAir(), "Long bras : le bloc à 7 blocs doit se miner");
			player(mc).getInventory().clearContent();
			level(mc).getEntitiesOfClass(ItemEntity.class, player(mc).getBoundingBox().inflate(10)).forEach(Entity::discard);
		});
		LOGGER.info("[mcextended-test] Long bras OK");
	}

	private static boolean aimsAt(ClientGameTestContext context, BlockPos pos) {
		return context.computeOnClient(mc -> mc.hitResult instanceof BlockHitResult hit
				&& hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getBlockPos().equals(pos));
	}

	private void testMegaJump(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute at @a run fill ~-2 ~ ~-2 ~2 ~8 ~2 air");
		server.runOnServer(mc -> {
			ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
			boots.enchant(holder(mc, ModEnchantments.MEGA_JUMP), 2);
			player(mc).setItemSlot(EquipmentSlot.FEET, boots);
			player(mc).setHealth(20.0F);
		});
		context.waitTicks(10);
		double shortCharge = crouchJump(context, 25);
		check(shortCharge < 1.4, "Méga saut : rien avant 3 s accroupi, trouvé " + shortCharge);
		double level2 = crouchJump(context, 65);
		check(Math.abs(level2 - 4.25) < 0.4, "Méga saut II : environ 4,25 blocs attendus, trouvé " + level2);
		context.waitTicks(20);
		server.runOnServer(mc -> {
			check(player(mc).getHealth() == 20.0F, "Méga saut : pas de dégâts de chute, PV " + player(mc).getHealth());
			check(Cooldowns.MEGA_JUMP.remaining(player(mc)) > 0, "Méga saut : recharge attendue");
		});
		double cooling = crouchJump(context, 65);
		check(cooling < 1.4, "Méga saut : pas de second méga saut pendant la recharge, trouvé " + cooling);
		server.runOnServer(mc -> {
			ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
			boots.enchant(holder(mc, ModEnchantments.MEGA_JUMP), 1);
			player(mc).setItemSlot(EquipmentSlot.FEET, boots);
			player(mc).removeAttached(Cooldowns.MEGA_JUMP.readyAt());
		});
		context.waitTicks(10);
		double level1 = crouchJump(context, 65);
		check(Math.abs(level1 - 3.25) < 0.4, "Méga saut I : environ 3,25 blocs attendus, trouvé " + level1);
		context.waitTicks(20);
		server.runOnServer(mc -> {
			long left = Cooldowns.MEGA_JUMP.remaining(player(mc));
			// 3 s se sont écoulées depuis le saut.
			check(left > 120 && left <= 140, "Méga saut : recharge de 10 s, reste " + left);
			player(mc).setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Méga saut OK : court {}, II {}, recharge {}, I {}", shortCharge, level2, cooling, level1);
	}

	/** Reste accroupi {@code ticks}, saute et renvoie la hauteur atteinte. */
	private static double crouchJump(ClientGameTestContext context, int ticks) {
		context.waitTicks(10);
		double start = context.computeOnClient(mc -> mc.player.getY());
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(ticks);
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(2);
		context.getInput().releaseKey(options -> options.keyJump);
		context.getInput().releaseKey(options -> options.keyShift);
		double best = 0;
		for (int tick = 0; tick < 40; tick++) {
			context.waitTick();
			best = Math.max(best, context.computeOnClient(mc -> mc.player.getY()) - start);
		}
		return best;
	}

	private void testHotAir(ClientGameTestContext context, TestServerContext server) {
		double[] start = new double[3];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack elytra = new ItemStack(Items.ELYTRA);
			elytra.enchant(holder(mc, ModEnchantments.HOT_AIR), 2);
			player.setItemSlot(EquipmentSlot.CHEST, elytra);
			player.setHealth(20.0F);
			start[0] = player.getX();
			start[1] = player.getY();
			start[2] = player.getZ();
			// Accroupi au sol : rien.
			player.setShiftKeyDown(true);
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			player(mc).setShiftKeyDown(false);
			check(Cooldowns.HOT_AIR.remaining(player(mc)) == 0, "Air chaud : rien hors du vol plané");
			player(mc).teleportTo(level(mc), start[0], start[1] + 60, start[2], Set.of(), 180.0F, -10.0F, true);
		});
		context.waitTicks(8);
		context.runOnClient(mc -> {
			if (mc.player.tryToStartFallFlying()) {
				mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
						net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
			}
		});
		context.waitTicks(5);
		check(server.computeOnServer(mc -> player(mc).isFallFlying()), "Air chaud : le joueur doit planer");
		double before = context.computeOnClient(mc -> mc.player.getDeltaMovement().length());
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().releaseKey(options -> options.keyShift);
		server.runOnServer(mc -> {
			List<net.minecraft.world.entity.projectile.FireworkRocketEntity> rockets = level(mc).getEntitiesOfClass(
					net.minecraft.world.entity.projectile.FireworkRocketEntity.class, player(mc).getBoundingBox().inflate(4));
			check(rockets.size() == 1, "Air chaud : une poussée attendue, trouvé " + rockets.size());
			var fireworks = rockets.getFirst().getItem().get(net.minecraft.core.component.DataComponents.FIREWORKS);
			check(fireworks != null && fireworks.flightDuration() == 2 && fireworks.explosions().isEmpty(),
					"Air chaud II : poussée de durée 2 sans explosion, trouvé " + fireworks);
			check(Cooldowns.HOT_AIR.remaining(player(mc)) > 5 * 60 * 20 - 20, "Air chaud : recharge de 5 min");
		});
		context.waitTicks(12);
		double boosted = context.computeOnClient(mc -> mc.player.getDeltaMovement().length());
		check(boosted > before + 0.5, "Air chaud : le joueur doit accélérer, " + before + " puis " + boosted);
		context.waitTicks(40);
		// Pendant la recharge : plus rien.
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().releaseKey(options -> options.keyShift);
		server.runOnServer(mc -> {
			check(level(mc).getEntitiesOfClass(net.minecraft.world.entity.projectile.FireworkRocketEntity.class,
					player(mc).getBoundingBox().inflate(8)).isEmpty(), "Air chaud : pas de seconde poussée pendant la recharge");
			ServerPlayer player = player(mc);
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			player.teleportTo(level(mc), start[0], start[1], start[2], Set.of(), 180.0F, 0.0F, true);
			player.resetFallDistance();
			player.setDeltaMovement(Vec3.ZERO);
			player.hurtMarked = true;
			player.setHealth(20.0F);
		});
		context.waitTicks(10);
		LOGGER.info("[mcextended-test] Air chaud OK : vitesse {} -> {}", before, boosted);
	}

	// ---------------------------------------------------------------- Lot 5 (0.17.0)

	private void testLot5Rules(TestServerContext server) {
		server.runOnServer(mc -> {
			for (ResourceKey<Enchantment> key : List.of(ModEnchantments.THROWING, ModEnchantments.FROSTBITE, ModEnchantments.GOURMET,
					ModEnchantments.PHOTOSYNTHESIS, ModEnchantments.AIR_AFFINITY, ModEnchantments.MONOLITH, ModEnchantments.PREMONITION)) {
				Holder<Enchantment> added = holder(mc, key);
				check(added.is(ModEnchantments.RUBY_TABLE) && added.is(EnchantmentTags.ON_RANDOM_LOOT) && added.is(EnchantmentTags.TRADEABLE)
						&& added.is(EnchantmentTags.ON_TRADED_EQUIPMENT) && !added.is(EnchantmentTags.IN_ENCHANTING_TABLE)
						&& !added.is(EnchantmentTags.CURSE), key.identifier() + " : table en rubis, butin et commerce");
			}
			for (ResourceKey<Enchantment> key : List.of(ModEnchantments.FRAGILITY, ModEnchantments.INSTABILITY)) {
				Holder<Enchantment> curse = holder(mc, key);
				check(curse.is(EnchantmentTags.CURSE) && curse.is(EnchantmentTags.ON_RANDOM_LOOT) && !curse.is(ModEnchantments.RUBY_TABLE)
						&& !curse.is(EnchantmentTags.TRADEABLE) && !curse.is(EnchantmentTags.ON_TRADED_EQUIPMENT)
						&& !curse.is(EnchantmentTags.IN_ENCHANTING_TABLE), key.identifier() + " : malédiction, seulement dans le butin");
				check(Enchantment.areCompatible(curse, holder(mc, Enchantments.MENDING))
						&& Enchantment.areCompatible(curse, holder(mc, Enchantments.UNBREAKING)), key.identifier() + " : aucune incompatibilité");
			}
			forbid(mc, ModEnchantments.THROWING, ModEnchantments.CHARGED_STRIKE, ModEnchantments.LIGHTNESS);
			forbid(mc, ModEnchantments.FROSTBITE, Enchantments.FLAME, ModEnchantments.RICOCHET);
			forbid(mc, ModEnchantments.GOURMET, ModEnchantments.NIGHT_OWL);
			forbid(mc, ModEnchantments.PHOTOSYNTHESIS, Enchantments.MENDING);
			forbid(mc, ModEnchantments.MONOLITH, Enchantments.PROTECTION, Enchantments.FIRE_PROTECTION,
					Enchantments.BLAST_PROTECTION, Enchantments.PROJECTILE_PROTECTION, ModEnchantments.SWIFTNESS);
			forbid(mc, ModEnchantments.SWIFTNESS, ModEnchantments.MONOLITH);
			forbid(mc, ModEnchantments.PREMONITION, ModEnchantments.HUNTERS_MARK);
			check(Enchantment.areCompatible(holder(mc, ModEnchantments.AIR_AFFINITY), holder(mc, ModEnchantments.LIFTOFF))
					&& Enchantment.areCompatible(holder(mc, ModEnchantments.AIR_AFFINITY), holder(mc, ModEnchantments.HOT_AIR)),
					"Affinité aérienne va avec Envol et Air chaud");
			Enchantment throwing = holder(mc, ModEnchantments.THROWING).value();
			check(throwing.isSupportedItem(new ItemStack(Items.DIAMOND_SWORD)) && throwing.isSupportedItem(new ItemStack(Items.DIAMOND_AXE))
					&& throwing.isSupportedItem(new ItemStack(Items.IRON_SPEAR)) && !throwing.isSupportedItem(new ItemStack(Items.DIAMOND_PICKAXE)),
					"Lancée : épée, hache et lance seulement");
			check(holder(mc, ModEnchantments.MONOLITH).value().isSupportedItem(new ItemStack(Items.DIAMOND_BOOTS))
					&& holder(mc, ModEnchantments.MONOLITH).value().isSupportedItem(new ItemStack(Items.DIAMOND_HELMET)),
					"Monolithe : toutes les pièces d'armure");
			LOGGER.info("[mcextended-test] Lot 5 : obtention et incompatibilités OK");
		});
	}

	/** Un golem de fer immobile à {@code distance} blocs au nord du joueur, le joueur tourné vers lui. */
	private static LivingEntity golemInFront(MinecraftServer mc, int distance) {
		ServerPlayer player = player(mc);
		ServerLevel level = level(mc);
		BlockPos feet = player.blockPosition();
		for (int z = 1; z <= distance + 1; z++) {
			for (int y = 0; y < 4; y++) {
				level.setBlockAndUpdate(feet.offset(0, y, -z), Blocks.AIR.defaultBlockState());
			}
			level.setBlockAndUpdate(feet.offset(0, -1, -z), Blocks.STONE.defaultBlockState());
		}
		Mob golem = (Mob) EntityType.IRON_GOLEM.spawn(level, feet.north(distance), EntitySpawnReason.COMMAND);
		golem.setNoAi(true);
		player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, Set.of(), 180.0F, 0.0F, true);
		player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, golem.getBoundingBox().getCenter());
		return golem;
	}

	private static List<com.mcextended.enchant.ThrownWeapon> thrownWeapons(MinecraftServer mc) {
		return level(mc).getEntitiesOfClass(com.mcextended.enchant.ThrownWeapon.class, player(mc).getBoundingBox().inflate(40));
	}

	/** Lancée 0.17.2 : la charge (accroupi + clic droit maintenu, puis relâché) avec les vraies touches. */
	private void testThrowingCharge(ClientGameTestContext context, TestServerContext server) {
		check(Throwing.power(4) == 0.0F && Throwing.power(5) > 0.0F && Throwing.power(20) == 1.0F
				&& Throwing.power(10) < Throwing.power(15), "Lancée : puissance qui monte jusqu'à 1 s, rien sous 0,25 s");
		check(com.mcextended.client.ThrownWeaponRenderer.spins(new ItemStack(Items.DIAMOND_SWORD))
				&& !com.mcextended.client.ThrownWeaponRenderer.spins(new ItemStack(Items.IRON_SPEAR)),
				"Lancée : la lance vole droit, l'épée tourne");
		LivingEntity[] golem = new LivingEntity[1];
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			golem[0] = golemInFront(mc, 12);
			ItemStack spear = new ItemStack(Items.IRON_SPEAR);
			spear.enchant(holder(mc, ModEnchantments.THROWING), 1);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, spear);
		});
		context.waitTicks(5);
		// Sans s'accroupir : la lance garde son utilisation normale (pas de lancer).
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(3);
		check(server.computeOnServer(mc -> thrownWeapons(mc).isEmpty() && !player(mc).getMainHandItem().isEmpty()),
				"Lancée : debout, le clic droit ne lance pas");
		// Accroupi, charge trop courte (2 ticks) : rien ne part.
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(2);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(3);
		check(server.computeOnServer(mc -> thrownWeapons(mc).isEmpty() && !player(mc).getMainHandItem().isEmpty()),
				"Lancée : une charge de moins de 0,25 s ne lance rien");
		// Charge de 8 ticks : lancer faible.
		double weak = chargedThrow(context, server, 8);
		server.runOnServer(mc -> {
			thrownWeapons(mc).forEach(com.mcextended.enchant.ThrownWeapon::giveBack);
			player(mc).getCooldowns().removeCooldown(player(mc).getCooldowns().getCooldownGroup(player(mc).getMainHandItem()));
		});
		context.waitTicks(15);
		double strong = chargedThrow(context, server, 25);
		context.getInput().releaseKey(options -> options.keyShift);
		check(Math.abs(strong - Throwing.SPEED) < 0.2 && weak < strong * 0.6,
				"Lancée : la puissance monte avec la charge, " + weak + " puis " + strong);
		context.waitTicks(20);
		server.runOnServer(mc -> {
			check(golem[0].getHealth() < golem[0].getMaxHealth(), "Lancée : le lancer chargé doit toucher la cible");
			thrownWeapons(mc).forEach(com.mcextended.enchant.ThrownWeapon::giveBack);
			golem[0].discard();
			player(mc).getInventory().clearContent();
			LOGGER.info("[mcextended-test] Lancée chargée OK : vitesse {} (0,4 s) puis {} (1,25 s)", weak, strong);
		});
	}

	/** Maintient le clic droit {@code ticks} ticks (déjà accroupi) et renvoie la vitesse de l'arme lancée. */
	private static double chargedThrow(ClientGameTestContext context, TestServerContext server, int ticks) {
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(3);
		check(server.computeOnServer(mc -> player(mc).isUsingItem() && Throwing.isCharging(player(mc))),
				"Lancée : la charge doit avoir commencé (comme un arc)");
		check(context.computeOnClient(mc -> mc.player.isUsingItem() && Throwing.showsThrowPose(mc.player, mc.player.getMainHandItem())),
				"Lancée : pose de lancer (trident) pendant la charge");
		context.waitTicks(ticks - 3);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(2);
		return server.computeOnServer(mc -> {
			List<com.mcextended.enchant.ThrownWeapon> weapons = thrownWeapons(mc);
			check(weapons.size() == 1, "Lancée : une arme doit partir au relâchement, trouvé " + weapons.size()
					+ " (en main : " + player(mc).getMainHandItem() + ", utilise : " + player(mc).isUsingItem()
					+ ", accroupi : " + player(mc).isShiftKeyDown() + ")");
			return weapons.getFirst().getDeltaMovement().length();
		});
	}

	private void testThrowing(ClientGameTestContext context, TestServerContext server) {
		LivingEntity[] golem = new LivingEntity[1];
		// Lancée I : dégâts d'un coup normal, pas d'enchantement de l'arme, l'arme reste au sol.
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			golem[0] = golemInFront(mc, 5);
			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			sword.enchant(holder(mc, ModEnchantments.THROWING), 1);
			sword.enchant(holder(mc, ModEnchantments.FROST_ASPECT), 2);
			player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		});
		// Le jeu applique les dégâts de l'arme tenue au tick suivant.
		context.waitTicks(2);
		server.runOnServer(mc -> {
			player(mc).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, golem[0].getBoundingBox().getCenter());
			check(com.mcextended.enchant.Throwing.throwWeapon(player(mc)) != null, "Lancée : l'arme doit partir");
			check(player(mc).getMainHandItem().isEmpty(), "Lancée : l'arme quitte la main");
		});
		context.waitTicks(30);
		server.runOnServer(mc -> {
			float lost = golem[0].getMaxHealth() - golem[0].getHealth();
			check(Math.abs(lost - 7.0F) < 0.01F, "Lancée I : 7 dégâts (épée en diamant) attendus, trouvé " + lost);
			check(!golem[0].hasEffect(MobEffects.SLOWNESS), "Lancée I : les enchantements de l'arme ne s'appliquent pas");
			List<com.mcextended.enchant.ThrownWeapon> weapons = thrownWeapons(mc);
			check(weapons.size() == 1, "Lancée I : l'arme doit rester au sol, trouvé " + weapons.size());
			check(weapons.getFirst().getItem().getDamageValue() == 3, "Lancée : 3 de durabilité par lancer, trouvé "
					+ weapons.getFirst().getItem().getDamageValue());
			// Le lanceur va la ramasser.
			Vec3 at = weapons.getFirst().position();
			player(mc).teleportTo(level(mc), at.x, at.y, at.z, Set.of(), 180.0F, 0.0F, true);
		});
		context.waitTicks(20);
		server.runOnServer(mc -> {
			check(thrownWeapons(mc).isEmpty() && player(mc).getInventory().countItem(Items.DIAMOND_SWORD) == 1,
					"Lancée I : le lanceur ramasse son arme");
			golem[0].discard();
			// Lancée II : Tranchant et Aura de glace s'appliquent.
			player(mc).getInventory().clearContent();
			golem[0] = golemInFront(mc, 5);
			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			sword.enchant(holder(mc, ModEnchantments.THROWING), 2);
			sword.enchant(holder(mc, ModEnchantments.FROST_ASPECT), 2);
			sword.enchant(holder(mc, Enchantments.SHARPNESS), 1);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, sword);
		});
		context.waitTicks(2);
		server.runOnServer(mc -> {
			player(mc).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, golem[0].getBoundingBox().getCenter());
			com.mcextended.enchant.Throwing.throwWeapon(player(mc));
		});
		context.waitTicks(30);
		server.runOnServer(mc -> {
			float lost = golem[0].getMaxHealth() - golem[0].getHealth();
			check(Math.abs(lost - 8.0F) < 0.01F, "Lancée II : 7 + 1 (Tranchant I) attendus, trouvé " + lost);
			check(golem[0].hasEffect(MobEffects.SLOWNESS) && golem[0].getTicksFrozen() > 0,
					"Lancée II : Aura de glace doit s'appliquer à la cible");
			// Jamais perdue dans le vide : elle revient dans l'inventaire.
			com.mcextended.enchant.ThrownWeapon weapon = thrownWeapons(mc).getFirst();
			weapon.setPos(weapon.getX(), level(mc).getMinY() - 100, weapon.getZ());
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			check(thrownWeapons(mc).isEmpty() && player(mc).getInventory().countItem(Items.DIAMOND_SWORD) == 1,
					"Lancée : une arme tombée dans le vide revient au lanceur");
			player(mc).getInventory().clearContent();
			// Jamais perdue dans la lave non plus.
			ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
			axe.enchant(holder(mc, ModEnchantments.THROWING), 1);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, axe);
			player(mc).getCooldowns().removeCooldown(player(mc).getCooldowns().getCooldownGroup(axe));
			com.mcextended.enchant.ThrownWeapon thrown = com.mcextended.enchant.Throwing.throwWeapon(player(mc));
			BlockPos lava = player(mc).blockPosition().east(3);
			level(mc).setBlockAndUpdate(lava, Blocks.LAVA.defaultBlockState());
			thrown.setDeltaMovement(Vec3.ZERO);
			thrown.setPos(lava.getX() + 0.5, lava.getY() + 0.3, lava.getZ() + 0.5);
		});
		context.waitTicks(10);
		server.runOnServer(mc -> {
			check(thrownWeapons(mc).isEmpty() && player(mc).getInventory().countItem(Items.DIAMOND_AXE) == 1,
					"Lancée : une arme tombée dans la lave revient au lanceur");
			level(mc).setBlockAndUpdate(player(mc).blockPosition().east(3), Blocks.AIR.defaultBlockState());
			golem[0].discard();
			// Lancée III : l'arme revient seule.
			player(mc).getInventory().clearContent();
			golem[0] = golemInFront(mc, 5);
			ItemStack sword = new ItemStack(Items.IRON_SWORD);
			sword.enchant(holder(mc, ModEnchantments.THROWING), 3);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, sword);
		});
		context.waitTicks(2);
		server.runOnServer(mc -> {
			player(mc).lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, golem[0].getBoundingBox().getCenter());
			com.mcextended.enchant.Throwing.throwWeapon(player(mc));
		});
		int[] waited = {0};
		for (; waited[0] < 100 && !server.computeOnServer(mc -> player(mc).getInventory().countItem(Items.IRON_SWORD) == 1); waited[0] += 5) {
			context.waitTicks(5);
		}
		server.runOnServer(mc -> {
			check(golem[0].getHealth() < golem[0].getMaxHealth(), "Lancée III : la cible doit être touchée");
			check(player(mc).getInventory().countItem(Items.IRON_SWORD) == 1 && thrownWeapons(mc).isEmpty(),
					"Lancée III : l'arme doit revenir au lanceur");
			golem[0].discard();
			player(mc).getInventory().clearContent();
			LOGGER.info("[mcextended-test] Lancée OK (retour en {} ticks)", waited[0]);
		});
	}

	private void testFrostbite(ClientGameTestContext context, TestServerContext server) {
		LivingEntity[] golem = new LivingEntity[1];
		server.runOnServer(mc -> {
			golem[0] = golemInFront(mc, 6);
			ItemStack bow = new ItemStack(Items.BOW);
			bow.enchant(holder(mc, ModEnchantments.FROSTBITE), 2);
			Arrow arrow = new Arrow(level(mc), player(mc), new ItemStack(Items.ARROW), bow);
			Vec3 target = golem[0].getBoundingBox().getCenter();
			arrow.setPos(target.x, target.y, target.z + 2);
			arrow.shoot(0, 0.02, -1, 2.0F, 0.0F);
			level(mc).addFreshEntity(arrow);
		});
		context.waitTicks(10);
		server.runOnServer(mc -> {
			MobEffectInstance slowness = golem[0].getEffect(MobEffects.SLOWNESS);
			check(slowness != null && slowness.getAmplifier() == 1 && slowness.getDuration() > 100 && slowness.getDuration() <= 120,
					"Givre II : ralentissement de 6 s attendu, trouvé " + slowness);
			check(golem[0].isFullyFrozen(), "Givre : la cible doit geler (" + golem[0].getTicksFrozen() + ")");
			golem[0].discard();
			LOGGER.info("[mcextended-test] Givre OK");
		});
	}

	private void testGourmet(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			int[] expected = {5, 6, 7, 8};
			for (int level = 0; level <= 3; level++) {
				ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
				if (level > 0) {
					helmet.enchant(holder(mc, ModEnchantments.GOURMET), level);
				}
				player.setItemSlot(EquipmentSlot.HEAD, helmet);
				player.getFoodData().setFoodLevel(0);
				player.getFoodData().setSaturation(0.0F);
				new ItemStack(Items.BREAD).finishUsingItem(level(mc), player);
				int food = player.getFoodData().getFoodLevel();
				float saturation = player.getFoodData().getSaturationLevel();
				check(food == expected[level], "Gourmet " + level + " : pain = " + expected[level] + " de faim attendus, trouvé " + food);
				// Pain : 6 de saturation, plafonnée par la faim.
				float wanted = Math.min(6.0F * (1.0F + 0.2F * level), food);
				check(Math.abs(saturation - wanted) < 0.01F, "Gourmet " + level + " : saturation " + wanted + " attendue, trouvé " + saturation);
			}
			player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			player.getFoodData().setFoodLevel(20);
			LOGGER.info("[mcextended-test] Gourmet OK");
		});
	}

	private void testPhotosynthesis(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("weather clear");
		server.runCommand("time set noon");
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			toSurface(mc);
			ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
			pickaxe.enchant(holder(mc, ModEnchantments.PHOTOSYNTHESIS), 1);
			pickaxe.setDamageValue(100);
			player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
			ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
			boots.enchant(holder(mc, ModEnchantments.PHOTOSYNTHESIS), 1);
			boots.setDamageValue(50);
			player.setItemSlot(EquipmentSlot.FEET, boots);
			ItemStack stored = pickaxe.copy();
			player.getInventory().setItem(20, stored);
			check(com.mcextended.enchant.Photosynthesis.inSunlight(player), "Photosynthèse : le joueur doit être au soleil");
		});
		context.waitTicks(41);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			int hand = player.getMainHandItem().getDamageValue();
			int feet = player.getItemBySlot(EquipmentSlot.FEET).getDamageValue();
			check(hand >= 97 && hand <= 98 && feet >= 47 && feet <= 48,
					"Photosynthèse : 1 point par seconde, trouvé " + hand + " et " + feet);
			check(player.getInventory().getItem(20).getDamageValue() == 100, "Photosynthèse : rien dans le sac");
		});
		server.runCommand("time set midnight");
		context.waitTicks(3);
		server.runOnServer(mc -> check(!com.mcextended.enchant.Photosynthesis.inSunlight(player(mc)), "Photosynthèse : rien la nuit"));
		server.runCommand("time set noon");
		context.waitTicks(3);
		server.runOnServer(mc -> {
			// Sous un toit : rien.
			ServerPlayer player = player(mc);
			check(com.mcextended.enchant.Photosynthesis.inSunlight(player), "Photosynthèse : de nouveau au soleil à midi");
			level(mc).setBlockAndUpdate(BlockPos.containing(player.getEyePosition()).above(2), Blocks.STONE.defaultBlockState());
		});
		// La lumière du ciel est recalculée un peu après.
		context.waitTicks(10);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(!com.mcextended.enchant.Photosynthesis.inSunlight(player), "Photosynthèse : rien sous un toit");
			level(mc).setBlockAndUpdate(BlockPos.containing(player.getEyePosition()).above(2), Blocks.AIR.defaultBlockState());
		});
		// Élytres : réparées au sol, pas pendant le vol plané.
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			ItemStack elytra = new ItemStack(Items.ELYTRA);
			elytra.enchant(holder(mc, ModEnchantments.PHOTOSYNTHESIS), 1);
			elytra.setDamageValue(100);
			player.setItemSlot(EquipmentSlot.CHEST, elytra);
			check(com.mcextended.enchant.Photosynthesis.repair(player) == 1 && elytra.getDamageValue() == 99,
					"Photosynthèse : élytres réparées hors du vol");
			player.startFallFlying();
			check(player.isFallFlying(), "Photosynthèse : le joueur doit planer pour le test");
			check(com.mcextended.enchant.Photosynthesis.repair(player) == 0 && elytra.getDamageValue() == 99,
					"Photosynthèse : pas de réparation des élytres en vol plané");
			player.stopFallFlying();
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		});
		server.runCommand("weather rain");
		context.waitTicks(60);
		server.runOnServer(mc -> check(!com.mcextended.enchant.Photosynthesis.inSunlight(player(mc)), "Photosynthèse : rien sous la pluie"));
		server.runCommand("weather clear");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			LOGGER.info("[mcextended-test] Photosynthèse OK");
		});
	}

	private void testMonolith(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack helmet = new ItemStack(Items.LEATHER_HELMET);
			helmet.enchant(holder(mc, ModEnchantments.MONOLITH), 3);
			player.setItemSlot(EquipmentSlot.HEAD, helmet);
			player.setShiftKeyDown(true);
			check(Math.abs(com.mcextended.enchant.Monolith.reduction(player) - 0.45F) < 0.001F, "Monolithe III : 45 %");
			float one = fall(mc, 10.0F);
			ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
			boots.enchant(holder(mc, ModEnchantments.MONOLITH), 3);
			player.setItemSlot(EquipmentSlot.FEET, boots);
			check(Math.abs(com.mcextended.enchant.Monolith.reduction(player) - 0.6F) < 0.001F, "Monolithe : plafond de 60 %");
			float two = fall(mc, 10.0F);
			player.setShiftKeyDown(false);
			check(com.mcextended.enchant.Monolith.reduction(player) == 0.0F, "Monolithe : seulement accroupi");
			float standing = fall(mc, 10.0F);
			check(Math.abs(one - 5.5F) < 0.01F && Math.abs(two - 4.0F) < 0.01F && Math.abs(standing - 10.0F) < 0.01F,
					"Monolithe : 5,5 puis 4 puis 10 dégâts attendus, trouvé " + one + ", " + two + ", " + standing);
			player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			player.setHealth(20.0F);
			LOGGER.info("[mcextended-test] Monolithe OK");
		});
	}

	/** Pose le joueur au sol, à l'air libre, à l'arrêt. */
	private static void toSurface(MinecraftServer mc) {
		ServerPlayer player = player(mc);
		int top = level(mc).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ());
		player.teleportTo(level(mc), player.getX(), top, player.getZ(), Set.of(), 180.0F, 0.0F, true);
		player.resetFallDistance();
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
	}

	/** Dégâts de chute (l'armure n'y fait rien) : renvoie la vie perdue. */
	private static float fall(MinecraftServer mc, float amount) {
		ServerPlayer player = player(mc);
		player.setHealth(20.0F);
		player.invulnerableTime = 0;
		player.hurtServer(level(mc), level(mc).damageSources().fall(), amount);
		return 20.0F - player.getHealth();
	}

	private void testCurses(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack fragile = new ItemStack(Items.DIAMOND_PICKAXE);
			fragile.enchant(holder(mc, ModEnchantments.FRAGILITY), 1);
			fragile.hurtAndBreak(1, level(mc), player, item -> { });
			fragile.hurtAndBreak(3, level(mc), player, item -> { });
			check(fragile.getDamageValue() == 8, "Malédiction de fragilité : usure doublée (8 attendus), trouvé " + fragile.getDamageValue());

			// 1 chance sur 100 : sur 40 pioches, il faut en moyenne une centaine d'utilisations avant la casse.
			int total = 0;
			for (int item = 0; item < 40; item++) {
				ItemStack unstable = new ItemStack(Items.DIAMOND_PICKAXE);
				unstable.enchant(holder(mc, ModEnchantments.INSTABILITY), 1);
				int uses = 0;
				while (!unstable.isEmpty() && uses < 5000) {
					check(unstable.getDamageValue() == 0, "Malédiction d'instabilité : jamais d'usure");
					unstable.hurtAndBreak(1, level(mc), player, broken -> { });
					uses++;
				}
				check(unstable.isEmpty(), "Malédiction d'instabilité : l'objet doit finir par casser d'un coup");
				total += uses;
			}
			int uses = total / 40;
			check(uses > 40 && uses < 250, "Malédiction d'instabilité : environ 100 utilisations en moyenne, trouvé " + uses);
			LOGGER.info("[mcextended-test] Malédictions OK (instabilité : cassé après {} utilisations en moyenne)", uses);
		});
	}

	private void testPremonition(ClientGameTestContext context, TestServerContext server) {
		LivingEntity[] golem = new LivingEntity[1];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			golem[0] = golemInFront(mc, 8);
			ItemStack crossbow = new ItemStack(Items.CROSSBOW);
			crossbow.enchant(holder(mc, ModEnchantments.PREMONITION), 1);
			crossbow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
					net.minecraft.world.item.component.ChargedProjectiles.of(new ItemStack(Items.ARROW)));
			player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
		});
		context.waitTicks(10);
		int golemId = server.computeOnServer(mc -> golem[0].getId());
		check(context.computeOnClient(mc -> {
			Entity target = com.mcextended.client.PremonitionClient.predictTarget(mc.player);
			return target != null && target.getId() == golemId && com.mcextended.client.PremonitionClient.isTarget(target);
		}), "Prémonition : l'arbalète chargée doit viser le golem");
		check(context.computeOnClient(mc -> {
			Entity target = mc.level.getEntity(golemId);
			var state = mc.getEntityRenderDispatcher().getRenderer(target).createRenderState(target, 1.0F);
			return state.outlineColor == com.mcextended.client.PremonitionClient.OUTLINE_COLOR;
		}), "Prémonition : contour rouge sur la cible");
		// Sans l'enchantement : rien.
		server.runOnServer(mc -> {
			ItemStack crossbow = new ItemStack(Items.CROSSBOW);
			crossbow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
					net.minecraft.world.item.component.ChargedProjectiles.of(new ItemStack(Items.ARROW)));
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, crossbow);
		});
		context.waitTicks(5);
		check(context.computeOnClient(mc -> com.mcextended.client.PremonitionClient.predictTarget(mc.player) == null),
				"Prémonition : rien sans l'enchantement");
		// Arc bandé.
		server.runOnServer(mc -> {
			ItemStack bow = new ItemStack(Items.BOW);
			bow.enchant(holder(mc, ModEnchantments.PREMONITION), 1);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, bow);
			player(mc).getInventory().add(new ItemStack(Items.ARROW, 4));
		});
		context.waitTicks(5);
		check(context.computeOnClient(mc -> com.mcextended.client.PremonitionClient.predictTarget(mc.player) == null),
				"Prémonition : rien tant que l'arc n'est pas bandé");
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(20);
		boolean aimed = context.computeOnClient(mc -> {
			Entity target = com.mcextended.client.PremonitionClient.predictTarget(mc.player);
			return target != null && target.getId() == golemId;
		});
		context.getInput().releaseKey(options -> options.keyUse);
		check(aimed, "Prémonition : l'arc bandé doit viser le golem");
		// En regardant ailleurs : rien.
		server.runOnServer(mc -> {
			ItemStack crossbow = new ItemStack(Items.CROSSBOW);
			crossbow.enchant(holder(mc, ModEnchantments.PREMONITION), 1);
			crossbow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
					net.minecraft.world.item.component.ChargedProjectiles.of(new ItemStack(Items.ARROW)));
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, crossbow);
			player(mc).teleportTo(level(mc), player(mc).getX(), player(mc).getY(), player(mc).getZ(), Set.of(), 0.0F, 0.0F, true);
		});
		context.waitTicks(5);
		check(context.computeOnClient(mc -> com.mcextended.client.PremonitionClient.predictTarget(mc.player) == null),
				"Prémonition : rien quand on vise ailleurs");
		server.runOnServer(mc -> {
			golem[0].discard();
			player(mc).getInventory().clearContent();
			level(mc).getEntitiesOfClass(Arrow.class, player(mc).getBoundingBox().inflate(30)).forEach(Entity::discard);
			LOGGER.info("[mcextended-test] Prémonition OK");
		});
	}

	private void testAirAffinityAndHotAirFlames(ClientGameTestContext context, TestServerContext server) {
		check(Math.abs(com.mcextended.enchant.AirAffinity.extraKept(1) - 0.01 * 0.1 / 1.1) < 1e-9, "Affinité aérienne : calcul du freinage");
		double plain = glideSpeed(context, server, 0);
		double boosted = glideSpeed(context, server, 3);
		check(boosted > plain * 1.03, "Affinité aérienne III : vol plus rapide, " + plain + " contre " + boosted);
		LOGGER.info("[mcextended-test] Affinité aérienne OK : {} -> {}", plain, boosted);
		// Air chaud (le joueur plane encore) : son de blaze et traînée de flammes.
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().releaseKey(options -> options.keyShift);
		server.runOnServer(mc -> {
			check(com.mcextended.enchant.HotAir.trailTicks(player(mc)) > 0, "Air chaud : traînée de flammes attendue");
			ServerPlayer player = player(mc);
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			toSurface(mc);
			player.setDeltaMovement(Vec3.ZERO);
			player.hurtMarked = true;
			player.setHealth(20.0F);
		});
		context.waitTicks(10);
		LOGGER.info("[mcextended-test] Air chaud : son et flammes OK");
		LOGGER.info("[mcextended-test] LOT 5 : TOUS LES TESTS SONT PASSÉS");
	}

	/** Vitesse horizontale après 4 s de vol plané, avec des élytres Affinité aérienne {@code level} (et Air chaud I). */
	private static double glideSpeed(ClientGameTestContext context, TestServerContext server, int level) {
		// Chaque vol part de l'arrêt : d'abord au sol, sans élytres.
		server.runOnServer(mc -> {
			player(mc).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			toSurface(mc);
		});
		context.waitTicks(15);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack elytra = new ItemStack(Items.ELYTRA);
			if (level > 0) {
				elytra.enchant(holder(mc, ModEnchantments.AIR_AFFINITY), level);
			}
			elytra.enchant(holder(mc, ModEnchantments.HOT_AIR), 1);
			player.setAttached(Cooldowns.HOT_AIR.readyAt(), 0L);
			player.setItemSlot(EquipmentSlot.CHEST, elytra);
			player.setDeltaMovement(Vec3.ZERO);
			player.teleportTo(level(mc), player.getX(), 250.0, player.getZ(), Set.of(), 180.0F, 15.0F, true);
			player.hurtMarked = true;
		});
		context.waitTicks(8);
		context.runOnClient(mc -> {
			mc.player.setXRot(15.0F);
			mc.player.setYRot(180.0F);
			if (mc.player.tryToStartFallFlying()) {
				mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
						net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
			}
		});
		context.waitTicks(80);
		check(context.computeOnClient(mc -> mc.player.isFallFlying()), "Affinité aérienne : le joueur doit planer");
		return context.computeOnClient(mc -> mc.player.getDeltaMovement().horizontalDistance());
	}

	// ---------------------------------------------------------------- Lot 6 (0.18.0)

	/** Les tests du lot 6 (0.18.0) : lancés seuls avec {@code gradlew runClientGameTest -PonlyNew}. */
	private void testLot6(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		testLot6Rules(server);
		testThrownWeaponRender(context, server);
		testTreasureFishing(server);
		testSoftLanding(server);
		testCollector(context, server);
		testGluttony(context, server);
		testAbsorption(context, server);
		testUnnatural(context, server);
		LOGGER.info("[mcextended-test] LOT 6 : TOUS LES TESTS SONT PASSÉS");
	}

	/** 0.18.1 : l'arme lancée est dessinée une seule fois, pointe dans le sens du vol, de face pour la caméra. */
	private void testThrownWeaponRender(ClientGameTestContext context, TestServerContext server) {
		org.joml.Vector3f north = com.mcextended.client.ThrownWeaponRenderer.forward(180.0F, 0.0F);
		check(north.distance(0.0F, 0.0F, -1.0F) < 1.0E-4F, "Lancée : direction du vol vers le nord, trouvé " + north);
		org.joml.Vector3f up = com.mcextended.client.ThrownWeaponRenderer.forward(0.0F, 90.0F);
		check(up.distance(0.0F, 1.0F, 0.0F) < 1.0E-4F, "Lancée : direction du vol vers le haut, trouvé " + up);
		for (org.joml.Vector3f camera : List.of(new org.joml.Vector3f(5, 1, 2), new org.joml.Vector3f(0, 8, -3),
				new org.joml.Vector3f(-4, -2, 0), new org.joml.Vector3f(0, 0, -6))) {
			org.joml.Quaternionf rotation = com.mcextended.client.ThrownWeaponRenderer.facing(north, camera);
			org.joml.Vector3f tip = rotation.transform(new org.joml.Vector3f(1, 0, 0));
			org.joml.Vector3f face = rotation.transform(new org.joml.Vector3f(0, 0, 1));
			check(tip.distance(north) < 1.0E-4F, "Lancée : la pointe suit le vol (" + tip + ")");
			check(Math.abs(face.dot(north)) < 1.0E-4F && face.dot(camera) >= -1.0E-4F,
					"Lancée : l'arme doit être de face pour la caméra " + camera + " (face " + face + ")");
		}
		// Une épée et une lance lancées sous les yeux du joueur : le rendu doit tourner sans erreur.
		server.runOnServer(mc -> {
			toSurface(mc);
			for (net.minecraft.world.item.Item item : List.of(Items.DIAMOND_SWORD, Items.IRON_SPEAR)) {
				com.mcextended.enchant.ThrownWeapon thrown = new com.mcextended.enchant.ThrownWeapon(level(mc), player(mc), new ItemStack(item), 5.0F);
				thrown.setPos(player(mc).getX() + (item == Items.IRON_SPEAR ? 1.5 : -1.5), player(mc).getEyeY(), player(mc).getZ() - 4);
				thrown.shoot(0, 0.3, -1, 0.3F, 0.0F);
				level(mc).addFreshEntity(thrown);
			}
		});
		context.waitTicks(30);
		server.runOnServer(mc -> thrownWeapons(mc).forEach(com.mcextended.enchant.ThrownWeapon::giveBack));
		context.waitTicks(2);
		server.runOnServer(mc -> player(mc).getInventory().clearContent());
		LOGGER.info("[mcextended-test] Lancée : rendu unique, pointe en avant, de face pour la caméra OK");
	}

	private void testLot6Rules(TestServerContext server) {
		server.runOnServer(mc -> {
			for (ResourceKey<Enchantment> key : List.of(ModEnchantments.TREASURE_FISHING, ModEnchantments.SOFT_LANDING,
					ModEnchantments.COLLECTOR, ModEnchantments.GLUTTONY, ModEnchantments.ABSORPTION, ModEnchantments.UNNATURAL)) {
				Holder<Enchantment> added = holder(mc, key);
				check(added.is(ModEnchantments.RUBY_TABLE) && added.is(EnchantmentTags.ON_RANDOM_LOOT) && added.is(EnchantmentTags.TRADEABLE)
						&& added.is(EnchantmentTags.ON_TRADED_EQUIPMENT) && !added.is(EnchantmentTags.IN_ENCHANTING_TABLE)
						&& !added.is(EnchantmentTags.CURSE), key.identifier() + " : table en rubis, butin et commerce");
			}
			forbid(mc, ModEnchantments.TREASURE_FISHING, Enchantments.LUCK_OF_THE_SEA);
			forbid(mc, ModEnchantments.SOFT_LANDING, ModEnchantments.AIR_AFFINITY);
			forbid(mc, ModEnchantments.COLLECTOR, ModEnchantments.THROWING);
			forbid(mc, ModEnchantments.GLUTTONY, Enchantments.MENDING, ModEnchantments.ABSORPTION);
			forbid(mc, ModEnchantments.ABSORPTION, Enchantments.BLAST_PROTECTION, ModEnchantments.SECOND_WIND, ModEnchantments.GLUTTONY);
			forbid(mc, ModEnchantments.UNNATURAL, Enchantments.MULTISHOT);
			check(Enchantment.areCompatible(holder(mc, ModEnchantments.UNNATURAL), holder(mc, ModEnchantments.PREMONITION)),
					"Contre nature reste compatible avec Prémonition");
			Enchantment collector = holder(mc, ModEnchantments.COLLECTOR).value();
			for (net.minecraft.world.item.Item item : List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.BOW, Items.CROSSBOW,
					Items.TRIDENT, Items.IRON_SPEAR)) {
				check(collector.isSupportedItem(new ItemStack(item)), "Collectionneur sur " + item);
			}
			check(!collector.isSupportedItem(new ItemStack(Items.DIAMOND_PICKAXE)), "Collectionneur : pas sur la pioche");
			Enchantment unnatural = holder(mc, ModEnchantments.UNNATURAL).value();
			check(unnatural.isSupportedItem(new ItemStack(Items.BOW)) && !unnatural.isSupportedItem(new ItemStack(Items.CROSSBOW)),
					"Contre nature : arc seulement");
			check(holder(mc, ModEnchantments.TREASURE_FISHING).value().isSupportedItem(new ItemStack(Items.FISHING_ROD)),
					"Pêche au trésor : canne à pêche");
			LOGGER.info("[mcextended-test] Lot 6 : obtention et incompatibilités OK");
		});
	}

	private void testTreasureFishing(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			player.getInventory().clearContent();
			int[] found = new int[2];
			for (int enchanted = 0; enchanted < 2; enchanted++) {
				ItemStack rod = new ItemStack(Items.FISHING_ROD);
				rod.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE, 100000);
				if (enchanted == 1) {
					rod.enchant(holder(mc, ModEnchantments.TREASURE_FISHING), 3);
				}
				player.setItemInHand(InteractionHand.MAIN_HAND, rod);
				net.minecraft.world.entity.projectile.FishingHook hook = new net.minecraft.world.entity.projectile.FishingHook(player, level, 0, 0);
				var table = mc.reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.FISHING);
				for (int i = 0; i < 400; i++) {
					var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
							.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, player.position())
							.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, rod)
							.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, hook)
							.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.FISHING);
					for (ItemStack drop : table.getRandomItems(params)) {
						if (drop.is(com.mcextended.ruby.RubyContent.RUBY) || drop.is(Items.ECHO_SHARD)) {
							found[enchanted]++;
						}
					}
				}
				if (enchanted == 1) {
					int treasures = rod.getDamageValue() / com.mcextended.enchant.TreasureFishing.EXTRA_DURABILITY;
					check(rod.getDamageValue() % 5 == 0 && treasures >= 30 && treasures <= 100,
							"Pêche au trésor III : environ 15 % de trésors (60 sur 400), trouvé " + treasures);
					check(found[1] > 0 && found[1] <= treasures, "Pêche au trésor : rubis et éclats d'écho parmi les trésors");
					LOGGER.info("[mcextended-test] Pêche au trésor OK : {} trésors sur 400 (dont {} rubis ou éclats)", treasures, found[1]);
				}
				hook.discard();
			}
			check(found[0] == 0, "Pêche au trésor : rien sans l'enchantement");
			player.getInventory().clearContent();
		});
	}

	private void testSoftLanding(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack elytra = new ItemStack(Items.ELYTRA);
			elytra.enchant(holder(mc, ModEnchantments.SOFT_LANDING), 2);
			player.setItemSlot(EquipmentSlot.CHEST, elytra);
			float wall = damage(mc, level(mc).damageSources().flyIntoWall(), 10.0F);
			float fall = damage(mc, level(mc).damageSources().fall(), 10.0F);
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
			float plain = damage(mc, level(mc).damageSources().flyIntoWall(), 10.0F);
			check(Math.abs(wall - 5.0F) < 0.01F && Math.abs(fall - 10.0F) < 0.01F && Math.abs(plain - 10.0F) < 0.01F,
					"Atterrissage en douceur II : choc 5 au lieu de 10, chute inchangée ; trouvé " + wall + ", " + fall + ", " + plain);
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			player.setHealth(20.0F);
			LOGGER.info("[mcextended-test] Atterrissage en douceur OK");
		});
	}

	/** Vie perdue par le joueur (mis à 20 PV) pour ces dégâts. */
	private static float damage(MinecraftServer mc, net.minecraft.world.damagesource.DamageSource source, float amount) {
		ServerPlayer player = player(mc);
		player.setHealth(20.0F);
		player.invulnerableTime = 0;
		player.hurtServer(level(mc), source, amount);
		return 20.0F - player.getHealth();
	}

	private void testCollector(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			toSurface(mc);
			player.getInventory().clearContent();
			player.setExperiencePoints(0);
			player.setExperienceLevels(0);
			hold(mc, Items.DIAMOND_SWORD, ModEnchantments.COLLECTOR, 1);
			LivingEntity cow = spawn(mc, EntityType.COW);
			cow.hurtServer(level, level.damageSources().playerAttack(player), 100.0F);
			check(!cow.isAlive(), "Collectionneur : la vache doit mourir");
			check(player.getInventory().countItem(Items.BEEF) >= 1, "Collectionneur : le bœuf doit être dans l'inventaire");
			check(level.getEntitiesOfClass(ItemEntity.class, cow.getBoundingBox().inflate(3)).isEmpty(), "Collectionneur : rien au sol");
			check(level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, cow.getBoundingBox().inflate(3)).isEmpty()
					&& player.totalExperience > 0, "Collectionneur : l'expérience arrive directement (" + player.totalExperience + ")");

			// Inventaire plein : le butin tombe au sol.
			for (int slot = 1; slot < 36; slot++) {
				player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
			}
			LivingEntity full = spawn(mc, EntityType.COW);
			full.hurtServer(level, level.damageSources().playerAttack(player), 100.0F);
			check(!level.getEntitiesOfClass(ItemEntity.class, full.getBoundingBox().inflate(3), item -> item.getItem().is(Items.BEEF)).isEmpty(),
					"Collectionneur : ce qui ne rentre pas tombe au sol");
			level.getEntitiesOfClass(ItemEntity.class, full.getBoundingBox().inflate(4)).forEach(Entity::discard);
			level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, full.getBoundingBox().inflate(4)).forEach(Entity::discard);
			player.getInventory().clearContent();

			// Sans l'enchantement : butin au sol, comme d'habitude.
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
			LivingEntity plain = spawn(mc, EntityType.COW);
			plain.hurtServer(level, level.damageSources().playerAttack(player), 100.0F);
			check(player.getInventory().countItem(Items.BEEF) == 0
					&& !level.getEntitiesOfClass(ItemEntity.class, plain.getBoundingBox().inflate(3)).isEmpty(),
					"Collectionneur : sans l'enchantement, le butin reste au sol");
			level.getEntitiesOfClass(ItemEntity.class, plain.getBoundingBox().inflate(4)).forEach(Entity::discard);
			level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, plain.getBoundingBox().inflate(4)).forEach(Entity::discard);
		});
		// À l'arc : la flèche tue, le butin arrive aussi dans l'inventaire.
		LivingEntity[] cow = new LivingEntity[1];
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			cow[0] = spawn(mc, EntityType.COW);
			((Mob) cow[0]).setNoAi(true);
			cow[0].setHealth(1.0F);
			ItemStack bow = new ItemStack(Items.BOW);
			bow.enchant(holder(mc, ModEnchantments.COLLECTOR), 1);
			Arrow arrow = new Arrow(level(mc), player(mc), new ItemStack(Items.ARROW), bow);
			Vec3 target = cow[0].getBoundingBox().getCenter();
			arrow.setPos(target.x, target.y + 0.3, target.z + 2);
			arrow.shoot(0, -0.1, -1, 2.0F, 0.0F);
			level(mc).addFreshEntity(arrow);
		});
		context.waitTicks(10);
		server.runOnServer(mc -> {
			check(!cow[0].isAlive() && player(mc).getInventory().countItem(Items.BEEF) >= 1, "Collectionneur à l'arc : bœuf dans l'inventaire");
			player(mc).getInventory().clearContent();
			level(mc).getEntitiesOfClass(Arrow.class, player(mc).getBoundingBox().inflate(10)).forEach(Entity::discard);
			LOGGER.info("[mcextended-test] Collectionneur OK");
		});
	}

	private void testGluttony(ClientGameTestContext context, TestServerContext server) {
		int[] xpBefore = new int[1];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			// Pas de régénération naturelle pendant le test.
			player.getFoodData().setFoodLevel(10);
			player.getFoodData().setSaturation(0.0F);
			xpBefore[0] = player.totalExperience;
			ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
			chest.enchant(holder(mc, ModEnchantments.GLUTTONY), 2);
			player.setItemSlot(EquipmentSlot.CHEST, chest);
			player.setHealth(10.0F);
			player.takeXpDelay = 0;
			level(mc).addFreshEntity(new net.minecraft.world.entity.ExperienceOrb(level(mc), player.getX(), player.getY() + 0.5, player.getZ(), 3));
		});
		context.waitTicks(15);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			int gained = player.totalExperience - xpBefore[0];
			check(Math.abs(player.getHealth() - 13.0F) < 0.01F && gained == 0,
					"Gourmandise II : 3 points d'XP = 3 PV, pas d'XP ; trouvé " + player.getHealth() + " PV et " + gained + " XP");
			ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
			chest.enchant(holder(mc, ModEnchantments.GLUTTONY), 1);
			player.setItemSlot(EquipmentSlot.CHEST, chest);
			player.setHealth(19.0F);
			int left = com.mcextended.enchant.Gluttony.heal(player, 5);
			check(left == 3 && Math.abs(player.getHealth() - 20.0F) < 0.01F, "Gourmandise I : 2 points soignent 1 PV, 3 vont dans la barre ; reste " + left);
			check(com.mcextended.enchant.Gluttony.heal(player, 4) == 4, "Gourmandise : à vie pleine, l'XP va dans la barre");
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			player.getFoodData().setFoodLevel(20);
			LOGGER.info("[mcextended-test] Gourmandise OK");
		});
	}

	private void testAbsorption(ClientGameTestContext context, TestServerContext server) {
		LivingEntity[] pig = new LivingEntity[1];
		Vec3[] pigStart = new Vec3[1];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack chest = new ItemStack(Items.LEATHER_CHESTPLATE);
			chest.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
					net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
			chest.enchant(holder(mc, ModEnchantments.ABSORPTION), 3);
			player.setItemSlot(EquipmentSlot.CHEST, chest);
		});
		context.waitTicks(2);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			float lost = damage(mc, level.damageSources().explosion(null, null), 10.0F);
			check(Math.abs(lost - 2.0F) < 0.01F, "Absorption III : explosion de 10 réduite à 2, trouvé " + lost);
			check(com.mcextended.enchant.Absorption.isCharged(player), "Absorption : le plastron doit être chargé");
			pig[0] = EntityType.PIG.spawn(level, player.blockPosition().east(2), EntitySpawnReason.COMMAND);
			((Mob) pig[0]).setNoAi(true);
			pigStart[0] = pig[0].position();
			// Le coup suivant libère l'onde.
			float hit = damage(mc, level.damageSources().generic(), 1.0F);
			check(Math.abs(hit - 1.0F) < 0.01F, "Absorption : l'onde ne blesse pas le joueur, trouvé " + hit);
			check(Math.abs(pig[0].getHealth() - 2.0F) < 0.01F, "Absorption III : 8 dégâts à 4 blocs, cochon à " + pig[0].getHealth());
			check(!com.mcextended.enchant.Absorption.isCharged(player), "Absorption : la charge est consommée");
			// Le cochon immobile (sans IA) ne bouge pas : on regarde l'élan reçu.
			double moved = pig[0].getDeltaMovement().horizontalDistance();
			check(moved > 1.0 && pig[0].getX() > player.getX(), "Absorption : fort recul vers l'extérieur attendu, élan " + moved);
			pigStart[0] = new Vec3(moved, 0, 0);
		});
		server.runOnServer(mc -> {
			double moved = pigStart[0].x;
			pig[0].discard();
			player(mc).setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			player(mc).setHealth(20.0F);
			LOGGER.info("[mcextended-test] Absorption OK (élan de recul {})", moved);
		});
	}

	private void testUnnatural(ClientGameTestContext context, TestServerContext server) {
		Arrow[] arrows = new Arrow[3];
		double[] startY = new double[1];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ItemStack bow = new ItemStack(Items.BOW);
			bow.enchant(holder(mc, ModEnchantments.UNNATURAL), 1);
			startY[0] = player.getY() + 60;
			double[] speeds = {1.0, 3.0};
			for (int i = 0; i < 3; i++) {
				Arrow arrow = new Arrow(level(mc), player, new ItemStack(Items.ARROW), i < 2 ? bow : new ItemStack(Items.BOW));
				arrow.setPos(player.getX() + 3 * i, startY[0], player.getZ());
				arrow.shoot(0, 0, -1, (float) (i < 2 ? speeds[i] : 1.0), 0.0F);
				level(mc).addFreshEntity(arrow);
				arrows[i] = arrow;
			}
			var source = level(mc).damageSources().arrow(arrows[0], player);
			float damage = ModEnchantments.modifyDamage(spawn(mc, EntityType.IRON_GOLEM), source, 10.0F);
			check(Math.abs(damage - 8.5F) < 0.01F, "Contre nature : −15 % de dégâts, trouvé " + damage);
			level(mc).getEntitiesOfClass(net.minecraft.world.entity.animal.golem.IronGolem.class, player.getBoundingBox().inflate(3)).forEach(Entity::discard);
		});
		context.waitTicks(20);
		server.runOnServer(mc -> {
			check(Math.abs(arrows[0].getY() - startY[0]) < 0.01 && arrows[0].isNoGravity(),
					"Contre nature : la flèche va tout droit, dénivelé " + (arrows[0].getY() - startY[0]));
			check(arrows[2].getY() < startY[0] - 1.0, "Sans Contre nature : la flèche retombe");
			check(!arrows[1].isNoGravity() && arrows[1].getY() < startY[0] - 0.05
					&& arrows[1].position().distanceTo(new Vec3(arrows[1].getX(), startY[0], player(mc).getZ() - 0.0)) > 0,
					"Contre nature : après 40 blocs, la gravité revient");
			for (Arrow arrow : arrows) {
				arrow.discard();
			}
		});
		// Prémonition suit la ligne droite.
		LivingEntity[] golem = new LivingEntity[1];
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			golem[0] = golemInFront(mc, 30);
			ItemStack bow = new ItemStack(Items.BOW);
			bow.enchant(holder(mc, ModEnchantments.PREMONITION), 1);
			bow.enchant(holder(mc, ModEnchantments.UNNATURAL), 1);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, bow);
			player(mc).getInventory().add(new ItemStack(Items.ARROW, 4));
		});
		context.waitTicks(5);
		int golemId = server.computeOnServer(mc -> golem[0].getId());
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(25);
		boolean straight = context.computeOnClient(mc -> {
			Entity target = com.mcextended.client.PremonitionClient.predictTarget(mc.player);
			return target != null && target.getId() == golemId;
		});
		context.getInput().releaseKey(options -> options.keyUse);
		check(straight, "Prémonition + Contre nature : la trajectoire droite vise le golem à 30 blocs");
		context.waitTicks(20);
		server.runOnServer(mc -> {
			check(golem[0].getHealth() < golem[0].getMaxHealth(), "Contre nature : la flèche droite touche le golem à 30 blocs");
			golem[0].discard();
			player(mc).getInventory().clearContent();
			level(mc).getEntitiesOfClass(Arrow.class, player(mc).getBoundingBox().inflate(40)).forEach(Entity::discard);
			LOGGER.info("[mcextended-test] Contre nature OK");
		});
	}

	@SafeVarargs
	private static void forbid(MinecraftServer mc, ResourceKey<Enchantment> key, ResourceKey<Enchantment>... others) {
		for (ResourceKey<Enchantment> other : others) {
			check(!Enchantment.areCompatible(holder(mc, key), holder(mc, other)),
					key.identifier() + " doit être incompatible avec " + other.identifier());
		}
	}

	/** Inflige 8 dégâts de joueur à la cible mise à {@code health} PV et renvoie la vie réellement perdue. */
	private static float hit(MinecraftServer mc, LivingEntity target, float health) {
		target.setHealth(health);
		target.invulnerableTime = 0;
		target.hurtServer(level(mc), level(mc).damageSources().playerAttack(player(mc)), 8.0F);
		return health - target.getHealth();
	}

	private static ItemStack drop(MinecraftServer mc, Block block, int smelting) {
		ItemStack pickaxe = new ItemStack(Items.NETHERITE_PICKAXE);
		if (smelting > 0) {
			pickaxe.enchant(holder(mc, ModEnchantments.SMELTING), smelting);
		}
		return Block.getDrops(block.defaultBlockState(), level(mc), player(mc).blockPosition(), null, player(mc), pickaxe).getFirst();
	}

	private static void hold(MinecraftServer mc, net.minecraft.world.item.Item item, ResourceKey<Enchantment> key, int level) {
		ItemStack stack = new ItemStack(item);
		stack.enchant(holder(mc, key), level);
		player(mc).setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static LivingEntity spawn(MinecraftServer mc, EntityType<? extends LivingEntity> type) {
		return type.spawn(level(mc), player(mc).blockPosition().relative(Direction.NORTH, 1), EntitySpawnReason.COMMAND);
	}

	private static Holder<Enchantment> holder(MinecraftServer mc, ResourceKey<Enchantment> key) {
		return mc.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	private static ServerPlayer player(MinecraftServer mc) {
		return mc.getPlayerList().getPlayers().getFirst();
	}

	private static ServerLevel level(MinecraftServer mc) {
		return mc.overworld();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("ÉCHEC : " + message);
		}
	}
}
