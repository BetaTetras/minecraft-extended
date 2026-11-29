package com.mcextended.test;

import com.mcextended.MinecraftExtended;
import com.mcextended.ruby.RubyContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test du rubis : stats de l'armure et des outils, minage, butin, recettes, et génération dans un vrai monde. */
public class RubyClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
			context.waitTicks(5);
			testArmor(context, server);
			testTools(server);
			testOreAndRecipes(server);
			showcase(context, server);
		}
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
			world.getClientWorld().waitForChunksRender();
			testGeneration(world.getServer());
		}
		LOGGER.info("[mcextended-test] RUBIS : TOUS LES TESTS SONT PASSÉS");
	}

	private void testArmor(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RubyContent.RUBY_HELMET));
			player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RubyContent.RUBY_CHESTPLATE));
			player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RubyContent.RUBY_LEGGINGS));
			player.setItemSlot(EquipmentSlot.FEET, new ItemStack(RubyContent.RUBY_BOOTS));
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			double armor = player.getAttributeValue(Attributes.ARMOR);
			double toughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
			double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
			double knockback = player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
			check(armor == 20.0, "armure complète : 20 points d'armure attendus, trouvé " + armor);
			check(toughness == 10.0, "armure complète : solidité 10 attendue (diamant 8, netherite 12), trouvé " + toughness);
			check(damage == 4.0, "armure complète : +3 dégâts d'attaque attendus (1 -> 4), trouvé " + damage);
			check(knockback == 0.0, "le rubis ne doit pas donner de résistance au recul, trouvé " + knockback);
			int rubyEnchant = new ItemStack(RubyContent.RUBY_CHESTPLATE).get(DataComponents.ENCHANTABLE).value();
			int diamondEnchant = new ItemStack(Items.DIAMOND_CHESTPLATE).get(DataComponents.ENCHANTABLE).value();
			int netheriteEnchant = new ItemStack(Items.NETHERITE_CHESTPLATE).get(DataComponents.ENCHANTABLE).value();
			check(rubyEnchant > netheriteEnchant && rubyEnchant > diamondEnchant, "le rubis doit être plus facile à enchanter");
			int rubyDurability = new ItemStack(RubyContent.RUBY_CHESTPLATE).getMaxDamage();
			int diamondDurability = new ItemStack(Items.DIAMOND_CHESTPLATE).getMaxDamage();
			int netheriteDurability = new ItemStack(Items.NETHERITE_CHESTPLATE).getMaxDamage();
			check(rubyDurability > diamondDurability && rubyDurability < netheriteDurability, "durabilité de l'armure entre diamant et netherite");
			check(!new ItemStack(RubyContent.RUBY_CHESTPLATE).has(DataComponents.DAMAGE_RESISTANT), "le rubis doit brûler dans la lave (pas comme la netherite)");
			LOGGER.info("[mcextended-test] Armure rubis OK : armure {}, solidité {}, dégâts {}, enchantabilité {} (diamant {}, netherite {}), durabilité plastron {} ({} / {})",
					armor, toughness, damage, rubyEnchant, diamondEnchant, netheriteEnchant, rubyDurability, diamondDurability, netheriteDurability);
			player.getInventory().clearContent();
		});
		context.waitTicks(2);
	}

	private void testTools(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			BlockPos pos = player.blockPosition().relative(Direction.NORTH, 2);
			BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
			BlockState stone = Blocks.STONE.defaultBlockState();

			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RubyContent.RUBY_PICKAXE));
			float rubyDeepslate = deepslate.getDestroyProgress(player, level, pos);
			float rubyStone = stone.getDestroyProgress(player, level, pos);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
			float netheriteDeepslate = deepslate.getDestroyProgress(player, level, pos);
			float netheriteStone = stone.getDestroyProgress(player, level, pos);

			check(rubyDeepslate >= 1.0F, "la pioche en rubis doit casser la deepslate en un coup (progression " + rubyDeepslate + ")");
			check(netheriteDeepslate < 1.0F, "la netherite ne doit pas casser la deepslate en un coup");
			check(rubyStone > netheriteStone, "le rubis doit miner plus vite que la netherite");
			int ruby = new ItemStack(RubyContent.RUBY_PICKAXE).getMaxDamage();
			int netherite = new ItemStack(Items.NETHERITE_PICKAXE).getMaxDamage();
			check(ruby < netherite, "les outils en rubis doivent être moins résistants que la netherite");
			LOGGER.info("[mcextended-test] Outils rubis OK : deepslate {} par coup (netherite {}), pierre {} (netherite {}), durabilité {} (netherite {})",
					rubyDeepslate, netheriteDeepslate, rubyStone, netheriteStone, ruby, netherite);
			player.getInventory().clearContent();
		});
	}

	private void testOreAndRecipes(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			BlockState ore = RubyContent.DEEPSLATE_RUBY_ORE.defaultBlockState();
			BlockPos pos = player.blockPosition();
			check(new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(ore), "une pioche en diamant doit pouvoir récolter le rubis");
			check(!new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore), "une pioche en fer ne doit pas suffire");
			List<ItemStack> drops = Block.getDrops(ore, level, pos, null, player, new ItemStack(Items.DIAMOND_PICKAXE));
			check(drops.size() == 1 && drops.getFirst().is(RubyContent.RUBY), "le minerai doit donner un rubis, trouvé " + drops);
			for (String recipe : List.of("ruby_pickaxe", "ruby_sword", "ruby_axe", "ruby_shovel", "ruby_hoe", "ruby_helmet", "ruby_chestplate",
					"ruby_leggings", "ruby_boots", "ruby_block", "ruby", "ruby_from_smelting_deepslate_ruby_ore", "ruby_from_blasting_deepslate_ruby_ore")) {
				check(mc.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MinecraftExtended.id(recipe))).isPresent(), "recette manquante : " + recipe);
			}
			LOGGER.info("[mcextended-test] Minerai, butin et 13 recettes OK");
		});
	}

	private void showcase(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @a");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			BlockPos front = player.blockPosition().relative(Direction.SOUTH, 4);
			ArmorStand stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
			stand.snapTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5, 180.0F, 0.0F);
			stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RubyContent.RUBY_HELMET));
			stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RubyContent.RUBY_CHESTPLATE));
			stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RubyContent.RUBY_LEGGINGS));
			stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(RubyContent.RUBY_BOOTS));
			stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(RubyContent.RUBY_SWORD));
			level.addFreshEntity(stand);
			level.setBlockAndUpdate(front.east(2), RubyContent.RUBY_BLOCK.defaultBlockState());
			// Le minerai encastré dans un petit mur de deepslate, comme dans une mine.
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = 0; dy <= 2; dy++) {
					BlockPos wall = front.west(3 + dx).above(dy);
					level.setBlockAndUpdate(wall, dx == 0 && dy == 1
							? RubyContent.DEEPSLATE_RUBY_ORE.defaultBlockState()
							: Blocks.DEEPSLATE.defaultBlockState());
				}
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RubyContent.RUBY_PICKAXE));
			player.getInventory().add(new ItemStack(RubyContent.RUBY, 12));
			player.getInventory().add(new ItemStack(RubyContent.RUBY_AXE));
			player.getInventory().add(new ItemStack(RubyContent.RUBY_SHOVEL));
			player.getInventory().add(new ItemStack(RubyContent.RUBY_HOE));
		});
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 15");
		context.waitTicks(10);
		context.takeScreenshot("ruby_showcase");
	}

	/** Dans un vrai monde : le rubis n'apparaît que dans la deepslate, sur les parois des grandes grottes, plus rare que le diamant. */
	private void testGeneration(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			ChunkPos center = player.chunkPosition();
			int rubies = 0;
			int diamonds = 0;
			int chunks = 0;
			int exposed = 0;
			int exposedDiamonds = 0;
			int inDeepslate = 0;
			for (int cx = center.x - 8; cx <= center.x + 8; cx++) {
				for (int cz = center.z - 8; cz <= center.z + 8; cz++) {
					LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
					if (chunk == null) {
						continue;
					}
					chunks++;
					LevelChunkSection[] sections = chunk.getSections();
					for (int i = 0; i < sections.length; i++) {
						LevelChunkSection section = sections[i];
						if (!section.maybeHas(s -> s.is(RubyContent.DEEPSLATE_RUBY_ORE) || s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DEEPSLATE_DIAMOND_ORE))) {
							continue;
						}
						int baseY = level.getSectionYFromSectionIndex(i) * 16;
						for (int x = 0; x < 16; x++) {
							for (int y = 0; y < 16; y++) {
								for (int z = 0; z < 16; z++) {
									BlockState state = section.getBlockState(x, y, z);
									boolean diamond = state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE);
									boolean ruby = state.is(RubyContent.DEEPSLATE_RUBY_ORE);
									if (!diamond && !ruby) {
										continue;
									}
									BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
									boolean open = false;
									for (Direction direction : Direction.values()) {
										open |= level.getBlockState(pos.relative(direction)).isAir();
									}
									if (diamond) {
										diamonds++;
										if (open) {
											exposedDiamonds++;
										}
									} else {
										rubies++;
										// La deepslate déborde jusqu'à y = 8 dans la zone de transition.
										if (pos.getY() < 8) {
											inDeepslate++;
										}
										if (open) {
											exposed++;
										}
									}
								}
							}
						}
					}
				}
			}
			LOGGER.info("[mcextended-test] Génération : {} chunks | rubis {} ({} visibles dans une grotte, {} / chunk) | diamants {} ({} visibles, {} / chunk)",
					chunks, rubies, exposed, String.format("%.2f", (double) rubies / chunks),
					diamonds, exposedDiamonds, String.format("%.2f", (double) diamonds / chunks));
			check(chunks >= 50, "pas assez de chunks chargés pour juger (" + chunks + ")");
			check(rubies > 0, "aucun rubis généré");
			check(rubies < diamonds, "le rubis doit être plus rare que le diamant (" + rubies + " contre " + diamonds + ")");
			check(exposed < exposedDiamonds, "même en grotte, on doit voir moins de rubis que de diamants (" + exposed + " contre " + exposedDiamonds + ")");
			check(inDeepslate == rubies, "tous les rubis doivent être dans la zone de deepslate");
			check(exposed * 2 >= rubies, "la plupart des rubis doivent toucher l'air d'une grotte (" + exposed + " sur " + rubies + ")");
		});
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
