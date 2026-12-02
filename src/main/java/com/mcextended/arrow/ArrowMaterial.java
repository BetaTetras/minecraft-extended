package com.mcextended.arrow;

/**
 * Les matériaux des flèches et leurs effets. Une flèche normale fait 2 de dégâts de base (multipliés par
 * la vitesse : environ 6 à pleine puissance).
 */
public enum ArrowMaterial {
	/** Un peu plus de dégâts ; pendant un orage, forte chance d'appeler la foudre sur la cible. */
	COPPER("copper", 2.5, false),
	/** +1 de dégâts, et la flèche passe à travers les boucliers. */
	IRON("iron", 3.0, false),
	/** Les créatures tuées lâchent deux fois plus d'expérience. */
	GOLD("gold", 2.0, false),
	/** Ignore environ la moitié de l'armure de la cible. */
	DIAMOND("diamond", 2.0, false),
	/** Beaucoup plus de dégâts, mais se brise toujours à l'impact. */
	RUBY("ruby", 4.0, false),
	/** Ne brûle pas, et met le feu à la cible. */
	NETHERITE("netherite", 2.0, true),
	/** Assomme la cible un court instant (moitié moins pour un boss). */
	ASTERITE("asterite", 2.0, true);

	private final String name;
	private final double baseDamage;
	private final boolean fireImmune;

	ArrowMaterial(String name, double baseDamage, boolean fireImmune) {
		this.name = name;
		this.baseDamage = baseDamage;
		this.fireImmune = fireImmune;
	}

	/** Nom utilisé dans les identifiants : {@code iron} → {@code iron_arrow}, {@code iron_arrowhead}. */
	public String id() {
		return name;
	}

	public double baseDamage() {
		return baseDamage;
	}

	public boolean fireImmune() {
		return fireImmune;
	}
}
