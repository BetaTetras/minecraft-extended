package com.mcextended.kraken;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Phase 2 du Calamar géant : l'île se fissure. Des crevasses partent du centre et s'ouvrent jusqu'au vide, sur toute
 * l'épaisseur de l'île. Si le calamar se rendort (tous les joueurs partis ou morts), l'île se répare ; une fois le
 * calamar vaincu, les crevasses restent.
 */
public final class KrakenCracks {
	public static final int CRACKS = 4;
	/** Les crevasses partent à 2,5 blocs du centre (le pilier central reste) et vont 4 blocs au-delà du bord. */
	public static final double START = 2.5;
	public static final double BEYOND = 4.0;
	/** Une crevasse avance d'un demi-bloc toutes les 3 ticks : environ 4 s pour atteindre le vide. */
	private static final double STEP = 0.5;
	private static final int STEP_TICKS = 3;
	/** Hauteur creusée : du dessus de la plateforme jusque sous l'île. */
	private static final int ABOVE = 4;
	private static final int BELOW = 27;

	private record Removed(BlockPos pos, BlockState state) {
		static final Codec<Removed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Removed::pos),
				BlockState.CODEC.fieldOf("state").forGetter(Removed::state)
		).apply(instance, Removed::new));
	}

	/** Une crevasse en train de s'ouvrir : sa direction (qui dévie un peu) et la distance au centre déjà atteinte. */
	private static final class Head {
		double angle;
		double distance = START;

		Head(double angle) {
			this.angle = angle;
		}
	}

	private final List<Removed> removed = new ArrayList<>();
	private final List<Head> heads = new ArrayList<>();
	private int ticks;

	/** Lance les crevasses depuis le centre. */
	public void start(RandomSource random) {
		heads.clear();
		double base = random.nextDouble() * Math.PI * 2.0;
		for (int i = 0; i < CRACKS; i++) {
			heads.add(new Head(base + i * Math.PI * 2.0 / CRACKS + (random.nextDouble() - 0.5) * 0.6));
		}
		ticks = 0;
	}

	public boolean isCracked() {
		return !removed.isEmpty();
	}

	/** Fait avancer les crevasses ouvertes. */
	public void tick(ServerLevel level, BlockPos floor, double radius, RandomSource random) {
		if (heads.isEmpty() || ++ticks % STEP_TICKS != 0) {
			return;
		}
		Vec3 c = Vec3.atBottomCenterOf(floor);
		for (var it = heads.iterator(); it.hasNext();) {
			Head head = it.next();
			head.angle += (random.nextDouble() - 0.5) * 0.25;
			head.distance += STEP;
			double x = c.x + Math.cos(head.angle) * head.distance;
			double z = c.z + Math.sin(head.angle) * head.distance;
			BlockPos column = BlockPos.containing(x, floor.getY(), z);
			boolean opened = open(level, column);
			// Plus loin du centre, la crevasse s'élargit.
			if (head.distance > radius * 0.45 && random.nextFloat() < 0.6F) {
				double side = head.angle + Math.PI / 2.0 * (random.nextBoolean() ? 1 : -1);
				opened |= open(level, BlockPos.containing(x + Math.cos(side), floor.getY(), z + Math.sin(side)));
			}
			if (opened && random.nextFloat() < 0.5F) {
				level.playSound(null, x, floor.getY() + 1, z, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.6F, 0.5F + random.nextFloat() * 0.2F);
			}
			if (head.distance >= radius + BEYOND) {
				it.remove();
			}
		}
		if (heads.isEmpty()) {
			level.playSound(null, c.x, c.y + 1.0, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0F, 0.4F);
		}
	}

	/** Creuse une colonne de haut en bas ; vrai si au moins un bloc est tombé. */
	private boolean open(ServerLevel level, BlockPos column) {
		boolean opened = false;
		for (int dy = ABOVE; dy >= -BELOW; dy--) {
			BlockPos pos = column.offset(0, dy, 0);
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || level.getBlockEntity(pos) != null || state.getDestroySpeed(level, pos) < 0.0F) {
				continue;
			}
			removed.add(new Removed(pos.immutable(), state));
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			if (dy >= -1) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
						12, 0.4, 0.4, 0.4, 0.1);
			}
			opened = true;
		}
		return opened;
	}

	/** L'île se referme : chaque bloc retiré reprend sa place. */
	public void restore(ServerLevel level) {
		heads.clear();
		for (int i = removed.size() - 1; i >= 0; i--) {
			Removed block = removed.get(i);
			if (level.getBlockState(block.pos()).isAir()) {
				level.setBlock(block.pos(), block.state(), Block.UPDATE_CLIENTS);
			}
		}
		removed.clear();
	}

	/** Le combat est gagné : les crevasses restent pour toujours. */
	public void forget() {
		heads.clear();
		removed.clear();
	}

	public void save(ValueOutput output) {
		if (!removed.isEmpty()) {
			output.store("Cracks", Removed.CODEC.listOf(), new ArrayList<>(removed));
		}
	}

	public void load(ValueInput input) {
		removed.clear();
		removed.addAll(input.read("Cracks", Removed.CODEC.listOf()).orElse(List.of()));
	}
}
