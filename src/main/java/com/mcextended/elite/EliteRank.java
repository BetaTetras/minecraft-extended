package com.mcextended.elite;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Les rangs des mobs élites, du plus faible au plus dangereux.
 *
 * <p>Tout l'équilibrage des rangs est ici : modifie les chiffres pour rendre
 * les élites plus ou moins durs.
 */
public enum EliteRank {
	//        id           couleur   menace  poids  PV     dégâts vitesse armure solidité recul  taille traits
	CHARBON  ("charbon",   0x6B6B6B,  0,     100,   0.20,  0.10,  0.00,   1,     0,       0.00,  1.00,  0),
	CUIVRE   ("cuivre",    0xE07B4F,  8,      60,   0.40,  0.20,  0.03,   2,     0,       0.10,  1.00,  0),
	FER      ("fer",       0xD8D8D8, 18,      40,   0.75,  0.35,  0.05,   3,     0,       0.20,  1.05,  1),
	OR       ("or",        0xFFD83D, 30,      25,   1.25,  0.50,  0.08,   4,     0,       0.30,  1.10,  1),
	DIAMANT  ("diamant",   0x4EE2EC, 45,      14,   2.00,  0.80,  0.12,   6,     1,       0.50,  1.15,  2),
	NETHERITE("netherite", 0xC0392B, 60,       4,   3.50,  1.20,  0.15,   8,     2,       0.80,  1.30,  3);

	private final String id;
	private final int color;
	private final int minThreat;
	private final int weight;
	private final double healthBonus;
	private final double damageBonus;
	private final double speedBonus;
	private final double armor;
	private final double toughness;
	private final double knockbackResistance;
	private final double scale;
	private final int traitCount;

	EliteRank(String id, int color, int minThreat, int weight, double healthBonus, double damageBonus,
			double speedBonus, double armor, double toughness, double knockbackResistance, double scale, int traitCount) {
		this.id = id;
		this.color = color;
		this.minThreat = minThreat;
		this.weight = weight;
		this.healthBonus = healthBonus;
		this.damageBonus = damageBonus;
		this.speedBonus = speedBonus;
		this.armor = armor;
		this.toughness = toughness;
		this.knockbackResistance = knockbackResistance;
		this.scale = scale;
		this.traitCount = traitCount;
	}

	/** Identifiant utilisé dans les tags d'entité et les commandes. */
	public String id() {
		return id;
	}

	/** Couleur RGB du rang (nom affiché au-dessus du mob). */
	public int color() {
		return color;
	}

	/** Niveau de menace minimum pour que ce rang puisse apparaître. */
	public int minThreat() {
		return minThreat;
	}

	/** Poids de base dans le tirage du rang (plus c'est haut, plus c'est fréquent). */
	public int weight() {
		return weight;
	}

	/** +X % de points de vie (0.75 = +75 %). */
	public double healthBonus() {
		return healthBonus;
	}

	/** +X % de dégâts (mêlée, projectiles et explosions). */
	public double damageBonus() {
		return damageBonus;
	}

	/** +X % de vitesse de déplacement. */
	public double speedBonus() {
		return speedBonus;
	}

	/** Points d'armure ajoutés. */
	public double armor() {
		return armor;
	}

	/** Solidité d'armure ajoutée. */
	public double toughness() {
		return toughness;
	}

	/** Résistance au recul ajoutée (1.0 = insensible au recul). */
	public double knockbackResistance() {
		return knockbackResistance;
	}

	/** Taille du mob (1.30 = 30 % plus grand). */
	public double scale() {
		return scale;
	}

	/** Nombre de traits spéciaux tirés au hasard. */
	public int traitCount() {
		return traitCount;
	}

	public String translationKey() {
		return "mcextended.rank." + id;
	}

	public boolean isAtLeast(EliteRank other) {
		return ordinal() >= other.ordinal();
	}

	/** Casque porté par les mobs humanoïdes : permet de reconnaître le rang d'un coup d'œil. */
	public ItemStack createHelmet() {
		return switch (this) {
			case CHARBON -> {
				ItemStack helmet = new ItemStack(Items.LEATHER_HELMET);
				helmet.set(DataComponents.DYED_COLOR, new DyedItemColor(0x262626));
				yield helmet;
			}
			case CUIVRE -> new ItemStack(Items.COPPER_HELMET);
			case FER -> new ItemStack(Items.IRON_HELMET);
			case OR -> new ItemStack(Items.GOLDEN_HELMET);
			case DIAMANT -> new ItemStack(Items.DIAMOND_HELMET);
			case NETHERITE -> new ItemStack(Items.NETHERITE_HELMET);
		};
	}

	public static EliteRank byId(String id) {
		for (EliteRank rank : values()) {
			if (rank.id.equals(id)) {
				return rank;
			}
		}
		return null;
	}
}
