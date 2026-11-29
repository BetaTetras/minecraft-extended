package com.mcextended.event;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Infestation : des nids (pierre infestée entourée de toiles) apparaissent autour du joueur et
 * crachent des insectes (poissons d'argent, araignées, araignées venimeuses, endermites).
 * La roche alentour se truffe de blocs infestés. Détruire tous les nids met fin à l'infestation.
 */
public class InfestationEvent extends WorldEvent {
	private static final int MAX_INSECTS = 24;
	private final List<BlockPos> nests = new ArrayList<>();
	private final List<BlockPos> destroyed = new ArrayList<>();
	private long nextWave;

	@Override
	public String id() {
		return "infestation";
	}

	@Override
	public EventTier tier() {
		return EventTier.COMMUN;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		int nestCount = Math.min(4, 2 + (int) (threat.total() / 35));
		for (int i = 0; i < nestCount; i++) {
			BlockPos pos = EventSpawns.findStandingPos(level, player.blockPosition(), 8, 16, random, 20);
			if (pos != null && !nests.contains(pos)) {
				buildNest(pos);
				nests.add(pos);
			}
		}
		if (nests.isEmpty()) {
			return false;
		}
		EventSpawns.infestRock(level, player.blockPosition(), 6, 0.15F, random);
		for (BlockPos nest : nests) {
			for (int i = 0; i < 3; i++) {
				spawnInsect(player, nest, EntityType.SILVERFISH);
			}
		}
		nextWave = level.getGameTime() + 120;
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.HOSTILE, 2.0F, 0.5F);
		broadcast(Component.translatable("mcextended.event.infestation.start", nests.size()));
		return true;
	}

	/** Un nid : un bloc de pierre infestée, entouré de toiles d'araignée. */
	private void buildNest(BlockPos pos) {
		level.setBlockAndUpdate(pos, Blocks.INFESTED_COBBLESTONE.defaultBlockState());
		for (Direction direction : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP}) {
			BlockPos web = pos.relative(direction);
			if (level.getBlockState(web).canBeReplaced() && level.getBlockState(web).getFluidState().isEmpty()) {
				level.setBlockAndUpdate(web, Blocks.COBWEB.defaultBlockState());
			}
		}
		level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 15, 0.6, 0.6, 0.6, 0.02);
	}

	private boolean isNestAlive(BlockPos pos) {
		return level.getBlockState(pos).getBlock() instanceof InfestedBlock;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		for (BlockPos nest : nests) {
			if (!destroyed.contains(nest) && !isNestAlive(nest)) {
				destroyed.add(nest);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()),
						nest.getX() + 0.5, nest.getY() + 0.5, nest.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.1);
				broadcast(Component.translatable("mcextended.event.infestation.nest_destroyed", nests.size() - destroyed.size()));
			}
		}
		if (destroyed.size() == nests.size()) {
			finish(true, Component.translatable("mcextended.event.infestation.win"));
			return;
		}
		if (time % 20 == 0) {
			retarget(player, 64);
		}
		if (time >= nextWave) {
			nextWave = time + 120;
			for (BlockPos nest : nests) {
				if (!destroyed.contains(nest) && aliveCount() < MAX_INSECTS) {
					int wave = 1 + random.nextInt(2);
					for (int i = 0; i < wave; i++) {
						spawnInsect(player, nest, pickInsect());
					}
				}
			}
		}
	}

	private EntityType<? extends Mob> pickInsect() {
		double menace = threat.total();
		float roll = random.nextFloat();
		if (menace >= 50 && roll < 0.10F) {
			return EntityType.ENDERMITE;
		}
		if (menace >= 25 && roll < 0.30F) {
			return EntityType.CAVE_SPIDER;
		}
		if (roll < 0.55F) {
			return EntityType.SPIDER;
		}
		return EntityType.SILVERFISH;
	}

	private void spawnInsect(ServerPlayer player, BlockPos nest, EntityType<? extends Mob> type) {
		BlockPos pos = EventSpawns.findStandingPos(level, nest, 1, 3, random, 6);
		if (pos == null) {
			return;
		}
		// Les insectes peuvent être élites comme n'importe quel monstre.
		Mob insect = EventSpawns.spawn(level, type, pos, player, EntitySpawnReason.NATURAL);
		if (insect != null) {
			mobs.add(insect);
		}
	}

	@Override
	protected float progress(long time) {
		return nests.isEmpty() ? 0 : (float) (nests.size() - destroyed.size()) / nests.size();
	}

	@Override
	protected Component barTitle() {
		return Component.translatable("mcextended.event.infestation.bar", nests.size() - destroyed.size());
	}

	@Override
	protected void onTimeout(ServerPlayer player) {
		// Les nids non détruits finissent d'éclore dans une dernière vague, puis l'infestation s'endort.
		for (BlockPos nest : nests) {
			if (!destroyed.contains(nest)) {
				for (int i = 0; i < 3; i++) {
					spawnInsect(player, nest, pickInsect());
				}
			}
		}
		finish(false, Component.translatable("mcextended.event.infestation.timeout"));
	}

	public List<BlockPos> nests() {
		return nests;
	}

	public Vec3 firstNest() {
		return nests.isEmpty() ? null : Vec3.atCenterOf(nests.getFirst());
	}
}
