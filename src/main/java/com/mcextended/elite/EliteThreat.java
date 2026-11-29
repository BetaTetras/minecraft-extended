package com.mcextended.elite;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Calcule le niveau de menace (0 à 100) à un endroit donné.
 *
 * <p>Plus la menace est haute, plus les monstres ont de chances d'être élites
 * et plus les rangs élevés deviennent possibles. La menace monte avec :
 * <ul>
 *   <li>le nombre de jours écoulés dans le monde (max +35) ;</li>
 *   <li>la difficulté régionale : plus tu passes de temps dans une zone, plus elle devient dangereuse (max +15) ;</li>
 *   <li>la dimension : Nether +10, End +20 ;</li>
 *   <li>la progression du joueur le plus proche (max +30) ;</li>
 *   <li>la difficulté du jeu : Facile −10, Difficile +10.</li>
 * </ul>
 */
public final class EliteThreat {
	/** Progression du joueur : succès vanilla → bonus de menace. */
	private static final String[][] MILESTONES = {
			{"story/enter_the_nether", "5"},
			{"story/mine_diamond", "5"},
			{"end/kill_dragon", "15"},
			{"nether/create_beacon", "5"},
	};

	private static final double BASE_ELITE_CHANCE = 0.04;
	private static final double ELITE_CHANCE_PER_THREAT = 0.0021;
	/** À quel point la menace pousse le tirage vers les rangs élevés. */
	private static final double HIGH_RANK_SHIFT = 0.8;

	private EliteThreat() {
	}

	public record Result(double days, double regional, double dimension, double progression, double difficulty, double total) {
		/** Probabilité qu'un monstre qui apparaît devienne élite. */
		public double eliteChance() {
			return BASE_ELITE_CHANCE + total * ELITE_CHANCE_PER_THREAT;
		}

		/** Probabilité de chaque rang, sachant que le monstre est élite. */
		public Map<EliteRank, Double> rankChances() {
			Map<EliteRank, Double> weights = new EnumMap<>(EliteRank.class);
			double sum = 0;
			for (EliteRank rank : EliteRank.values()) {
				if (total >= rank.minThreat()) {
					double weight = rank.weight() * (1.0 + total / 100.0 * rank.ordinal() * HIGH_RANK_SHIFT);
					weights.put(rank, weight);
					sum += weight;
				}
			}
			for (Map.Entry<EliteRank, Double> entry : weights.entrySet()) {
				entry.setValue(entry.getValue() / sum);
			}
			return weights;
		}

		public EliteRank rollRank(RandomSource random) {
			double roll = random.nextDouble();
			EliteRank last = EliteRank.CHARBON;
			for (Map.Entry<EliteRank, Double> entry : rankChances().entrySet()) {
				last = entry.getKey();
				roll -= entry.getValue();
				if (roll < 0) {
					return last;
				}
			}
			return last;
		}
	}

	public static Result compute(ServerLevel level, BlockPos pos, DifficultyInstance difficultyInstance) {
		long dayCount = level.getDayTime() / 24000L;
		double days = Math.min(35.0, dayCount * 1.25);
		double regional = 15.0 * difficultyInstance.getSpecialMultiplier();

		double dimension = 0;
		if (level.dimension() == Level.NETHER) {
			dimension = 10;
		} else if (level.dimension() == Level.END) {
			dimension = 20;
		}

		double progression = 0;
		// Les mobs créés avec un nouveau chunk le sont hors du thread principal : on n'y lit pas les succès des joueurs.
		Player player = level.getServer().isSameThread()
				? level.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 256.0, false)
				: null;
		if (player instanceof ServerPlayer serverPlayer) {
			progression = progression(level, serverPlayer);
		}

		double difficulty = switch (level.getDifficulty()) {
			case EASY -> -10;
			case HARD -> 10;
			default -> 0;
		};

		double total = Math.max(0, Math.min(100, days + regional + dimension + progression + difficulty));
		return new Result(days, regional, dimension, progression, difficulty, total);
	}

	private static double progression(ServerLevel level, ServerPlayer player) {
		double bonus = 0;
		for (String[] milestone : MILESTONES) {
			if (hasAdvancement(player, milestone[0])) {
				bonus += Double.parseDouble(milestone[1]);
			}
		}
		return bonus;
	}

	/** Le joueur a-t-il ce succès vanilla (ex. « end/kill_dragon ») ? */
	public static boolean hasAdvancement(ServerPlayer player, String path) {
		AdvancementHolder advancement = player.level().getServer().getAdvancements().get(Identifier.withDefaultNamespace(path));
		return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
	}
}
