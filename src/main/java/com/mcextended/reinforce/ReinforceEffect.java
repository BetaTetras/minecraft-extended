package com.mcextended.reinforce;

import com.mcextended.MinecraftExtended;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Les effets du renforcement (codes B = bonus et M = malus de la conception, docs du 6 décembre 2026).
 *
 * <p>Étape 1 : seulement les effets qui se font avec la durabilité max et des modificateurs d'attributs
 * (plus « Mou », qui retire le recul). Pour ajouter un effet : une ligne ici (rareté, type d'objet, ce qu'il
 * change), son nom et sa description dans les fichiers de langue, et, s'il ne passe pas par les attributs,
 * son code ailleurs (qui teste {@link Reinforcement#has}). Seuls les effets de cette liste peuvent être tirés.
 */
public enum ReinforceEffect {
	// --- Tous les objets : durabilité ---
	DURABLE("B1", EffectRarity.COMMON, EffectCategory.ALL, 100),
	ROBUSTE("B4", EffectRarity.RARE, EffectCategory.ALL, 250),
	INCREVABLE("B7", EffectRarity.EPIC, EffectCategory.ALL, 500),
	INUSABLE("B9", EffectRarity.LEGENDARY, EffectCategory.ALL, 1000),
	FRAGILE("M1", EffectRarity.MALUS_LIGHT, EffectCategory.ALL, -100),
	FRIABLE("M5", EffectRarity.MALUS_MEDIUM, EffectCategory.ALL, -250),
	MAUDIT("M8", EffectRarity.MALUS_SEVERE, EffectCategory.ALL, -500),

	// --- Armes ---
	AIGUISE("B11", EffectRarity.COMMON, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_DAMAGE, 1)),
	VIF("B12", EffectRarity.COMMON, EffectCategory.WEAPON, Bonus.percent(Attributes.ATTACK_SPEED, 0.05)),
	LOURD("B13", EffectRarity.COMMON, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_KNOCKBACK, 0.5)),
	TRANCHANT("B16", EffectRarity.RARE, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_DAMAGE, 2)),
	VELOCE("B21", EffectRarity.RARE, EffectCategory.WEAPON, Bonus.percent(Attributes.ATTACK_SPEED, 0.10)),
	BRUTAL("B22", EffectRarity.EPIC, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_DAMAGE, 3)),
	MASSACREUR("B28", EffectRarity.LEGENDARY, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_DAMAGE, 5)),
	EMOUSSE("M10", EffectRarity.MALUS_LIGHT, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_DAMAGE, -1)),
	LENT("M11", EffectRarity.MALUS_LIGHT, EffectCategory.WEAPON, Bonus.percent(Attributes.ATTACK_SPEED, -0.05)),
	/** Aucun recul : géré par {@code ReinforceKnockbackMixin} et {@code ReinforcePlayerMixin}. */
	MOU("M12", EffectRarity.MALUS_LIGHT, EffectCategory.WEAPON),
	EBRECHE("M13", EffectRarity.MALUS_MEDIUM, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_DAMAGE, -2)),
	BRISE("M16", EffectRarity.MALUS_SEVERE, EffectCategory.WEAPON, Bonus.add(Attributes.ATTACK_DAMAGE, -3)),

	// --- Outils ---
	RAPIDE("B38", EffectRarity.COMMON, EffectCategory.TOOL, Bonus.percent(Attributes.BLOCK_BREAK_SPEED, 0.10)),
	PRATIQUE("B39", EffectRarity.COMMON, EffectCategory.TOOL, Bonus.add(Attributes.BLOCK_INTERACTION_RANGE, 0.5)),
	TRES_RAPIDE("B41", EffectRarity.RARE, EffectCategory.TOOL, Bonus.percent(Attributes.BLOCK_BREAK_SPEED, 0.20)),
	FULGURANT("B45", EffectRarity.EPIC, EffectCategory.TOOL, Bonus.percent(Attributes.BLOCK_BREAK_SPEED, 0.35)),
	INSTANTANE("B49", EffectRarity.LEGENDARY, EffectCategory.TOOL, Bonus.percent(Attributes.BLOCK_BREAK_SPEED, 0.60)),
	POUSSIF("M19", EffectRarity.MALUS_LIGHT, EffectCategory.TOOL, Bonus.percent(Attributes.BLOCK_BREAK_SPEED, -0.15)),
	COURT("M20", EffectRarity.MALUS_LIGHT, EffectCategory.TOOL, Bonus.add(Attributes.BLOCK_INTERACTION_RANGE, -0.5)),
	PESANT("M21", EffectRarity.MALUS_MEDIUM, EffectCategory.TOOL, Bonus.percent(Attributes.BLOCK_BREAK_SPEED, -0.30)),

	// --- Armure ---
	RENFORCE("B51", EffectRarity.COMMON, EffectCategory.ARMOR, Bonus.add(Attributes.ARMOR, 1)),
	ANCRE("B52", EffectRarity.COMMON, EffectCategory.ARMOR, Bonus.add(Attributes.KNOCKBACK_RESISTANCE, 0.05)),
	BLINDE("B56", EffectRarity.RARE, EffectCategory.ARMOR, Bonus.add(Attributes.ARMOR, 2)),
	SOLIDE("B57", EffectRarity.RARE, EffectCategory.ARMOR, Bonus.add(Attributes.ARMOR_TOUGHNESS, 1)),
	BASTION("B61", EffectRarity.EPIC, EffectCategory.ARMOR, Bonus.add(Attributes.ARMOR, 3)),
	AGILE("B62", EffectRarity.EPIC, EffectCategory.ARMOR, Bonus.percent(Attributes.MOVEMENT_SPEED, 0.05)),
	VITALITE("B66", EffectRarity.LEGENDARY, EffectCategory.ARMOR, Bonus.add(Attributes.MAX_HEALTH, 2)),
	FORTERESSE("B67", EffectRarity.LEGENDARY, EffectCategory.ARMOR,
			Bonus.add(Attributes.ARMOR, 2), Bonus.add(Attributes.ARMOR_TOUGHNESS, 2)),
	FISSURE("M25", EffectRarity.MALUS_LIGHT, EffectCategory.ARMOR, Bonus.add(Attributes.ARMOR, -1)),
	LOURD_ARMURE("M28", EffectRarity.MALUS_MEDIUM, EffectCategory.ARMOR, Bonus.percent(Attributes.MOVEMENT_SPEED, -0.05)),
	ENCOMBRANT("M31", EffectRarity.MALUS_SEVERE, EffectCategory.ARMOR, Bonus.percent(Attributes.MOVEMENT_SPEED, -0.10)),
	FAIBLE("M33", EffectRarity.MALUS_SEVERE, EffectCategory.ARMOR, Bonus.add(Attributes.MAX_HEALTH, -2));

	private static final Map<Identifier, ReinforceEffect> BY_ID = new HashMap<>();

	static {
		for (ReinforceEffect effect : values()) {
			BY_ID.put(effect.id, effect);
		}
	}

	/** Code de la conception (B1, M12…), pour s'y retrouver. */
	public final String code;
	public final Identifier id;
	public final EffectRarity rarity;
	public final EffectCategory category;
	/** Durabilité max en plus (ou en moins). */
	public final int durability;
	/** Modificateurs d'attributs ajoutés à ceux de l'objet, dans l'emplacement où il se porte. */
	public final List<Bonus> attributes;

	ReinforceEffect(String code, EffectRarity rarity, EffectCategory category, int durability) {
		this(code, rarity, category, durability, new Bonus[0]);
	}

	ReinforceEffect(String code, EffectRarity rarity, EffectCategory category, Bonus... attributes) {
		this(code, rarity, category, 0, attributes);
	}

	ReinforceEffect(String code, EffectRarity rarity, EffectCategory category, int durability, Bonus... attributes) {
		this.code = code;
		this.id = MinecraftExtended.id(name().toLowerCase(Locale.ROOT));
		this.rarity = rarity;
		this.category = category;
		this.durability = durability;
		this.attributes = List.of(attributes);
	}

	public static ReinforceEffect byId(Identifier id) {
		return BY_ID.get(id);
	}

	/** Les effets qui peuvent aller sur cet objet. */
	public static List<ReinforceEffect> compatible(ItemStack stack) {
		List<ReinforceEffect> list = new ArrayList<>();
		boolean[] matches = new boolean[EffectCategory.values().length];
		for (EffectCategory category : EffectCategory.values()) {
			matches[category.ordinal()] = category.matches(stack);
		}
		for (ReinforceEffect effect : values()) {
			if (matches[effect.category.ordinal()]) {
				list.add(effect);
			}
		}
		return list;
	}

	public boolean isMalus() {
		return this.rarity.malus;
	}

	public String translationKey() {
		return "mcextended.reinforce.effect." + this.id.getPath();
	}

	/** Le nom du modificateur d'attribut, propre à l'effet et à l'emplacement (deux pièces d'armure ne s'écrasent pas). */
	public Identifier modifierId(String slot, int index) {
		return MinecraftExtended.id("reinforce/" + this.id.getPath() + "/" + slot + (index == 0 ? "" : "_" + index));
	}

	/** Un changement d'attribut : une valeur ajoutée, ou un pourcentage (+0,10 = +10 %). */
	public record Bonus(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
		static Bonus add(Holder<Attribute> attribute, double amount) {
			return new Bonus(attribute, amount, AttributeModifier.Operation.ADD_VALUE);
		}

		static Bonus percent(Holder<Attribute> attribute, double amount) {
			return new Bonus(attribute, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		}
	}
}
