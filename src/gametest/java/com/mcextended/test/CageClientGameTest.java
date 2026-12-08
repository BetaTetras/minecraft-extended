package com.mcextended.test;

import com.mcextended.cage.AwakeningElixir;
import com.mcextended.cage.CageContent;
import com.mcextended.cage.CageData;
import com.mcextended.cage.RecoveredSpawnerBlock;
import com.mcextended.cage.RecoveredSpawnerBlockEntity;
import com.mcextended.elite.EliteManager;
import com.mcextended.mixin.BaseSpawnerAccessor;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test du générateur récupérable : Toucher de soie, réserve, élixir d'éveil, alambic, apparitions limitées. */
public class CageClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode survival @a");
			context.waitTicks(10);
			BlockPos[] cagePos = new BlockPos[1];
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = (ServerLevel) player.level();
				// Une pièce fermée (les zombies restent dedans) ; le joueur se tient sur le toit.
				BlockPos center = player.blockPosition().offset(0, 30, 0);
				for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, -1, -5), center.offset(5, 4, 5))) {
					boolean wall = Math.abs(pos.getX() - center.getX()) == 5 || Math.abs(pos.getZ() - center.getZ()) == 5
							|| pos.getY() == center.getY() - 1 || pos.getY() == center.getY() + 4;
					level.setBlockAndUpdate(pos, wall ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
				}
				player.teleportTo(center.getX() + 0.5, center.getY() + 5, center.getZ() + 0.5);
				player.setInvulnerable(true);

				// Sans Toucher de soie : rien ; avec : une cage qui garde le monstre.
				BlockPos natural = center.offset(3, 5, 3);
				placeSpawner(level, natural);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
				player.gameMode.destroyBlock(natural);
				check(drops(level, natural).isEmpty(), "sans Toucher de soie, le générateur ne doit rien donner");
				placeSpawner(level, natural);
				ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE);
				silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
				player.setItemInHand(InteractionHand.MAIN_HAND, silk);
				player.gameMode.destroyBlock(natural);
				List<ItemEntity> dropped = drops(level, natural);
				check(dropped.size() == 1 && dropped.getFirst().getItem().is(CageContent.ITEM), "Toucher de soie : une cage récupérée doit tomber");
				ItemStack cage = dropped.getFirst().getItem().copy();
				dropped.getFirst().discard();
				CageData data = cage.get(CageContent.CAGE_DATA);
				check(data != null && data.entity() == EntityType.ZOMBIE && data.reserve() == 0, "la cage doit garder le zombie, réserve 0");

				// Reposée : vide et éteinte.
				player.setItemInHand(InteractionHand.MAIN_HAND, cage);
				use(player, level, center.below());
				cagePos[0] = center;
				check(level.getBlockState(center).is(CageContent.RECOVERED_SPAWNER), "la cage doit se poser");
				RecoveredSpawnerBlockEntity block = cage(level, center);
				check(block.entityType() == EntityType.ZOMBIE && block.reserve() == 0, "cage posée : zombie, réserve 0");
				check(!level.getBlockState(center).getValue(RecoveredSpawnerBlock.ACTIVE), "réserve vide : la cage doit être éteinte");

				// Un œuf ne change pas le monstre.
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SKELETON_SPAWN_EGG));
				use(player, level, center);
				Entity display = block.getSpawner().getOrCreateDisplayEntity(level, center);
				check(display != null && display.getType() == EntityType.ZOMBIE, "un œuf ne doit pas changer le monstre");

				// Élixirs : +50, +150, +500 plafonné à 500 ; fiole vide rendue.
				pour(player, level, center, AwakeningElixir.I);
				check(block.reserve() == 50 && player.getMainHandItem().is(Items.GLASS_BOTTLE), "élixir I : +50 et une fiole vide");
				check(level.getBlockState(center).getValue(RecoveredSpawnerBlock.ACTIVE), "rechargée : la cage doit se rallumer");
				pour(player, level, center, AwakeningElixir.II);
				check(block.reserve() == 200 && block.elixir() == 2, "élixir II : +150");
				pour(player, level, center, AwakeningElixir.III);
				check(block.reserve() == 500, "élixir III : plafonné à 500");
				pour(player, level, center, AwakeningElixir.I);
				check(block.reserve() == 500 && AwakeningElixir.of(player.getMainHandItem()) == AwakeningElixir.I, "pleine : l'élixir n'est pas versé");

				// Main vide : affiche la réserve (l'action est prise par la cage).
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				check(use(player, level, center).consumesAction(), "main vide : le clic doit afficher la réserve");

				// Alambic : les trois recettes, pas de forme jetable ni persistante.
				PotionBrewing brewing = level.potionBrewing();
				ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
				check(AwakeningElixir.of(brewing.mix(new ItemStack(Items.AMETHYST_SHARD), awkward)) == AwakeningElixir.I, "étrange + améthyste = élixir I");
				check(AwakeningElixir.of(brewing.mix(new ItemStack(Items.GHAST_TEAR), AwakeningElixir.I.createStack())) == AwakeningElixir.II,
						"élixir I + larme de ghast = élixir II");
				check(AwakeningElixir.of(brewing.mix(new ItemStack(Items.DRAGON_BREATH), AwakeningElixir.II.createStack())) == AwakeningElixir.III,
						"élixir II + souffle du dragon = élixir III");
				check(!brewing.hasMix(AwakeningElixir.I.createStack(), new ItemStack(Items.GUNPOWDER)), "pas d'élixir jetable");
				check(brewing.mix(new ItemStack(Items.GUNPOWDER), AwakeningElixir.I.createStack()).is(Items.POTION), "un élixir reste en fiole normale");
				check(!brewing.hasMix(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.AWKWARD), new ItemStack(Items.AMETHYST_SHARD)),
						"pas d'élixir à partir d'une potion jetable");
				check(AwakeningElixir.III.createStack().getRarity() == Rarity.EPIC && AwakeningElixir.II.createStack().getRarity() == Rarity.UNCOMMON,
						"couleur du nom selon le niveau");
				check(AwakeningElixir.I.createStack().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).getColor()
						== AwakeningElixir.I.argb(), "couleur du liquide de l'élixir I");
				player.setItemInHand(InteractionHand.MAIN_HAND, AwakeningElixir.I.createStack());
				check(UseItemCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "l'élixir ne se boit pas");

				// Prêt pour les apparitions : 3 dans la réserve.
				block.setReserve(3);
			});

			// Apparitions : on retire le délai à chaque fois pour aller vite.
			for (int i = 0; i < 80; i++) {
				server.runOnServer(mc -> {
					ServerLevel level = mc.overworld();
					((BaseSpawnerAccessor) cage(level, cagePos[0]).getSpawner()).mcextended$setSpawnDelay(0);
				});
				context.waitTicks(2);
			}
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = mc.overworld();
				BlockPos center = cagePos[0];
				RecoveredSpawnerBlockEntity block = cage(level, center);
				List<Zombie> zombies = level.getEntitiesOfClass(Zombie.class, new AABB(center).inflate(6),
						zombie -> zombie.getTags().contains(CageContent.SPAWNED_TAG));
				check(block.reserve() == 0, "la réserve doit être vide après 3 apparitions (reste " + block.reserve() + ")");
				check(zombies.size() == 3, "exactement 3 zombies doivent apparaître (" + zombies.size() + ")");
				check(zombies.stream().noneMatch(EliteManager::isElite), "les monstres d'une cage ne deviennent jamais élites");
				check(!level.getBlockState(center).getValue(RecoveredSpawnerBlock.ACTIVE), "vide : la cage doit s'éteindre");

				// La réserve et la couleur suivent la cage cassée au Toucher de soie, et reviennent à la pose.
				player.setItemInHand(InteractionHand.MAIN_HAND, AwakeningElixir.I.createStack());
				use(player, level, center);
				ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE);
				silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
				player.setItemInHand(InteractionHand.MAIN_HAND, silk);
				player.gameMode.destroyBlock(center);
				List<ItemEntity> dropped = drops(level, center);
				check(dropped.size() == 1, "la cage récupérée doit retomber");
				ItemStack cage = dropped.getFirst().getItem().copy();
				dropped.getFirst().discard();
				CageData data = cage.get(CageContent.CAGE_DATA);
				check(data != null && data.reserve() == 50 && data.elixir() == 1 && data.entity() == EntityType.ZOMBIE, "l'objet doit garder réserve et élixir");
				player.setItemInHand(InteractionHand.MAIN_HAND, cage);
				use(player, level, center.below());
				check(cage(level, center).reserve() == 50 && level.getBlockState(center).getValue(RecoveredSpawnerBlock.ACTIVE),
						"reposée : la réserve doit revenir");
			});
			// Le bloc doit survivre à la sauvegarde (relecture du bloc depuis ses données).
			server.runOnServer(mc -> {
				ServerLevel level = mc.overworld();
				RecoveredSpawnerBlockEntity block = cage(level, cagePos[0]);
				var saved = block.saveWithFullMetadata(level.registryAccess());
				RecoveredSpawnerBlockEntity copy = new RecoveredSpawnerBlockEntity(cagePos[0], level.getBlockState(cagePos[0]));
				copy.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
						net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved));
				check(copy.reserve() == 50 && copy.elixir() == 1 && copy.entityType() == EntityType.ZOMBIE, "la réserve doit survivre à la sauvegarde");
				LOGGER.info("[mcextended-test] CAGE RÉCUPÉRÉE : TOUT EST PASSÉ");
			});
		}
	}

	private static void placeSpawner(ServerLevel level, BlockPos pos) {
		level.setBlockAndUpdate(pos, Blocks.SPAWNER.defaultBlockState());
		((SpawnerBlockEntity) level.getBlockEntity(pos)).setEntityId(EntityType.ZOMBIE, level.getRandom());
	}

	private static RecoveredSpawnerBlockEntity cage(ServerLevel level, BlockPos pos) {
		return (RecoveredSpawnerBlockEntity) level.getBlockEntity(pos);
	}

	private static List<ItemEntity> drops(ServerLevel level, BlockPos pos) {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2), item -> !item.getItem().is(Items.EXPERIENCE_BOTTLE));
	}

	private static void pour(ServerPlayer player, ServerLevel level, BlockPos pos, AwakeningElixir elixir) {
		player.setItemInHand(InteractionHand.MAIN_HAND, elixir.createStack());
		use(player, level, pos);
	}

	private static InteractionResult use(ServerPlayer player, ServerLevel level, BlockPos pos) {
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
		return player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
