package com.mcextended.mixin;

import com.mcextended.cage.AwakeningElixir;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** L'élixir d'éveil n'existe qu'en fiole normale : ni jetable, ni persistant. */
@Mixin(PotionBrewing.class)
public class ElixirBrewingMixin {
	@Inject(method = "hasContainerMix", at = @At("HEAD"), cancellable = true)
	private void mcextended$noElixirContainer(ItemStack input, ItemStack ingredient, CallbackInfoReturnable<Boolean> cir) {
		if (AwakeningElixir.ofAny(input) != null) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "hasPotionMix", at = @At("HEAD"), cancellable = true)
	private void mcextended$elixirOnlyInBottle(ItemStack input, ItemStack ingredient, CallbackInfoReturnable<Boolean> cir) {
		if (!input.is(Items.POTION) && AwakeningElixir.recipeResult(input, ingredient) != null) {
			cir.setReturnValue(false);
		}
	}

	/** Une autre fiole posée à côté dans l'alambic ne doit pas changer la forme d'un élixir. */
	@Inject(method = "mix", at = @At("RETURN"), cancellable = true)
	private void mcextended$keepElixirBottle(ItemStack ingredient, ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack result = cir.getReturnValue();
		if (!result.is(Items.POTION) && (AwakeningElixir.ofAny(input) != null || AwakeningElixir.ofAny(result) != null)) {
			cir.setReturnValue(input);
		}
	}
}
