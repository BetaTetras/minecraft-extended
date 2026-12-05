package com.mcextended.client;

import com.mcextended.reinforce.ReinforceMaterials;
import com.mcextended.reinforce.ReinforceMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * La fenêtre de l'enclume en netherite, sur le fond de l'enclume du jeu : l'objet, le matériau, le résultat.
 * La barre du haut indique le matériau attendu, et le coût en niveaux s'affiche comme à l'enclume.
 */
public class ReinforceScreen extends ItemCombinerScreen<ReinforceMenu> {
	private static final Identifier ANVIL_LOCATION = Identifier.withDefaultNamespace("textures/gui/container/anvil.png");
	private static final Identifier FIELD_SPRITE = Identifier.withDefaultNamespace("container/anvil/text_field_disabled");
	private static final Identifier ERROR_SPRITE = Identifier.withDefaultNamespace("container/anvil/error");
	private static final int FIELD_TEXT_WIDTH = 103;

	private final Player player;

	public ReinforceScreen(ReinforceMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, ANVIL_LOCATION);
		this.player = inventory.player;
		this.titleLabelX = 60;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		// Garde la barre d'XP visible, comme à l'enclume.
		this.minecraft.player.experienceDisplayStartTick = this.minecraft.player.tickCount;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		super.renderBg(graphics, partialTick, mouseX, mouseY);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FIELD_SPRITE, this.leftPos + 59, this.topPos + 20, 110, 16);
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderLabels(graphics, mouseX, mouseY);
		ItemStack item = this.menu.getSlot(ReinforceMenu.ITEM_SLOT).getItem();
		Component hint = item.isEmpty() ? Component.translatable("mcextended.reinforce.hint")
				: Component.translatable("mcextended.reinforce.material", ReinforceMaterials.materialName(item));
		String text = hint.getString();
		if (this.font.width(text) > FIELD_TEXT_WIDTH) {
			text = this.font.plainSubstrByWidth(text, FIELD_TEXT_WIDTH - this.font.width("…")) + "…";
		}
		graphics.drawString(this.font, text, 62, 24, item.isEmpty() ? 0xFFA0A0A0 : 0xFFFFFFFF);

		int cost = this.menu.getCost();
		if (cost > 0 && this.menu.getSlot(ReinforceMenu.RESULT_SLOT).hasItem()) {
			Component label = Component.translatable("mcextended.reinforce.cost", cost);
			int color = this.menu.getSlot(ReinforceMenu.RESULT_SLOT).mayPickup(this.player) ? 0xFF80FF20 : 0xFFFF6060;
			int x = this.imageWidth - 8 - this.font.width(label) - 2;
			graphics.fill(x - 2, 67, this.imageWidth - 8, 79, 0x4F000000);
			graphics.drawString(this.font, label, x, 69, color);
		}
	}

	@Override
	protected void renderErrorIcon(GuiGraphics graphics, int x, int y) {
		if ((this.menu.getSlot(ReinforceMenu.ITEM_SLOT).hasItem() || this.menu.getSlot(ReinforceMenu.MATERIAL_SLOT).hasItem())
				&& !this.menu.getSlot(ReinforceMenu.RESULT_SLOT).hasItem()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ERROR_SPRITE, x + 99, y + 45, 28, 21);
		}
	}
}
