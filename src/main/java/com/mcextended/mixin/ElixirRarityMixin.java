package com.mcextended.mixin;

import com.mcextended.cage.AwakeningElixir;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Couleur du nom de l'élixir d'éveil : blanc (I), jaune (II), violet clair (III). */
@Mixin(ItemStack.class)
public class ElixirRarityMixin {
	@Inject(method = "getRarity", at = @At("HEAD"), cancellable = true)
	private void mcextended$elixirRarity(CallbackInfoReturnable<Rarity> cir) {
		AwakeningElixir elixir = AwakeningElixir.of((ItemStack) (Object) this);
		if (elixir != null) {
			cir.setReturnValue(elixir.rarity);
		}
	}
}
