package com.mcextended.client;

import com.mcextended.enchant.Cooldowns;
import com.mcextended.enchant.ModEnchantments;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Affiche les temps de recharge : texte dans l'infobulle et barre bleue sur l'icône. */
public final class CooldownDisplay {
	private static final int BACKGROUND = 0xFF000000;
	private static final int BAR = 0xFF55AAFF;

	private CooldownDisplay() {
	}

	static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player == null) {
				return;
			}
			for (Cooldowns.Cooldown cooldown : Cooldowns.ALL) {
				if (ModEnchantments.level(stack, cooldown.enchantment()) <= 0) {
					continue;
				}
				Component name = Component.translatable(cooldown.enchantment().identifier().toLanguageKey("enchantment"));
				long left = cooldown.remaining(player);
				lines.add(left == 0
						? Component.translatable("tooltip.mcextended.cooldown.ready", name).withStyle(ChatFormatting.GREEN)
						: Component.translatable("tooltip.mcextended.cooldown.waiting", name, time(left)).withStyle(ChatFormatting.AQUA));
			}
		});
	}

	/** « 3 min 12 s » ou « 12 s », arrondi à la seconde supérieure. */
	public static String time(long ticks) {
		long seconds = (ticks + 19) / 20;
		return seconds >= 60 ? seconds / 60 + " min " + seconds % 60 + " s" : seconds + " s";
	}

	/** Barre qui se remplit pendant la recharge, juste au-dessus de la barre de durabilité. */
	public static void renderBar(GuiGraphics graphics, ItemStack stack, int x, int y) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || stack.getEnchantments().isEmpty()) {
			return;
		}
		for (Cooldowns.Cooldown cooldown : Cooldowns.ALL) {
			long left = cooldown.remaining(player);
			if (left > 0 && ModEnchantments.level(stack, cooldown.enchantment()) > 0) {
				int width = (int) (13 * (cooldown.ticks() - left) / cooldown.ticks());
				graphics.fill(x + 2, y + 11, x + 15, y + 13, BACKGROUND);
				graphics.fill(x + 2, y + 11, x + 2 + width, y + 12, BAR);
				return;
			}
		}
	}
}
