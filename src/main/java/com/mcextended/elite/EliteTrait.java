package com.mcextended.elite;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Shulker;

/** Traits spéciaux tirés au hasard pour les élites de rang Fer et plus. */
public enum EliteTrait {
	/** Se soigne de 50 % des dégâts infligés. */
	VAMPIRIQUE("vampirique", ChatFormatting.DARK_RED),
	/** Explose 1,5 seconde après sa mort. */
	EXPLOSIF("explosif", ChatFormatting.RED),
	/** Met le feu à ses cibles. */
	ENFLAMME("enflamme", ChatFormatting.GOLD),
	/** Ralentit fortement ses cibles. */
	GLACIAL("glacial", ChatFormatting.AQUA),
	/** Empoisonne ses cibles (Wither à partir du rang Diamant). */
	TOXIQUE("toxique", ChatFormatting.DARK_GREEN),
	/** Appelle des renforts quand il a une cible. */
	INVOCATEUR("invocateur", ChatFormatting.DARK_PURPLE),
	/** Se téléporte à côté de sa cible quand elle s'éloigne. */
	TELEPORTEUR("teleporteur", ChatFormatting.LIGHT_PURPLE),
	/** Renvoie 30 % des dégâts de mêlée reçus. */
	EPINEUX("epineux", ChatFormatting.GREEN),
	/** Régénère 2 % de ses PV max par seconde. */
	REGENERANT("regenerant", ChatFormatting.YELLOW),
	/** +30 % de vitesse. */
	RAPIDE("rapide", ChatFormatting.WHITE),
	/** +6 armure, +50 % de résistance au recul. */
	BLINDE("blinde", ChatFormatting.GRAY);

	private final String id;
	private final ChatFormatting color;

	EliteTrait(String id, ChatFormatting color) {
		this.id = id;
		this.color = color;
	}

	public String id() {
		return id;
	}

	public ChatFormatting color() {
		return color;
	}

	public String translationKey() {
		return "mcextended.trait." + id;
	}

	/** Certains traits n'ont pas de sens sur certains mobs (un shulker rapide, un ghast téléporteur…). */
	public boolean canApplyTo(Mob mob) {
		return switch (this) {
			case RAPIDE -> !(mob instanceof Shulker);
			case INVOCATEUR -> !(mob instanceof Shulker);
			case TELEPORTEUR -> !(mob instanceof Shulker || mob instanceof EnderMan || mob instanceof Ghast || mob instanceof Phantom);
			default -> true;
		};
	}

	/** Tire {@code count} traits différents compatibles avec ce mob. */
	public static List<EliteTrait> roll(Mob mob, int count, RandomSource random) {
		return roll(mob, count, random, List.of());
	}

	/** Pareil, en excluant les traits que le mob a déjà. */
	public static List<EliteTrait> roll(Mob mob, int count, RandomSource random, Collection<EliteTrait> exclude) {
		List<EliteTrait> pool = new ArrayList<>();
		for (EliteTrait trait : values()) {
			if (trait.canApplyTo(mob) && !exclude.contains(trait)) {
				pool.add(trait);
			}
		}
		List<EliteTrait> result = new ArrayList<>();
		for (int i = 0; i < count && !pool.isEmpty(); i++) {
			result.add(pool.remove(random.nextInt(pool.size())));
		}
		result.sort(Comparator.naturalOrder());
		return result;
	}

	public static EliteTrait byId(String id) {
		for (EliteTrait trait : values()) {
			if (trait.id.equals(id)) {
				return trait;
			}
		}
		return null;
	}
}
