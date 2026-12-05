package com.mcextended.client.mixin;

import com.mcextended.client.CooldownDisplay;
import com.mcextended.client.ReinforceIcons;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ajoute la barre de recharge et l'icône du grade de renforcement sur les icônes d'objets. */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
	@Inject(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
			at = @At("TAIL"))
	private void mcextended$cooldownBar(Font font, ItemStack stack, int x, int y, String text, CallbackInfo info) {
		CooldownDisplay.renderBar((GuiGraphics) (Object) this, stack, x, y);
	}

	/** Le symbole du grade, en haut à droite : au-dessus de l'objet, mais sous le nombre et la barre d'usure. */
	@Inject(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
			at = @At("HEAD"))
	private void mcextended$gradeIcon(Font font, ItemStack stack, int x, int y, String text, CallbackInfo info) {
		ReinforceIcons.render((GuiGraphics) (Object) this, stack, x, y);
	}
}
