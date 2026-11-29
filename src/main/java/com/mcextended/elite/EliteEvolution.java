package com.mcextended.elite;

import com.mcextended.event.EventManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Les élites évoluent : ils gagnent des points d'évolution (PE) en dévorant des filons
 * de minerai et en tuant des villageois. Assez de PE = un rang de plus.
 * Tuer un joueur, lui, fait monter d'un rang directement (voir {@link NemesisManager}).
 */
public final class EliteEvolution {
	private static final String TAG_POINTS = "mcextended.ep:";
	/** Un élite cherche du minerai à manger toutes les 2 secondes. */
	private static final int ORE_BITE_COOLDOWN = 40;

	private EliteEvolution() {
	}

	/** PE nécessaires pour passer au rang suivant : Charbon→Cuivre 10, …, Diamant→Netherite 50. */
	public static int pointsToNextRank(EliteRank rank) {
		return 10 * (rank.ordinal() + 1);
	}

	public static int getPoints(Mob mob) {
		return EliteManager.readIntTag(mob, TAG_POINTS);
	}

	public static void addPoints(ServerLevel level, Mob mob, int points) {
		EliteRank rank = EliteManager.getRank(mob);
		if (rank == null || rank == EliteRank.NETHERITE || points <= 0) {
			return;
		}
		int total = getPoints(mob) + points * EventManager.evolutionMultiplier(level);
		int needed = pointsToNextRank(rank);
		if (total >= needed) {
			EliteManager.writeTag(mob, TAG_POINTS, String.valueOf(total - needed));
			evolve(level, mob);
		} else {
			EliteManager.writeTag(mob, TAG_POINTS, String.valueOf(total));
		}
	}

	/** Fait monter l'élite d'un rang avec effets visuels et sonores, et prévient les joueurs proches. */
	public static boolean evolve(ServerLevel level, Mob mob) {
		if (!EliteManager.promote(mob)) {
			return false;
		}
		double y = mob.getY() + mob.getBbHeight() * 0.5;
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, mob.getX(), y, mob.getZ(), 40, mob.getBbWidth(), mob.getBbHeight() * 0.5, mob.getBbWidth(), 0.3);
		level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.HOSTILE, 1.5F, 0.5F);
		Component message = Component.translatable("mcextended.evolution.ranked_up", mob.getDisplayName());
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(mob) < 32 * 32) {
				player.displayClientMessage(message, true);
			}
		}
		return true;
	}

	/** Appelé régulièrement pour chaque élite chargé : s'il y a du minerai à portée, il le dévore. */
	public static long tickOreEating(ServerLevel level, Mob mob, long time, long nextBite) {
		if (time < nextBite || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			return nextBite;
		}
		BlockPos center = mob.blockPosition();
		BlockPos best = null;
		int bestValue = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -1, -2), center.offset(2, 2, 2))) {
			int value = oreValue(level.getBlockState(pos));
			if (value > bestValue) {
				bestValue = value;
				best = pos.immutable();
			}
		}
		if (best != null) {
			devour(level, mob, best);
		}
		return time + ORE_BITE_COOLDOWN;
	}

	/** Le mob dévore le bloc de minerai en {@code pos} : il se soigne et gagne des PE. Renvoie la valeur du minerai. */
	public static int devour(ServerLevel level, Mob mob, BlockPos pos) {
		BlockState ore = level.getBlockState(pos);
		int value = oreValue(ore);
		if (value <= 0) {
			return 0;
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ore), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.3, 0.3, 0.3, 0.1);
		level.destroyBlock(pos, false, mob, 512);
		level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 1.2F, 0.6F);
		mob.heal(value * 2.0F);
		addPoints(level, mob, value);
		return value;
	}

	/** Valeur en PE de chaque minerai. Les plus rares font évoluer bien plus vite. */
	public static int oreValue(BlockState state) {
		if (state.is(Blocks.ANCIENT_DEBRIS)) {
			return 12;
		}
		if (state.is(BlockTags.DIAMOND_ORES)) {
			return 8;
		}
		if (state.is(BlockTags.EMERALD_ORES)) {
			return 5;
		}
		if (state.is(BlockTags.GOLD_ORES)) {
			return 3;
		}
		if (state.is(BlockTags.IRON_ORES) || state.is(BlockTags.LAPIS_ORES) || state.is(BlockTags.REDSTONE_ORES)) {
			return 2;
		}
		if (state.is(BlockTags.COAL_ORES) || state.is(BlockTags.COPPER_ORES) || state.is(Blocks.NETHER_QUARTZ_ORE)) {
			return 1;
		}
		return 0;
	}
}
