package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.reinforce.ReinforceContent;
import com.mcextended.reinforce.ReinforceGrade;
import com.mcextended.reinforce.Reinforcement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * La petite icône du grade (7×7) en haut à droite des objets renforcés, dans l'inventaire et la barre d'objets.
 * Raté n'a pas d'icône. L'Unique change de couleur comme dans l'infobulle.
 */
public final class ReinforceIcons {
	private static final Identifier ICONS = MinecraftExtended.id("textures/gui/grade_icons.png");
	private static final int SIZE = 7;
	private static final int STEP = 8;
	private static final int UNIQUE_FRAMES = 8;
	private static final long FRAME_MILLIS = 150;

	private ReinforceIcons() {
	}

	public static void render(GuiGraphics graphics, ItemStack stack, int x, int y) {
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		if (reinforcement == null || reinforcement.grade() == ReinforceGrade.RATE) {
			return;
		}
		int index = reinforcement.grade() == ReinforceGrade.UNIQUE
				? 5 + (int) ((System.currentTimeMillis() / FRAME_MILLIS) % UNIQUE_FRAMES)
				: reinforcement.grade().ordinal() - 1;
		graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x + 16 - SIZE, y, index * STEP, 0, SIZE, SIZE, 128, 8);
	}
}
