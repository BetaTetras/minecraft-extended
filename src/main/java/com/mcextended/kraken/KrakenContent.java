package com.mcextended.kraken;

import java.util.List;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jspecify.annotations.Nullable;

/**
 * Le Calamar géant de l'End : enregistrement, île dans l'End (un calamar sous chaque île, placé la première fois qu'on l'approche
 * découverte), règle de l'arène (pas de blocs posés pendant le combat).
 */
public final class KrakenContent {
	public static final StructurePieceType ISLAND_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			MinecraftExtended.id("ile_calamar"), (StructurePieceType.StructureTemplateType) KrakenIslandPiece::new);
	public static final StructureType<KrakenIslandStructure> ISLAND_STRUCTURE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			MinecraftExtended.id("ile_calamar"), () -> KrakenIslandStructure.CODEC);
	public static final ResourceKey<Structure> ISLAND = ResourceKey.create(Registries.STRUCTURE, MinecraftExtended.id("ile_calamar"));
	public static final Block TROPHY = Blocks.register(ResourceKey.create(Registries.BLOCK, MinecraftExtended.id("tentacule_calamar")),
			TentacleTrophyBlock::new, BlockBehaviour.Properties.of().strength(1.0F).sound(SoundType.SLIME_BLOCK).noOcclusion()
					.pushReaction(PushReaction.DESTROY));
	public static final BlockEntityType<TentacleTrophyBlockEntity> TROPHY_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			MinecraftExtended.id("tentacule_calamar"), FabricBlockEntityTypeBuilder.create(TentacleTrophyBlockEntity::new, TROPHY).build());
	public static final Item TROPHY_ITEM = Items.registerBlock(TROPHY, new Item.Properties().rarity(Rarity.EPIC).stacksTo(1));
	/** L'Essence du Vide : seulement sur le Calamar géant. Ingrédient de la future pierre de passage (waystone). */
	public static final Item VOID_ESSENCE = Items.registerItem(ResourceKey.create(Registries.ITEM, MinecraftExtended.id("void_essence")), Item::new,
			new Item.Properties().rarity(Rarity.EPIC).component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
					.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.mcextended.void_essence.lore")
							.withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(true))))));
	/** Toutes les 2 s, on regarde si un joueur approche d'une île pas encore visitée. */
	private static final int SCAN_TICKS = 40;

	private KrakenContent() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(KrakenEntity.TYPE, KrakenEntity.createAttributes());
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.addAfter(Items.DRAGON_HEAD, TROPHY_ITEM));
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.accept(VOID_ESSENCE));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % SCAN_TICKS == 0) {
				scanIslands(server);
			}
		});
		// Ni pont ni pilier pendant le combat : on reste sur l'île.
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel level && player.getItemInHand(hand).getItem() instanceof BlockItem && fighting(level, player) != null) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}

	/** Le calamar réveillé contre lequel ce joueur se bat en ce moment, s'il y en a un. */
	public static @Nullable KrakenEntity fighting(ServerLevel level, Player player) {
		for (KrakenEntity kraken : level.getEntitiesOfClass(KrakenEntity.class, player.getBoundingBox().inflate(40.0))) {
			if (kraken.isAwake() && kraken.fighters().contains(player)) {
				return kraken;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------
	// Découverte des îles
	// ------------------------------------------------------------------

	private static void scanIslands(MinecraftServer server) {
		ServerLevel level = server.getLevel(Level.END);
		if (level == null || level.players().isEmpty()) {
			return;
		}
		Structure island = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ISLAND);
		if (island == null) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			ChunkPos chunk = player.chunkPosition();
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (!level.hasChunk(chunk.x + dx, chunk.z + dz)) {
						continue;
					}
					SectionPos section = SectionPos.of(new ChunkPos(chunk.x + dx, chunk.z + dz), level.getMinSectionY());
					for (StructureStart start : level.structureManager().startsForStructure(section, island)) {
						for (StructurePiece piece : start.getPieces()) {
							if (piece instanceof KrakenIslandPiece islandPiece) {
								discover(level, islandPiece.floorCenter());
							}
						}
					}
				}
			}
		}
	}

	/** Une île approchée pour la première fois reçoit son calamar (un par île, il ne revient pas une fois vaincu). */
	public static void discover(ServerLevel level, BlockPos floor) {
		if (!level.isLoaded(floor)) {
			return;
		}
		KrakenWorldData data = KrakenWorldData.get(level.getServer());
		if (!data.claim(floor)) {
			return;
		}
		data.setPlaced();
		spawnKraken(level, floor);
	}

	public static @Nullable KrakenEntity spawnKraken(ServerLevel level, BlockPos floor) {
		KrakenEntity kraken = KrakenEntity.TYPE.create(level, EntitySpawnReason.STRUCTURE);
		if (kraken == null) {
			return null;
		}
		kraken.setHome(floor, KrakenIslandPiece.RADIUS);
		level.addFreshEntity(kraken);
		return kraken;
	}

	/**
	 * Pose l'île de l'auteur pour que le joueur se tienne au centre de la plateforme, avec le calamar dessous.
	 * Pour les commandes et les tests (ne compte pas parmi les îles du monde).
	 */
	public static @Nullable KrakenEntity placeIsland(ServerLevel level, BlockPos feet) {
		BlockPos floor = feet.below();
		BlockPos origin = floor.subtract(KrakenIslandPiece.FLOOR_CENTER);
		StructureTemplate template = level.getStructureManager().getOrCreate(KrakenIslandPiece.TEMPLATE);
		template.placeInWorld(level, origin, origin, KrakenIslandPiece.settings(), level.getRandom(), Block.UPDATE_CLIENTS);
		return spawnKraken(level, floor);
	}
}
