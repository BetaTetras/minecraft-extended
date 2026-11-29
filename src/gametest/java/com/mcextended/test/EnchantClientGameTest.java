package com.mcextended.test;

import com.mcextended.MinecraftExtended;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de la table en rubis (fenêtre, tirage, paiement) et des enchantements du mod. */
public class EnchantClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode survival @a");
			context.waitTicks(5);
			testTable(context, server);
			testSmelting(server);
			testCombat(context, server);
		}
		LOGGER.info("[mcextended-test] ENCHANTEMENTS : TOUS LES TESTS SONT PASSÉS");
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
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.containerMenu instanceof RubyEnchantmentMenu, "menu serveur attendu");
			RubyEnchantmentMenu menu = (RubyEnchantmentMenu) player.containerMenu;
			check(menu.stillValid(player), "la fenêtre doit rester valide près de la table");
			check(!menu.getSlot(1).mayPlace(new ItemStack(Items.LAPIS_LAZULI)), "le lapis doit être refusé");
			check(menu.getSlot(1).mayPlace(new ItemStack(Items.ECHO_SHARD)), "les éclats d'écho doivent être acceptés");

			Set<String> seen = new HashSet<>();
			for (ItemStack tried : List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_AXE))) {
				for (int attempt = 0; attempt < 12; attempt++) {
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
			check(seen.size() == 5, "les 5 enchantements doivent pouvoir sortir, trouvé " + seen);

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
			vanilla.getSlot(0).set(ItemStack.EMPTY);
			vanilla.getSlot(1).set(ItemStack.EMPTY);
			menu.getSlot(0).set(ItemStack.EMPTY);
			menu.getSlot(1).set(ItemStack.EMPTY);
			player.closeContainer();
			player.getInventory().clearContent();

			check(!Enchantment.areCompatible(holder(mc, ModEnchantments.SMELTING), holder(mc, Enchantments.SILK_TOUCH)), "Fonderie incompatible avec Toucher de soie");
			check(!Enchantment.areCompatible(holder(mc, ModEnchantments.FROST_ASPECT), holder(mc, Enchantments.FIRE_ASPECT)), "Aura de glace incompatible avec Aura de feu");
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
