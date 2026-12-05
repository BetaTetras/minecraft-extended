package com.mcextended.reinforce;

import com.mojang.serialization.Codec;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Les 7 bonus secrets (S1 à S7). Un secret ne peut tomber que sur son type d'objet, et n'existe qu'une fois par
 * monde (voir {@link ReinforceSecrets}). Le pouvoir marche dès l'obtention ; le nom se dévoile lettre par lettre
 * avec l'usage, jusqu'à {@link #goal} (dans l'unité de {@link #unit}).
 */
public enum ReinforceSecret implements StringRepresentable {
	/** S1 plastron : un coup mortel coûte 1 niveau au lieu de tuer. Progression : morts évitées (100). */
	IMMORTEL("immortel", 100, stack -> stack.is(ItemTags.CHEST_ARMOR)),
	/** S2 pioche : casse tout instantanément, sauf la bedrock. Progression : blocs cassés. */
	DESINTEGRATEUR("desintegrateur", 5_000, stack -> stack.is(ItemTags.PICKAXES)),
	/** S3 élytres : propulsion continue sans fusée. Progression : mètres planés (20 km). */
	AILE_ANGE("aile_ange", 20_000, stack -> stack.is(Items.ELYTRA)),
	/** S4 casque : les monstres n'attaquent plus sauf si on les frappe. Progression : ticks dehors la nuit (10 nuits). */
	COURONNE("couronne", 10 * ReinforceSecrets.NIGHT_TICKS, stack -> stack.is(ItemTags.HEAD_ARMOR)),
	/** S5 jambières : vitesse qui monte en sprint. Progression : mètres sprintés (20 km). */
	ELAN("elan", 20_000, stack -> stack.is(ItemTags.LEG_ARMOR)),
	/** S6 bottes : jetpack. Progression : mètres parcourus en les portant (20 km). */
	PROPULSEUR("propulseur", 20_000, stack -> stack.is(ItemTags.FOOT_ARMOR)),
	/** S7 épée : les kills chargent des âmes, chaque clic droit en tire une en laser. Progression : monstres tués (500). */
	COLLECTEUR("collecteur", 500, stack -> stack.is(ItemTags.SWORDS));

	public static final Codec<ReinforceSecret> CODEC = StringRepresentable.fromEnum(ReinforceSecret::values);

	private final String name;
	/** Progression nécessaire pour révéler tout le nom. */
	public final int goal;
	private final Predicate<ItemStack> item;

	ReinforceSecret(String name, int goal, Predicate<ItemStack> item) {
		this.name = name;
		this.goal = goal;
		this.item = item;
	}

	public boolean matches(ItemStack stack) {
		return this.item.test(stack);
	}

	/** Le secret qui peut tomber sur cet objet, ou {@code null}. */
	public static ReinforceSecret forItem(ItemStack stack) {
		for (ReinforceSecret secret : values()) {
			if (secret.matches(stack)) {
				return secret;
			}
		}
		return null;
	}

	public static ReinforceSecret byName(String name) {
		for (ReinforceSecret secret : values()) {
			if (secret.name.equals(name.toLowerCase(Locale.ROOT))) {
				return secret;
			}
		}
		return null;
	}

	/** Nombre de lettres du nom dévoilées (sur {@code letters}) pour cette progression. */
	public int revealedLetters(int progress, int letters) {
		if (progress >= this.goal) {
			return letters;
		}
		return (int) ((long) Math.max(0, progress) * letters / this.goal);
	}

	public String translationKey() {
		return "mcextended.reinforce.secret." + this.name;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}
}
