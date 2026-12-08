package com.mcextended.reinforce;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Le tirage d'un renforcement, pur hasard :
 * <ol>
 *   <li>le grade ({@link ReinforceGrade#roll}) ;</li>
 *   <li>le nombre d'effets : 1 → 30 %, 2 → 30 %, 3 → 20 %, 4 → 13 %, 5 → 7 % ;</li>
 *   <li>pour chaque effet : 1 chance sur 4 d'être un malus (Raté : que des malus) ; malus léger 60 %,
 *       moyen 30 %, grave 10 % ; rareté des bonus selon le grade ;</li>
 *   <li>un effet au hasard de cette rareté, compatible avec l'objet, jamais deux fois le même. S'il n'en
 *       reste aucun de cette rareté, on prend la rareté la plus proche (d'abord en dessous).</li>
 * </ol>
 */
public final class ReinforceRoll {
	/** Chances d'avoir 1, 2, 3, 4 ou 5 effets (en pour cent). */
	static final int[] COUNT_WEIGHTS = {30, 30, 20, 13, 7};
	/** Chance qu'un effet soit un malus (hors Raté) : 1 sur 4. */
	static final int MALUS_ONE_IN = 4;

	private ReinforceRoll() {
	}

	public static Reinforcement roll(RandomSource random, ItemStack stack) {
		return roll(random, stack, ReinforceGrade.roll(random));
	}

	/** Le tirage avec un grade imposé (commande de test). */
	public static Reinforcement roll(RandomSource random, ItemStack stack, ReinforceGrade grade) {
		int count = rollCount(random);
		List<ReinforceEffect> pool = ReinforceEffect.compatible(stack);
		List<ReinforceEffect> chosen = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			boolean malus = grade.onlyMaluses() || random.nextInt(MALUS_ONE_IN) == 0;
			EffectRarity rarity = malus ? EffectRarity.rollMalus(random) : grade.rollBonusRarity(random);
			ReinforceEffect effect = pick(random, pool, chosen, rarity);
			if (effect != null) {
				chosen.add(effect);
			}
		}
		// TODO étape suivante : ORIGINELLE ajoute un effet originel assuré, UNIQUE un effet unique (ou, une fois
		// sur 10 si l'objet en a un, le secret). Pour l'instant, ces grades ont seulement les bonus de base.
		return Reinforcement.of(grade, chosen);
	}

	static int rollCount(RandomSource random) {
		int roll = random.nextInt(100);
		for (int i = 0; i < COUNT_WEIGHTS.length; i++) {
			roll -= COUNT_WEIGHTS[i];
			if (roll < 0) {
				return i + 1;
			}
		}
		return 1;
	}

	private static ReinforceEffect pick(RandomSource random, List<ReinforceEffect> pool, List<ReinforceEffect> chosen, EffectRarity wanted) {
		for (EffectRarity rarity : nearest(wanted)) {
			List<ReinforceEffect> candidates = new ArrayList<>();
			for (ReinforceEffect effect : pool) {
				if (effect.rarity == rarity && !chosen.contains(effect)) {
					candidates.add(effect);
				}
			}
			if (!candidates.isEmpty()) {
				return candidates.get(random.nextInt(candidates.size()));
			}
		}
		return null;
	}

	/** Les raretés du même genre (bonus ou malus), de la plus proche à la plus lointaine, d'abord en dessous. */
	private static List<EffectRarity> nearest(EffectRarity wanted) {
		List<EffectRarity> same = new ArrayList<>();
		for (EffectRarity rarity : EffectRarity.values()) {
			if (rarity.malus == wanted.malus) {
				same.add(rarity);
			}
		}
		int index = same.indexOf(wanted);
		List<EffectRarity> order = new ArrayList<>();
		order.add(wanted);
		for (int distance = 1; distance < same.size(); distance++) {
			if (index - distance >= 0) {
				order.add(same.get(index - distance));
			}
			if (index + distance < same.size()) {
				order.add(same.get(index + distance));
			}
		}
		return order;
	}
}
