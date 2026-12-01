package com.mcextended.boss;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;

/** Le boss Dévoreur des Profondeurs : son entité, ses bébés, ses œufs, sa tête (trophée) et son nid. */
public final class DevourerContent {
	public static final Block EGG = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("devourer_egg")), DevourerEggBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).instabreak().sound(SoundType.METAL).noOcclusion()
					.pushReaction(PushReaction.DESTROY).noLootTable());

	public static final Block HEAD = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("devourer_head")), DevourerHeadBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.0F).sound(SoundType.DEEPSLATE).noOcclusion()
					.pushReaction(PushReaction.DESTROY));
	public static final Item HEAD_ITEM = Items.registerBlock(HEAD, new Item.Properties().rarity(Rarity.EPIC).stacksTo(1));

	public static final Feature<NoneFeatureConfiguration> NEST = Registry.register(BuiltInRegistries.FEATURE,
			MinecraftExtended.id("devourer_nest"), new DevourerNestFeature(NoneFeatureConfiguration.CODEC));
	public static final ResourceKey<PlacedFeature> NEST_PLACED = ResourceKey.create(Registries.PLACED_FEATURE, MinecraftExtended.id("devourer_nest"));

	private DevourerContent() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(DevourerEntity.TYPE, DevourerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(BabyDevourerEntity.TYPE, BabyDevourerEntity.createAttributes());
		// Après les minerais, pour que rien ne vienne remplir le nid.
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_DECORATION, NEST_PLACED);
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.addAfter(Items.DRAGON_HEAD, HEAD_ITEM));
		// Miner un minerai du nid réveille le Dévoreur endormi.
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
			if (world instanceof ServerLevel level && DevourerEntity.isEdibleOre(state)) {
				onNestOreMined(level, player, pos);
			}
		});
		DevourerRewards.registerHeart();
	}

	public static void onNestOreMined(ServerLevel level, Player player, BlockPos pos) {
		if (!EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player)) {
			return;
		}
		for (DevourerEntity devourer : level.getEntitiesOfClass(DevourerEntity.class, new AABB(pos).inflate(DevourerEntity.HOME_RADIUS + 8))) {
			BlockPos home = devourer.home() != null ? devourer.home() : devourer.blockPosition();
			if (devourer.isDormant() && home.closerThan(pos, DevourerEntity.HOME_RADIUS)) {
				devourer.wakeUp(level, player);
			}
		}
	}

	/** Pour la commande de test : un nid sous les pieds du joueur. */
	public static DevourerEntity generateNest(ServerLevel level, BlockPos center) {
		return DevourerNestFeature.generate(level, center, level.getRandom());
	}
}
