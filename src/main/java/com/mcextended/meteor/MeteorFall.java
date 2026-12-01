package com.mcextended.meteor;

import com.mcextended.MinecraftExtended;
import com.mcextended.event.EventSpawns;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La chute d'une vraie météorite : une boule de feu descend du ciel pendant 5 secondes,
 * explose au sol, puis laisse une boule de roche météorique à moitié enfoncée, avec
 * (parfois) quelques blocs de minerai d'astérite au cœur. Une colonne de fumée la signale jusqu'à l'aube.
 */
public final class MeteorFall {
	/** Durée de la chute, en ticks. */
	public static final int FALL_TICKS = 100;
	/** Puissance de l'explosion (un creeper chargé fait 6). */
	public static final float EXPLOSION_POWER = 5.0F;
	/** Rayon de la boule de roche (environ 9 blocs de large). */
	public static final double BALL_RADIUS = 4.5;
	/** Une météorite sur 3 est vide. */
	public static final float EMPTY_CHANCE = 1.0F / 3.0F;
	public static final int MIN_ORES = 2;
	public static final int MAX_ORES = 4;
	/** Distance au joueur où elle tombe, et distance minimale à son lit. */
	public static final int MIN_DISTANCE = 40;
	public static final int MAX_DISTANCE = 80;
	public static final int BED_DISTANCE = 48;

	private static final String DISPLAY_TAG = "mcextended_meteor";
	private static final List<Falling> FALLING = new CopyOnWriteArrayList<>();
	private static final List<Smoke> SMOKES = new CopyOnWriteArrayList<>();

	/** Une météorite en train de tomber. */
	private static final class Falling {
		final ServerLevel level;
		final Vec3 from;
		final BlockPos target;
		final boolean empty;
		final Entity display;
		int age;

		Falling(ServerLevel level, Vec3 from, BlockPos target, boolean empty, Entity display) {
			this.level = level;
			this.from = from;
			this.target = target;
			this.empty = empty;
			this.display = display;
		}

		Vec3 position(double t) {
			Vec3 to = Vec3.atBottomCenterOf(target);
			return from.lerp(to, t);
		}
	}

	/** Une colonne de fumée au-dessus d'une météorite tombée. */
	private record Smoke(ServerLevel level, Vec3 pos, long until) {
	}

	/** Le résultat d'un impact, pour les tests. */
	public record Impact(BlockPos center, int ores) {
	}

	private static final List<Impact> IMPACTS = new CopyOnWriteArrayList<>();

	private MeteorFall() {
	}

	static void register() {
		ServerTickEvents.END_WORLD_TICK.register(MeteorFall::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Falling falling : FALLING) {
				falling.display.discard();
			}
			FALLING.clear();
			SMOKES.clear();
		});
	}

	// ------------------------------------------------------------------
	// Lancer une météorite
	// ------------------------------------------------------------------

	/**
	 * Cherche où tomber près du joueur (40 à 80 blocs, à l'air libre, jamais dans l'eau, ni près de son lit,
	 * ni dans un village). Renvoie {@code null} si aucun endroit ne convient.
	 */
	public static BlockPos findTarget(ServerLevel level, ServerPlayer player, RandomSource random) {
		BlockPos bed = null;
		ServerPlayer.RespawnConfig respawn = player.getRespawnConfig();
		if (respawn != null && respawn.respawnData().dimension() == level.dimension()) {
			bed = respawn.respawnData().pos();
		}
		for (int attempt = 0; attempt < 40; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double dist = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
			int x = (int) Math.round(player.getX() + Math.cos(angle) * dist);
			int z = (int) Math.round(player.getZ() + Math.sin(angle) * dist);
			BlockPos column = new BlockPos(x, player.getBlockY(), z);
			if (!level.isLoaded(column) || !level.isLoaded(column.offset(6, 0, 6)) || !level.isLoaded(column.offset(-6, 0, -6))) {
				continue;
			}
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos ground = new BlockPos(x, y, z);
			BlockState below = level.getBlockState(ground.below());
			if (!below.getFluidState().isEmpty() || !level.getFluidState(ground).isEmpty() || below.isAir()) {
				continue;
			}
			// Seulement le fond du monde lui-même : dans un monde plat, le sol est à 4 blocs du fond.
			if (y <= level.getMinY() + 1 || !level.canSeeSky(ground)) {
				continue;
			}
			if (bed != null && bed.distSqr(ground) < BED_DISTANCE * BED_DISTANCE) {
				continue;
			}
			if (level.isVillage(ground)) {
				continue;
			}
			return ground;
		}
		return null;
	}

	/** Fait tomber une météorite sur {@code target}. {@code empty} : sans astérite au cœur. */
	public static void launch(ServerLevel level, BlockPos target, boolean empty, RandomSource random) {
		double angle = random.nextDouble() * Math.PI * 2.0;
		Vec3 from = new Vec3(target.getX() + 0.5 + Math.cos(angle) * 70, Math.min(level.getMaxY() - 4, target.getY() + 110),
				target.getZ() + 0.5 + Math.sin(angle) * 70);
		String command = String.format(java.util.Locale.ROOT,
				"summon minecraft:block_display %.2f %.2f %.2f {Tags:[\"%s\"],teleport_duration:3,brightness:{sky:15,block:15},"
						+ "block_state:{Name:\"mcextended:burning_meteor_rock\"},"
						+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[-1.5f,-1.5f,-1.5f],scale:[3f,3f,3f]}}",
				from.x, from.y, from.z, DISPLAY_TAG);
		level.getServer().getCommands().performPrefixedCommand(
				level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput(), command);
		Entity found = null;
		for (Entity entity : level.getEntities(EntityType.BLOCK_DISPLAY, AABB.ofSize(from, 4, 4, 4), e -> e.getTags().contains(DISPLAY_TAG))) {
			if (FALLING.stream().noneMatch(f -> f.display == entity)) {
				found = entity;
			}
		}
		if (found == null) {
			MinecraftExtended.LOGGER.warn("Météorite : impossible de créer la boule de feu, impact direct");
			impact(level, target, empty, random);
			return;
		}
		FALLING.add(new Falling(level, from, target, empty, found));
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(Vec3.atCenterOf(target)) < 256 * 256) {
				player.sendSystemMessage(Component.translatable("mcextended.meteor.falling",
						EventSpawns.direction(player.position(), Vec3.atCenterOf(target))).withStyle(ChatFormatting.GOLD));
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.AMBIENT, 1.0F, 0.5F);
			}
		}
	}

	// ------------------------------------------------------------------
	// Chaque tick
	// ------------------------------------------------------------------

	private static void tick(ServerLevel level) {
		for (Falling falling : FALLING) {
			if (falling.level != level) {
				continue;
			}
			falling.age++;
			double t = Math.min(1.0, falling.age / (double) FALL_TICKS);
			Vec3 pos = falling.position(t);
			falling.display.setPos(pos.x, pos.y, pos.z);
			send(level, ParticleTypes.FLAME, pos, 12, 1.2, 0.05);
			send(level, ParticleTypes.LARGE_SMOKE, pos, 6, 1.0, 0.02);
			send(level, ParticleTypes.LAVA, pos, 2, 1.0, 0.0);
			if (falling.age % 20 == 0) {
				level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLAZE_SHOOT, SoundSource.AMBIENT, 6.0F, 0.4F);
			}
			if (falling.age >= FALL_TICKS) {
				FALLING.remove(falling);
				falling.display.discard();
				impact(level, falling.target, falling.empty, level.getRandom());
			}
		}
		if (level.getGameTime() % 5 == 0) {
			for (Smoke smoke : SMOKES) {
				if (smoke.level != level) {
					continue;
				}
				if (level.getGameTime() > smoke.until) {
					SMOKES.remove(smoke);
					continue;
				}
				send(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, smoke.pos, 2, 0.4, 0.01);
			}
		}
	}

	/** Particules visibles de loin (jusqu'à 512 blocs) par tous les joueurs de la dimension. */
	private static void send(ServerLevel level, ParticleOptions particle, Vec3 pos, int count, double spread, double speed) {
		for (ServerPlayer player : level.players()) {
			level.sendParticles(player, particle, true, true, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
		}
	}

	// ------------------------------------------------------------------
	// Impact
	// ------------------------------------------------------------------

	/** L'explosion, puis la boule de roche. Renvoie le nombre de minerais d'astérite posés. */
	public static int impact(ServerLevel level, BlockPos center, boolean empty, RandomSource random) {
		level.explode(null, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, EXPLOSION_POWER, false, Level.ExplosionInteraction.TNT);
		int ores = buildBall(level, center, empty, random);
		Vec3 top = Vec3.atCenterOf(center).add(0, BALL_RADIUS + 1, 0);
		long timeOfDay = level.getDayTime() % 24000L;
		long untilDawn = Math.floorMod(23000L - timeOfDay, 24000L);
		SMOKES.add(new Smoke(level, top, level.getGameTime() + Math.max(20 * 120, untilDawn)));
		IMPACTS.add(new Impact(center, ores));
		for (ServerPlayer player : level.players()) {
			double distance = Math.sqrt(player.distanceToSqr(Vec3.atCenterOf(center)));
			if (distance < 256) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 1.0F, 0.6F);
				player.sendSystemMessage(Component.translatable("mcextended.meteor.landed", (int) distance,
						EventSpawns.direction(player.position(), Vec3.atCenterOf(center))).withStyle(ChatFormatting.GOLD));
			}
		}
		MinecraftExtended.LOGGER.info("Météorite tombée en {} ({} minerai(s) d'astérite)", center.toShortString(), ores);
		return ores;
	}

	/**
	 * Pose la boule : surtout de la roche météorique, un peu de roche brûlante, de basalte, d'obsidienne
	 * et de fer ; au cœur, 2 à 4 minerais d'astérite (sauf si elle est vide). Renvoie le nombre de minerais.
	 */
	public static int buildBall(ServerLevel level, BlockPos center, boolean empty, RandomSource random) {
		int r = (int) Math.ceil(BALL_RADIUS);
		List<BlockPos> core = new ArrayList<>();
		for (int dx = -r; dx <= r; dx++) {
			for (int dy = -r; dy <= r; dy++) {
				for (int dz = -r; dz <= r; dz++) {
					double d2 = dx * dx + dy * dy + dz * dz;
					// Un bord un peu irrégulier, pour que la boule ne soit pas parfaite.
					double limit = BALL_RADIUS + (random.nextFloat() - 0.5F) * 0.6F;
					if (d2 > limit * limit) {
						continue;
					}
					BlockPos pos = center.offset(dx, dy, dz);
					if (level.getBlockState(pos).getDestroySpeed(level, pos) < 0) {
						continue;
					}
					if (d2 <= 2.25) {
						core.add(pos);
					}
					level.setBlock(pos, pickShell(random, d2).defaultBlockState(), 3);
				}
			}
		}
		int ores = 0;
		if (!empty && !core.isEmpty()) {
			int wanted = MIN_ORES + random.nextInt(MAX_ORES - MIN_ORES + 1);
			java.util.Collections.shuffle(core, new java.util.Random(random.nextLong()));
			for (int i = 0; i < Math.min(wanted, core.size()); i++) {
				level.setBlock(core.get(i), MeteorContent.ASTERITE_ORE.defaultBlockState(), 3);
				ores++;
			}
		}
		// Quelques flammes autour de la boule, sur le sol du cratère.
		for (int i = 0; i < 10; i++) {
			BlockPos pos = center.offset(random.nextInt(13) - 6, 0, random.nextInt(13) - 6);
			BlockPos ground = EventSpawns.findGround(level, pos, 5);
			if (ground != null && level.getBlockState(ground).isAir() && BaseFireBlock.canBePlacedAt(level, ground, net.minecraft.core.Direction.UP)) {
				level.setBlock(ground, BaseFireBlock.getState(level, ground), 3);
			}
		}
		return ores;
	}

	private static net.minecraft.world.level.block.Block pickShell(RandomSource random, double d2) {
		float roll = random.nextFloat();
		if (d2 <= 6.25) {
			// L'intérieur est plus chaud.
			return roll < 0.35F ? MeteorContent.BURNING_METEOR_ROCK : roll < 0.9F ? MeteorContent.METEOR_ROCK : Blocks.OBSIDIAN;
		}
		if (roll < 0.62F) {
			return MeteorContent.METEOR_ROCK;
		}
		if (roll < 0.74F) {
			return MeteorContent.BURNING_METEOR_ROCK;
		}
		if (roll < 0.86F) {
			return Blocks.BASALT;
		}
		if (roll < 0.96F) {
			return Blocks.OBSIDIAN;
		}
		return Blocks.IRON_ORE;
	}

	// ------------------------------------------------------------------
	// Pour les tests
	// ------------------------------------------------------------------

	public static boolean isFalling() {
		return !FALLING.isEmpty();
	}

	public static List<Impact> impacts() {
		return List.copyOf(IMPACTS);
	}
}
