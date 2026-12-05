package com.mcextended.client.mixin;

import com.mcextended.client.CooldownDisplay;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ajoute la barre de recharge sur les icônes d'objets. (Le symbole du grade de renforcement qui s'y dessinait a été
 * retiré à la demande de l'auteur : le grade ne se voit plus que dans l'infobulle.)
 */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
	@Inject(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
			at = @At("TAIL"))
	private void mcextended$cooldownBar(Font font, ItemStack stack, int x, int y, String text, CallbackInfo info) {
		CooldownDisplay.renderBar((GuiGraphics) (Object) this, stack, x, y);
	}
}
