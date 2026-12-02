package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mcextended.enchant.SoulBond;
import java.util.Map;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** Lien d'âme : à la mort, les objets liés ne tombent pas. */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
	@WrapMethod(method = "dropAll")
	private void mcextended$keepSoulBound(Operation<Void> original) {
		Inventory self = (Inventory) (Object) this;
		Map<Integer, ItemStack> bound = SoulBond.takeOut(self);
		original.call();
		bound.forEach(self::setItem);
	}
}
