package com.mcextended.meteor;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * La lanterne d'étoile : éclaire au maximum et empêche les monstres d'apparaître tout seuls autour d'elle.
 *
 * <p>Seule l'apparition naturelle est bloquée : les cages à monstres, les événements du mod (hordes, siège,
 * lune de sang…), les patrouilles et les monstres qui arrivent à pied ne sont pas concernés.
 * Les lanternes sont repérées comme des « points d'intérêt » (comme les lits ou les postes de travail des
 * villageois) : le jeu les retient lui-même, sans balayer les blocs.
 */
public final class StarLantern {
	/** Rayon sans monstres, en blocs, mesuré à l'horizontale (toute la hauteur du monde est protégée). */
	public static final int RADIUS = 48;

	public static final Block BLOCK = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("star_lantern")),
			LanternBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).forceSolidOn().strength(5.0F, 1200.0F)
					.sound(SoundType.LANTERN).lightLevel(state -> 15).noOcclusion().pushReaction(PushReaction.DESTROY));
	public static final Item ITEM = Items.registerBlock(BLOCK, new Item.Properties().rarity(Rarity.RARE).fireResistant());

	public static final ResourceKey<PoiType> POI = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, MinecraftExtended.id("star_lantern"));

	private StarLantern() {
	}

	static void register() {
		PointOfInterestHelper.register(POI.identifier(), 0, 1, BLOCK);
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.addAfter(Items.SOUL_LANTERN, ITEM));
	}

	/** Vrai si une lanterne d'étoile protège cette position (à {@link #RADIUS} blocs à l'horizontale, à toute hauteur). */
	public static boolean protects(ServerLevel level, BlockPos pos) {
		long radiusSqr = (long) RADIUS * RADIUS;
		return level.getPoiManager().getInSquare(holder -> holder.is(POI), pos, RADIUS, PoiManager.Occupancy.ANY)
				.anyMatch(record -> {
					long dx = record.getPos().getX() - pos.getX();
					long dz = record.getPos().getZ() - pos.getZ();
					return dx * dx + dz * dz <= radiusSqr;
				});
	}
}
