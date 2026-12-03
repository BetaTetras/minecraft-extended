package com.mcextended.cooking;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

/** Un bol de soupe de la marmite : sa nourriture dépend de ce qu'on a mis dedans. */
public class SoupItem extends Item {
	public SoupItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		FoodProperties food = stack.get(DataComponents.FOOD);
		if (food != null) {
			lines.accept(Component.translatable("mcextended.soup.food", food.nutrition(), String.format("%.1f", food.saturation()))
					.withStyle(ChatFormatting.GRAY));
		}
		// Les effets d'une soupe secrète.
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		if (consumable != null) {
			consumable.onConsumeEffects().forEach(effect -> {
				if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
					apply.effects().forEach(instance -> lines.accept(Component.translatable(instance.getDescriptionId())
							.append(instance.getAmplifier() > 0 ? Component.literal(" ").append(Component.translatable("enchantment.level." + (instance.getAmplifier() + 1))) : Component.empty())
							.append(Component.literal(" (" + instance.getDuration() / 20 / 60 + ":" + String.format("%02d", instance.getDuration() / 20 % 60) + ")"))
							.withStyle(ChatFormatting.BLUE)));
				}
			});
		}
	}
}
