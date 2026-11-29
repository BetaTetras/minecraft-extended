package com.mcextended.event;

import com.mcextended.elite.EliteThreat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Brèche du Nether : un portail s'ouvre tout seul près du joueur et en sortent des mobs du Nether
 * (de plus en plus dangereux avec la menace) jusqu'à ce que le joueur brise son cadre.
 */
public class BreachEvent extends WorldEvent {
	private static final int MAX_ALIVE = 14;
	private final List<BlockPos> portal = new ArrayList<>();
	private final List<BlockPos> frame = new ArrayList<>();
	private BlockPos base;
	private Direction.Axis axis;
	private long nextSpawn;

	@Override
	public String id() {
		return "breche";
	}

	@Override
	public EventTier tier() {
		return EventTier.RARE;
	}

	@Override
	protected int duration() {
		return 20 * 60 * 8;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		// Réservé aux joueurs déjà allés dans le Nether : ils ont de quoi casser l'obsidienne.
		if (!forced && !EliteThreat.hasAdvancement(player, "story/enter_the_nether")) {
			return false;
		}
		for (int attempt = 0; attempt < 15 && base == null; attempt++) {
			BlockPos pos = EventSpawns.findStandingPos(level, player.blockPosition(), 16, 26, random, 4);
			Direction.Axis candidate = random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z;
			if (pos != null && fits(pos, candidate)) {
				base = pos;
				axis = candidate;
			}
		}
		if (base == null) {
			return false;
		}
		buildPortal();
		nextSpawn = level.getGameTime() + 60;
		Vec3 center = Vec3.atCenterOf(base.above(2));
		level.playSound(null, center.x, center.y, center.z, SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, 3.0F, 0.6F);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 200, 1.5, 2.0, 1.5, 0.3);
		int distance = (int) Math.round(Math.sqrt(player.distanceToSqr(center)));
		broadcast(Component.translatable("mcextended.event.breche.start", distance, EventSpawns.direction(player.position(), center)));
		return true;
	}

	/** Le cadre fait 4 de large et 5 de haut : il faut de la place libre et un sol solide. */
	private boolean fits(BlockPos pos, Direction.Axis axis) {
		Direction along = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
		for (int w = 0; w < 4; w++) {
			BlockPos column = pos.relative(along, w);
			if (!level.getBlockState(column.below()).isSolid()) {
				return false;
			}
			for (int h = 0; h < 5; h++) {
				BlockState state = level.getBlockState(column.above(h));
				if (!state.canBeReplaced() || !state.getFluidState().isEmpty()) {
					return false;
				}
			}
		}
		return true;
	}

	private void buildPortal() {
		Direction along = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
		for (int w = 0; w < 4; w++) {
			for (int h = 0; h < 5; h++) {
				BlockPos pos = base.relative(along, w).above(h);
				boolean edge = w == 0 || w == 3 || h == 0 || h == 4;
				if (edge) {
					level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
					frame.add(pos);
				}
			}
		}
		BlockState portalState = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, axis);
		for (int w = 1; w <= 2; w++) {
			for (int h = 1; h <= 3; h++) {
				BlockPos pos = base.relative(along, w).above(h);
				level.setBlock(pos, portalState, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				portal.add(pos);
			}
		}
	}

	private boolean portalOpen() {
		for (BlockPos pos : portal) {
			if (level.getBlockState(pos).is(Blocks.NETHER_PORTAL)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (!portalOpen()) {
			finish(true, Component.translatable("mcextended.event.breche.win"));
			return;
		}
		if (time % 20 == 0) {
			retarget(player, 96);
		}
		if (time >= nextSpawn && aliveCount() < MAX_ALIVE) {
			nextSpawn = time + 80;
			int count = 1 + random.nextInt(2);
			for (int i = 0; i < count; i++) {
				spawnFromPortal(player);
			}
		}
	}

	private void spawnFromPortal(ServerPlayer player) {
		Direction along = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
		Direction front = along.getClockWise();
		BlockPos mouth = base.relative(along, 1 + random.nextInt(2)).relative(random.nextBoolean() ? front : front.getOpposite(), 3 + random.nextInt(2));
		BlockPos pos = EventSpawns.findGround(level, mouth, 3);
		if (pos == null) {
			return;
		}
		Mob mob = EventSpawns.spawn(level, pickNetherMob(), pos, player, EntitySpawnReason.TRIGGERED);
		if (mob == null) {
			return;
		}
		// Ils sont venus pour se battre : pas question de repartir par le portail.
		mob.setPortalCooldown(duration());
		if (mob instanceof NeutralMob neutral) {
			neutral.setPersistentAngerTarget(EntityReference.of(player));
			neutral.startPersistentAngerTimer();
		}
		if (random.nextFloat() < 0.25F) {
			EventSpawns.makeElite(mob, threat.rollRank(random));
		}
		level.sendParticles(ParticleTypes.PORTAL, mob.getX(), mob.getY() + 1.0, mob.getZ(), 30, 0.5, 1.0, 0.5, 0.5);
		mobs.add(mob);
	}

	private EntityType<? extends Mob> pickNetherMob() {
		double menace = threat.total();
		float roll = random.nextFloat();
		if (menace >= 60 && roll < 0.10F) {
			return EntityType.PIGLIN_BRUTE;
		}
		if (menace >= 50 && roll < 0.25F) {
			return EntityType.WITHER_SKELETON;
		}
		if (menace >= 40 && roll < 0.40F) {
			return EntityType.BLAZE;
		}
		if (roll < 0.55F) {
			return EntityType.MAGMA_CUBE;
		}
		return EntityType.ZOMBIFIED_PIGLIN;
	}

	@Override
	protected void onTimeout(ServerPlayer player) {
		// La brèche se referme d'elle-même : le portail disparaît, le cadre d'obsidienne reste.
		for (BlockPos pos : portal) {
			if (level.getBlockState(pos).is(Blocks.NETHER_PORTAL)) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
		finish(false, Component.translatable("mcextended.event.breche.timeout"));
	}

	/** En plus du butin : de quoi exploiter le Nether. */
	@Override
	protected void reward(ServerPlayer player) {
		super.reward(player);
		player.spawnAtLocation(level, new ItemStack(Items.BLAZE_ROD, 2 + random.nextInt(4)));
		player.spawnAtLocation(level, new ItemStack(Items.GOLD_INGOT, 4 + random.nextInt(6)));
	}

	public BlockPos base() {
		return base;
	}

	public List<BlockPos> portalBlocks() {
		return portal;
	}

	public List<BlockPos> frameBlocks() {
		return frame;
	}
}
