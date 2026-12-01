package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcextended.enchant.Instability;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Malédiction d'instabilité : pas d'usure, mais une petite chance de casser d'un coup. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
	private int mcextended$instability(int change, @Local(argsOnly = true) ServerLevel level) {
		return Instability.durabilityChange((ItemStack) (Object) this, level, change);
	}
}
