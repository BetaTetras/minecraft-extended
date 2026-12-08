package com.mcextended.mixin;

import com.mcextended.cage.AwakeningElixir;
import com.mcextended.cage.CageContent;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Optional;

/** Élixir d'éveil : sa couleur de liquide et son infobulle (pas d'effet, mais sa recharge). */
@Mixin(PotionContents.class)
public abstract class ElixirPotionMixin {
	@Shadow
	public abstract Optional<Holder<Potion>> potion();

	@Inject(method = "getColorOr", at = @At("HEAD"), cancellable = true)
	private void mcextended$elixirColor(int fallback, CallbackInfoReturnable<Integer> cir) {
		AwakeningElixir elixir = AwakeningElixir.of(potion().orElse(null));
		if (elixir != null) {
			cir.setReturnValue(elixir.argb());
		}
	}

	@Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
	private void mcextended$elixirTooltip(Item.TooltipContext context, Consumer<Component> lines, TooltipFlag flag, DataComponentGetter components,
			CallbackInfo ci) {
		AwakeningElixir elixir = AwakeningElixir.of(potion().orElse(null));
		if (elixir != null) {
			lines.accept(Component.translatable("mcextended.awakening_elixir.tooltip").withStyle(ChatFormatting.BLUE));
			lines.accept(Component.translatable("mcextended.awakening_elixir.amount", elixir.amount, CageContent.MAX_RESERVE)
					.withStyle(ChatFormatting.GRAY));
			ci.cancel();
		}
	}
}
