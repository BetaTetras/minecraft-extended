package com.mcextended.mixin;

import com.mcextended.drink.Drunkenness;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boire une bouteille d'eau fait redescendre l'ivresse d'un niveau. */
@Mixin(PotionContents.class)
public abstract class PotionContentsMixin {
	@Inject(method = "onConsume", at = @At("HEAD"))
	private void mcextended$soberUp(Level level, LivingEntity drinker, ItemStack stack, Consumable consumable, CallbackInfo info) {
		if (drinker instanceof ServerPlayer player && ((PotionContents) (Object) this).is(Potions.WATER) && Drunkenness.level(player) > 0) {
			Drunkenness.add(player, -1);
		}
	}
}
