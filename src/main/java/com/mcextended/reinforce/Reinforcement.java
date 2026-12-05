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

/**
 * Le renforcement posé sur un objet (composant de données) : le grade, les effets tirés et, pour plus tard,
 * la progression de la révélation du secret (lettres dévoilées).
 */
public record Reinforcement(ReinforceGrade grade, List<Identifier> effectIds, int secretProgress) {
	public static final Codec<Reinforcement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ReinforceGrade.CODEC.fieldOf("grade").forGetter(Reinforcement::grade),
			Identifier.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(Reinforcement::effectIds),
			Codec.INT.optionalFieldOf("secret_progress", 0).forGetter(Reinforcement::secretProgress)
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
		return new Reinforcement(grade, ids, 0);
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
}
