package com.mcextended.reinforce;

import net.minecraft.util.RandomSource;

/** Rareté d'un effet de renforcement : 4 niveaux de bonus, 3 niveaux de malus. */
public enum EffectRarity {
	COMMON(false),
	RARE(false),
	EPIC(false),
	LEGENDARY(false),
	MALUS_LIGHT(true),
	MALUS_MEDIUM(true),
	MALUS_SEVERE(true);

	public final boolean malus;

	EffectRarity(boolean malus) {
		this.malus = malus;
	}

	/** Malus : léger 60 %, moyen 30 %, grave 10 %. */
	public static EffectRarity rollMalus(RandomSource random) {
		int roll = random.nextInt(100);
		return roll < 60 ? MALUS_LIGHT : roll < 90 ? MALUS_MEDIUM : MALUS_SEVERE;
	}
}
