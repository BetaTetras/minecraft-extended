package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mcextended.reinforce.ReinforceContent;
import com.mcextended.reinforce.Reinforcement;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.apache.commons.lang3.function.TriConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renforcement : la durabilité max et les attributs des effets s'ajoutent à ceux de l'objet. Rien n'est
 * recopié dans l'objet : une pièce améliorée à la table de forge garde ses bonus sur ses nouvelles valeurs.
 */
@Mixin(ItemStack.class)
public abstract class ReinforceItemStackMixin {
	@ModifyReturnValue(method = "getMaxDamage", at = @At("RETURN"))
	private int mcextended$reinforcedDurability(int max) {
		if (max <= 0) {
			return max;
		}
		Reinforcement reinforcement = ((ItemStack) (Object) this).get(ReinforceContent.REINFORCEMENT);
		return reinforcement == null ? max : reinforcement.maxDamage(max);
	}

	/**
	 * Pour l'infobulle (un groupe d'emplacements à la fois) : une seule ligne par attribut, avec le total
	 * (objet + renforcement). Les enchantements s'affichent ensuite comme d'habitude.
	 */
	@Inject(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Lorg/apache/commons/lang3/function/TriConsumer;)V",
			at = @At("HEAD"), cancellable = true)
	private void mcextended$reinforcedModifiers(EquipmentSlotGroup group,
			TriConsumer<Holder<Attribute>, AttributeModifier, ItemAttributeModifiers.Display> consumer, CallbackInfo info) {
		ItemStack stack = (ItemStack) (Object) this;
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		if (reinforcement == null || Reinforcement.slotGroup(stack) != group) {
			return;
		}
		reinforcement.forEachTooltipModifier(stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY), group, consumer);
		EnchantmentHelper.forEachModifier(stack, group, (attribute, modifier) ->
				consumer.accept(attribute, modifier, ItemAttributeModifiers.Display.attributeModifiers()));
		info.cancel();
	}

	/** Pour l'entité qui porte ou tient l'objet. */
	@Inject(method = "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V", at = @At("TAIL"))
	private void mcextended$reinforcedModifiers(EquipmentSlot slot, BiConsumer<Holder<Attribute>, AttributeModifier> consumer, CallbackInfo info) {
		ItemStack stack = (ItemStack) (Object) this;
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		if (reinforcement != null) {
			EquipmentSlotGroup group = Reinforcement.slotGroup(stack);
			if (group.test(slot)) {
				reinforcement.forEachModifier(group, consumer);
			}
		}
	}
}
