package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.enchant.RubyEnchantmentMenu;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** La table en rubis pioche dans sa propre liste d'enchantements. */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {
	@ModifyExpressionValue(method = "slotsChanged", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;isEnchantable()Z"))
	private boolean mcextended$rubyOnlyItems(boolean original, Container container) {
		ItemStack stack = container.getItem(0);
		boolean rubyOnly = stack.is(Items.ELYTRA) || stack.is(Items.SHIELD);
		return original && (!rubyOnly || (Object) this instanceof RubyEnchantmentMenu);
	}

	@ModifyExpressionValue(method = "getEnchantmentList", at = @At(value = "FIELD",
			target = "Lnet/minecraft/tags/EnchantmentTags;IN_ENCHANTING_TABLE:Lnet/minecraft/tags/TagKey;"))
	private TagKey<Enchantment> mcextended$rubyTableList(TagKey<Enchantment> original) {
		return (Object) this instanceof RubyEnchantmentMenu ? ModEnchantments.RUBY_TABLE : original;
	}
}
