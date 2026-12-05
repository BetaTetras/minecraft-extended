package com.mcextended.reinforce;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

/**
 * Les grades du renforcement, du pire au meilleur. Les chances sont en dixièmes de pour cent (total 1000).
 *
 * <p>La rareté des bonus dépend du grade : {@link #bonusWeights} donne les chances d'un bonus commun, rare,
 * épique et légendaire (en pour cent). Raté ne donne que des malus.
 */
public enum ReinforceGrade implements StringRepresentable {
	RATE(300, 0x555555, null),
	COMMUN(400, 0xAAAAAA, new int[] {70, 25, 4, 1}),
	RARE(180, 0x5555FF, new int[] {35, 50, 12, 3}),
	EPIQUE(80, 0xAA00AA, new int[] {15, 35, 40, 10}),
	LEGENDAIRE(35, 0xFFAA00, new int[] {5, 20, 40, 35}),
	/** Comme Légendaire ; l'effet originel assuré viendra à l'étape suivante. */
	ORIGINELLE(4, 0xDC1E28, new int[] {5, 20, 40, 35}),
	/** Comme Légendaire ; l'effet unique (ou le secret) assuré viendra à l'étape suivante. */
	UNIQUE(1, 0xFFFFFF, new int[] {5, 20, 40, 35});

	public static final Codec<ReinforceGrade> CODEC = StringRepresentable.fromEnum(ReinforceGrade::values);

	/** Chance en dixièmes de pour cent (300 = 30 %). */
	public final int weight;
	/** Couleur du nom du grade dans l'infobulle (l'Unique est en arc-en-ciel, voir le client). */
	public final int color;
	private final int[] bonusWeights;

	ReinforceGrade(int weight, int color, int[] bonusWeights) {
		this.weight = weight;
		this.color = color;
		this.bonusWeights = bonusWeights;
	}

	public static ReinforceGrade roll(RandomSource random) {
		int roll = random.nextInt(1000);
		for (ReinforceGrade grade : values()) {
			roll -= grade.weight;
			if (roll < 0) {
				return grade;
			}
		}
		return RATE;
	}

	/** Tire la rareté d'un bonus selon le tableau du grade. */
	public EffectRarity rollBonusRarity(RandomSource random) {
		int roll = random.nextInt(100);
		EffectRarity[] bonus = {EffectRarity.COMMON, EffectRarity.RARE, EffectRarity.EPIC, EffectRarity.LEGENDARY};
		for (int i = 0; i < bonus.length; i++) {
			roll -= this.bonusWeights[i];
			if (roll < 0) {
				return bonus[i];
			}
		}
		return EffectRarity.COMMON;
	}

	public boolean onlyMaluses() {
		return this.bonusWeights == null;
	}

	public String translationKey() {
		return "mcextended.reinforce.grade." + getSerializedName();
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
