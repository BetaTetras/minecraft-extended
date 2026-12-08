package com.mcextended.cage;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** L'objet « cage récupérée » : affiche le monstre et la réserve dans l'infobulle. */
public class RecoveredSpawnerItem extends BlockItem {
	public RecoveredSpawnerItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		CageData data = stack.get(CageContent.CAGE_DATA);
		if (data == null) {
			return;
		}
		lines.accept(Component.translatable("mcextended.recovered_spawner.mob", data.entity().getDescription()).withStyle(ChatFormatting.GRAY));
		lines.accept(Component.translatable("mcextended.recovered_spawner.reserve", data.reserve(), CageContent.MAX_RESERVE)
				.withStyle(data.reserve() > 0 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
		if (data.reserve() <= 0) {
			lines.accept(Component.translatable("mcextended.recovered_spawner.empty_hint").withStyle(ChatFormatting.DARK_PURPLE));
		}
	}
}
