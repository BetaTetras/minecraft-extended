package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.reinforce.ReinforceMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/**
 * La fenêtre de l'enclume en netherite (maquette validée par l'auteur) : bandeau netherite et titre doré,
 * cases « Objet » et « Matériau » empilées, flèche, grande case résultat où l'objet est grisé sous un « ? »
 * (le tirage reste secret), « Au hasard » dessous, et le coût en niveaux sous les cases.
 */
public class ReinforceScreen extends ItemCombinerScreen<ReinforceMenu> {
	/** Fond propre au mod, dessiné par art/textures/gui/reinforce_gui.py. */
	private static final Identifier BACKGROUND = MinecraftExtended.id("textures/gui/reinforce.png");
	private static final Identifier ERROR_SPRITE = Identifier.withDefaultNamespace("container/anvil/error");
	/** Silhouettes des cases vides (celles de la table de forge). */
	private static final Identifier EMPTY_ITEM = Identifier.withDefaultNamespace("container/slot/sword");
	private static final Identifier EMPTY_MATERIAL = Identifier.withDefaultNamespace("container/slot/ingot");
	private static final int TITLE_COLOR = 0xFFF2C14E;
	private static final int LABEL_COLOR = 0xFF404040;
	private static final int HINT_COLOR = 0xFF707070;
	/** Cadre intérieur de la grande case résultat. */
	private static final int RESULT_X = 115;
	private static final int RESULT_Y = 26;
	private static final int RESULT_SIZE = 24;

	private final Player player;

	public ReinforceScreen(ReinforceMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, BACKGROUND);
		this.player = inventory.player;
		this.titleLabelY = 5;
	}

	@Override
	protected void subInit() {
		this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		// Garde la barre d'XP visible, comme à l'enclume.
		this.minecraft.player.experienceDisplayStartTick = this.minecraft.player.tickCount;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		if (this.menu.getSlot(ReinforceMenu.RESULT_SLOT).hasItem()) {
			// Par-dessus l'objet : il est grisé sous un « ? », le tirage n'est fait qu'au moment de le prendre.
			graphics.nextStratum();
			int x = this.leftPos + RESULT_X;
			int y = this.topPos + RESULT_Y;
			graphics.fill(x, y, x + RESULT_SIZE, y + RESULT_SIZE, 0xA08B8B8B);
			Component mark = Component.literal("?");
			graphics.drawString(this.font, mark, x + (RESULT_SIZE - this.font.width(mark)) / 2 + 1, y + 8, 0xFFFFFFFF, true);
		}
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		super.renderBg(graphics, partialTick, mouseX, mouseY);
		emptyIcon(graphics, this.menu.getSlot(ReinforceMenu.ITEM_SLOT), EMPTY_ITEM);
		emptyIcon(graphics, this.menu.getSlot(ReinforceMenu.MATERIAL_SLOT), EMPTY_MATERIAL);
	}

	private void emptyIcon(GuiGraphics graphics, Slot slot, Identifier sprite) {
		if (!slot.hasItem()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.leftPos + slot.x, this.topPos + slot.y, 16, 16);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, TITLE_COLOR, true);
		graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, LABEL_COLOR, false);
		Slot item = this.menu.getSlot(ReinforceMenu.ITEM_SLOT);
		Slot material = this.menu.getSlot(ReinforceMenu.MATERIAL_SLOT);
		Component itemLabel = Component.translatable("mcextended.reinforce.slot.item");
		Component materialLabel = Component.translatable("mcextended.reinforce.slot.material");
		graphics.drawString(this.font, itemLabel, item.x - 6 - this.font.width(itemLabel), item.y + 4, LABEL_COLOR, false);
		graphics.drawString(this.font, materialLabel, material.x - 6 - this.font.width(materialLabel), material.y + 4, LABEL_COLOR, false);

		Slot result = this.menu.getSlot(ReinforceMenu.RESULT_SLOT);
		Component random = Component.translatable("mcextended.reinforce.random");
		graphics.drawString(this.font, random, RESULT_X + (RESULT_SIZE - this.font.width(random)) / 2, RESULT_Y + RESULT_SIZE + 4, HINT_COLOR, false);

		int cost = this.menu.getCost();
		if (cost > 0 && result.hasItem()) {
			Component label = Component.translatable("mcextended.reinforce.cost", cost);
			int color = result.mayPickup(this.player) ? 0xFF3F9F1F : 0xFFD03030;
			graphics.drawString(this.font, label, (this.imageWidth - this.font.width(label)) / 2, 64, color, false);
		}
	}

	@Override
	protected void renderErrorIcon(GuiGraphics graphics, int x, int y) {
		if ((this.menu.getSlot(ReinforceMenu.ITEM_SLOT).hasItem() || this.menu.getSlot(ReinforceMenu.MATERIAL_SLOT).hasItem())
				&& !this.menu.getSlot(ReinforceMenu.RESULT_SLOT).hasItem()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ERROR_SPRITE, x + 84, y + 28, 28, 21);
		}
	}
}
