package com.mcextended.reinforce;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.apache.commons.lang3.function.TriConsumer;

/**
 * Le renforcement posé sur un objet (composant de données) : le grade, les effets tirés et, s'il y en a un, le
 * bonus secret avec sa progression (lettres dévoilées) et ses âmes chargées (Collecteur d'âmes).
 */
public record Reinforcement(ReinforceGrade grade, List<Identifier> effectIds, Optional<ReinforceSecret> secret,
		int secretProgress, int souls) {
	public static final Codec<Reinforcement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ReinforceGrade.CODEC.fieldOf("grade").forGetter(Reinforcement::grade),
			Identifier.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(Reinforcement::effectIds),
			ReinforceSecret.CODEC.optionalFieldOf("secret").forGetter(Reinforcement::secret),
			Codec.INT.optionalFieldOf("secret_progress", 0).forGetter(Reinforcement::secretProgress),
			Codec.INT.optionalFieldOf("souls", 0).forGetter(Reinforcement::souls)
	).apply(instance, Reinforcement::new));

	public static final StreamCodec<ByteBuf, Reinforcement> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

	/** Durabilité minimale après les malus : un quart de celle de l'objet. */
	public static final int MIN_DURABILITY_DIVISOR = 4;

	public Reinforcement {
		effectIds = List.copyOf(effectIds);
	}

	public static Reinforcement of(ReinforceGrade grade, List<ReinforceEffect> effects) {
		List<Identifier> ids = new ArrayList<>();
		for (ReinforceEffect effect : effects) {
			ids.add(effect.id);
		}
		return new Reinforcement(grade, ids, Optional.empty(), 0, 0);
	}

	/** Le même renforcement avec ce secret (progression et âmes à zéro). */
	public Reinforcement withSecret(ReinforceSecret secret) {
		return new Reinforcement(this.grade, this.effectIds, Optional.of(secret), 0, 0);
	}

	public Reinforcement withSecretProgress(int progress) {
		return new Reinforcement(this.grade, this.effectIds, this.secret, progress, this.souls);
	}

	public Reinforcement withSouls(int souls) {
		return new Reinforcement(this.grade, this.effectIds, this.secret, this.secretProgress, souls);
	}

	public boolean has(ReinforceSecret secret) {
		return this.secret.isPresent() && this.secret.get() == secret;
	}

	/** Le nom du secret est-il entièrement dévoilé ? */
	public boolean secretRevealed() {
		return this.secret.isPresent() && this.secretProgress >= this.secret.get().goal;
	}

	/** Le secret de l'objet, ou {@code null}. */
	public static ReinforceSecret secretOf(ItemStack stack) {
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		return reinforcement == null ? null : reinforcement.secret.orElse(null);
	}

	public static boolean has(ItemStack stack, ReinforceSecret secret) {
		return secretOf(stack) == secret;
	}

	/** Les effets connus (un identifiant inconnu, d'une autre version, est ignoré). */
	public List<ReinforceEffect> effects() {
		List<ReinforceEffect> list = new ArrayList<>();
		for (Identifier id : this.effectIds) {
			ReinforceEffect effect = ReinforceEffect.byId(id);
			if (effect != null) {
				list.add(effect);
			}
		}
		return list;
	}

	public boolean has(ReinforceEffect effect) {
		return this.effectIds.contains(effect.id);
	}

	public static boolean has(ItemStack stack, ReinforceEffect effect) {
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		return reinforcement != null && reinforcement.has(effect);
	}

	/** Durabilité max de l'objet renforcé, à partir de celle de l'objet. */
	public int maxDamage(int base) {
		int bonus = 0;
		for (ReinforceEffect effect : effects()) {
			bonus += effect.durability;
		}
		return Math.max(Math.max(1, base / MIN_DURABILITY_DIVISOR), base + bonus);
	}

	/** L'emplacement où l'objet donne ses attributs : la pièce d'armure portée, sinon la main principale. */
	public static EquipmentSlotGroup slotGroup(ItemStack stack) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable != null && equippable.slot().isArmor()) {
			return EquipmentSlotGroup.bySlot(equippable.slot());
		}
		return EquipmentSlotGroup.MAINHAND;
	}

	/** Donne les modificateurs d'attributs des effets (ajoutés à ceux de l'objet). */
	public void forEachModifier(EquipmentSlotGroup group, BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
		String slot = group.getSerializedName();
		for (ReinforceEffect effect : effects()) {
			for (int i = 0; i < effect.attributes.size(); i++) {
				ReinforceEffect.Bonus bonus = effect.attributes.get(i);
				consumer.accept(bonus.attribute(), new AttributeModifier(effect.modifierId(slot, i), bonus.amount(), bonus.operation()));
			}
		}
	}

	/**
	 * Pour l'infobulle : les modificateurs de l'objet avec ceux du renforcement déjà additionnés, une seule ligne par
	 * attribut. Un bonus s'ajoute au modificateur de l'objet du même attribut (même nom, donc même ligne) ; un
	 * pourcentage de vitesse d'attaque est converti dans la valeur finale. Ce qui ne trouve pas de modificateur où
	 * s'ajouter donne une seule ligne par attribut.
	 */
	public void forEachTooltipModifier(ItemAttributeModifiers base, EquipmentSlotGroup group,
			TriConsumer<Holder<Attribute>, AttributeModifier, ItemAttributeModifiers.Display> consumer) {
		Map<Holder<Attribute>, Double> add = new LinkedHashMap<>();
		Map<Holder<Attribute>, Double> percent = new LinkedHashMap<>();
		for (ReinforceEffect effect : effects()) {
			for (ReinforceEffect.Bonus bonus : effect.attributes) {
				(bonus.operation() == AttributeModifier.Operation.ADD_VALUE ? add : percent).merge(bonus.attribute(), bonus.amount(), Double::sum);
			}
		}
		Set<Holder<Attribute>> merged = new HashSet<>();
		base.forEach(group, (attribute, modifier, display) -> {
			boolean mergeable = modifier.operation() == AttributeModifier.Operation.ADD_VALUE && !merged.contains(attribute)
					&& (add.containsKey(attribute) || (percent.containsKey(attribute) && isBaseModifier(modifier)));
			if (!mergeable) {
				consumer.accept(attribute, modifier, display);
				return;
			}
			double amount = modifier.amount() + add.getOrDefault(attribute, 0.0);
			merged.add(attribute);
			add.remove(attribute);
			if (isBaseModifier(modifier) && percent.containsKey(attribute)) {
				double playerBase = playerBase(attribute);
				amount = (playerBase + amount) * (1 + percent.remove(attribute)) - playerBase;
			}
			consumer.accept(attribute, new AttributeModifier(modifier.id(), amount, AttributeModifier.Operation.ADD_VALUE), display);
		});
		String slot = group.getSerializedName();
		add.forEach((attribute, amount) -> consumer.accept(attribute, new AttributeModifier(
				com.mcextended.MinecraftExtended.id("reinforce/total/" + slot), amount, AttributeModifier.Operation.ADD_VALUE),
				ItemAttributeModifiers.Display.attributeModifiers()));
		percent.forEach((attribute, amount) -> consumer.accept(attribute, new AttributeModifier(
				com.mcextended.MinecraftExtended.id("reinforce/total_percent/" + slot), amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
				ItemAttributeModifiers.Display.attributeModifiers()));
	}

	private static boolean isBaseModifier(AttributeModifier modifier) {
		return modifier.is(Item.BASE_ATTACK_DAMAGE_ID) || modifier.is(Item.BASE_ATTACK_SPEED_ID);
	}

	/** La valeur de base du joueur (l'infobulle l'ajoute aux modificateurs de base de l'objet). */
	private static double playerBase(Holder<Attribute> attribute) {
		AttributeSupplier player = DefaultAttributes.getSupplier(EntityType.PLAYER);
		return player.hasAttribute(attribute) ? player.getBaseValue(attribute) : 0.0;
	}
}
