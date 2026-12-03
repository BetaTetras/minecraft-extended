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
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		if (consumable != null && !consumable.onConsumeEffects().isEmpty()) {
			lines.accept(Component.translatable("mcextended.soup.spoiled").withStyle(ChatFormatting.DARK_GREEN));
		}
	}
}
