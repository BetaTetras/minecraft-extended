package com.mcextended.knight;

import com.mcextended.MinecraftExtended;
import com.mcextended.ruby.RubyContent;
import com.mojang.math.Transformation;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Le Chevalier déchu et ses arcs en ruine : structure, découverte des arcs (un seul chevalier par monde,
 * une épée en rubis plantée dans les autres), mur spectral (pas de blocs posés pendant le combat).
 */
public final class KnightContent {
	public static final StructurePieceType ARC_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
			MinecraftExtended.id("arc_en_ruine"), (StructurePieceType.StructureTemplateType) RuinedArcPiece::new);
	public static final StructureType<RuinedArcStructure> ARC_STRUCTURE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
			MinecraftExtended.id("arc_en_ruine"), () -> RuinedArcStructure.CODEC);
	public static final ResourceKey<Structure> ARC = ResourceKey.create(Registries.STRUCTURE, MinecraftExtended.id("arc_en_ruine"));
	/**
	 * La musique du combat : une piste en boucle. Pas de fichier propre au mod pour l'instant : elle rejoue la
	 * musique du combat de l'End, plus grave (voir {@code assets/mcextended/sounds.json}).
	 */
	public static final Identifier MUSIC_ID = MinecraftExtended.id("music.chevalier_dechu");
	public static final Holder.Reference<SoundEvent> MUSIC = Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, MUSIC_ID,
			SoundEvent.createVariableRangeEvent(MUSIC_ID));
	/** L'épée plantée dans l'enclume des arcs sans chevalier. */
	public static final String PLANTED_TAG = "mcextended.planted_sword";
	/** Toutes les 2 s, on regarde si un joueur approche d'un arc pas encore visité. */
	private static final int SCAN_TICKS = 40;

	private KnightContent() {
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(FallenKnightEntity.TYPE, FallenKnightEntity.createAttributes());
		SpectralBlades.register();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % SCAN_TICKS == 0) {
				scanArcs(server);
			}
		});
		// Mur spectral : on ne pose pas de bloc dans l'arène pendant le combat (pas de pilier pour tricher).
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel level && player.getItemInHand(hand).getItem() instanceof BlockItem && fighting(level, player) != null) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		// L'épée plantée se ramasse d'un clic (droit ou gauche).
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> pullSword(player, entity));
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> pullSword(player, entity));
	}

	/** Le chevalier contre lequel ce joueur se bat en ce moment, s'il y en a un. */
	public static @Nullable FallenKnightEntity fighting(ServerLevel level, Player player) {
		for (FallenKnightEntity knight : level.getEntitiesOfClass(FallenKnightEntity.class, player.getBoundingBox().inflate(48.0))) {
			if (knight.isFighting() && knight.isEngaged(player)) {
				return knight;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------
	// Découverte des arcs
	// ------------------------------------------------------------------

	private static void scanArcs(MinecraftServer server) {
		ServerLevel level = server.overworld();
		if (level.players().isEmpty()) {
			return;
		}
		Structure arc = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(ARC);
		if (arc == null) {
			return;
		}
		for (ServerPlayer player : level.players()) {
			ChunkPos chunk = player.chunkPosition();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (!level.hasChunk(chunk.x + dx, chunk.z + dz)) {
						continue;
					}
					SectionPos section = SectionPos.of(new ChunkPos(chunk.x + dx, chunk.z + dz), level.getMinSectionY());
					for (StructureStart start : level.structureManager().startsForStructure(section, arc)) {
						for (StructurePiece piece : start.getPieces()) {
							if (piece instanceof RuinedArcPiece arcPiece) {
								discover(level, arcPiece.layout());
							}
						}
					}
				}
			}
		}
	}

	/** Un arc approché pour la première fois : le premier arc entier reçoit le chevalier, les autres une épée. */
	public static void discover(ServerLevel level, ArcLayout layout) {
		BlockPos anvil = layout.anvil();
		if (!level.isLoaded(anvil) || !level.isLoaded(layout.kneel())) {
			return;
		}
		KnightWorldData data = KnightWorldData.get(level.getServer());
		if (!data.claim(anvil)) {
			return;
		}
		if (layout.whole() && !data.knightPlaced()) {
			data.setKnightPlaced(true);
			spawnKnight(level, layout);
		} else {
			plantSword(level, anvil, level.getRandom());
		}
	}

	public static @Nullable FallenKnightEntity spawnKnight(ServerLevel level, ArcLayout layout) {
		FallenKnightEntity knight = FallenKnightEntity.TYPE.create(level, EntitySpawnReason.STRUCTURE);
		if (knight == null) {
			return null;
		}
		BlockPos kneel = layout.kneel();
		knight.setArena(kneel, layout.arenaMin(), layout.arenaMax(), layout.facing());
		knight.snapTo(kneel.getX() + 0.5, kneel.getY(), kneel.getZ() + 0.5, 0.0F, 0.0F);
		level.addFreshEntity(knight);
		return knight;
	}

	/**
	 * Pose un arc (fichier {@code template}) centré sur le joueur, posé sur le bloc où il se tient (le socle de l'arc
	 * remplace ce bloc). Pour les commandes et les tests.
	 */
	public static ArcLayout placeArc(ServerLevel level, BlockPos near, Identifier template, Rotation rotation) {
		StructureTemplate structure = level.getStructureManager().getOrCreate(template);
		ArcLayout probe = new ArcLayout(BlockPos.ZERO, rotation, template);
		BlockPos anvil = probe.anvil();
		BlockPos origin = new BlockPos(near.getX() - anvil.getX(), near.getY() - 1, near.getZ() - anvil.getZ());
		ArcLayout layout = new ArcLayout(origin, rotation, template);
		structure.placeInWorld(level, origin, origin, layout.settings(), level.getRandom(), Block.UPDATE_CLIENTS);
		BoundingBox box = structure.getBoundingBox(layout.settings(), origin);
		BoundingBox column = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
		RuinedArcPiece.clearAbove(level, structure, layout.settings(), origin, template, column);
		return layout;
	}

	/** Après une commande : le joueur, pris dans le socle, est posé devant l'entrée nord de l'arc. */
	public static void moveOutOfArc(net.minecraft.world.entity.@Nullable Entity entity, ArcLayout layout) {
		if (entity != null) {
			BlockPos front = layout.at(new BlockPos(12, 1, -2));
			entity.teleportTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5);
		}
	}

	// ------------------------------------------------------------------
	// L'épée en rubis plantée dans l'enclume
	// ------------------------------------------------------------------

	/** Une épée en rubis bien enchantée (niveau 30, Tranchant et Solidité garantis). */
	public static ItemStack rubySword(ServerLevel level, RandomSource random) {
		ItemStack sword = EnchantmentHelper.enchantItem(random, new ItemStack(RubyContent.RUBY_SWORD), 30, level.registryAccess(), Optional.empty());
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		if (EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.SHARPNESS), sword) < 4) {
			sword.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 4);
		}
		if (EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.UNBREAKING), sword) < 3) {
			sword.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);
		}
		return sword;
	}

	public static void plantSword(ServerLevel level, BlockPos anvil, RandomSource random) {
		Vec3 top = Vec3.atBottomCenterOf(anvil.above());
		Display.ItemDisplay display = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		display.setItemStack(rubySword(level, random));
		display.setItemTransform(ItemDisplayContext.FIXED);
		// Pointe en bas, à moitié enfoncée dans l'enclume.
		Quaternionf rotation = new Quaternionf().rotateX(Mth.HALF_PI).rotateZ(Mth.PI / 4.0F);
		display.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(1.1F, 1.1F, 1.1F), new Quaternionf()));
		display.addTag(PLANTED_TAG);
		display.snapTo(top.x, top.y + 0.35, top.z, random.nextFloat() * 360.0F, 90.0F);
		level.addFreshEntity(display);
		Interaction handle = new Interaction(EntityType.INTERACTION, level);
		handle.setWidth(0.6F);
		handle.setHeight(1.1F);
		handle.setResponse(true);
		handle.addTag(PLANTED_TAG);
		handle.snapTo(top.x, top.y - 0.1, top.z, 0.0F, 0.0F);
		level.addFreshEntity(handle);
	}

	public static InteractionResult pullSword(Player player, Entity entity) {
		if (!(entity instanceof Interaction handle) || !handle.getTags().contains(PLANTED_TAG)) {
			return InteractionResult.PASS;
		}
		if (player.isSpectator()) {
			return InteractionResult.PASS;
		}
		if (handle.level() instanceof ServerLevel level) {
			List<Display.ItemDisplay> swords = level.getEntitiesOfClass(Display.ItemDisplay.class, handle.getBoundingBox().inflate(1.5),
					display -> display.getTags().contains(PLANTED_TAG));
			for (Display.ItemDisplay sword : swords) {
				ItemStack stack = sword.getItemStack().copy();
				if (!player.getInventory().add(stack)) {
					player.drop(stack, false);
				}
				sword.discard();
			}
			handle.discard();
			level.playSound(null, handle.getX(), handle.getY(), handle.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.6F, 1.6F);
			level.sendParticles(ParticleTypes.CRIT, handle.getX(), handle.getY() + 0.8, handle.getZ(), 15, 0.2, 0.4, 0.2, 0.1);
		}
		return InteractionResult.SUCCESS;
	}

	/** Les épées plantées autour de {@code pos} (pour les tests). */
	public static List<Display.ItemDisplay> plantedSwords(ServerLevel level, BlockPos pos, double radius) {
		return level.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(pos).inflate(radius), display -> display.getTags().contains(PLANTED_TAG));
	}
}
