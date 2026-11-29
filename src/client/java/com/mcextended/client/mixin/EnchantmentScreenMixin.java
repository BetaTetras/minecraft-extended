package com.mcextended.client.mixin;

import com.mcextended.enchant.RubyEnchantmentMenu;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Sur la table en rubis, les infobulles parlent d'éclats d'écho et non de lapis. */
@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin {
	@ModifyConstant(method = "render", constant = @Constant(stringValue = "container.enchant.lapis.one"))
	private String mcextended$oneShard(String original) {
		return mcextended$isRubyTable() ? "container.mcextended.echo.one" : original;
	}

	@ModifyConstant(method = "render", constant = @Constant(stringValue = "container.enchant.lapis.many"))
	private String mcextended$manyShards(String original) {
		return mcextended$isRubyTable() ? "container.mcextended.echo.many" : original;
	}

	private boolean mcextended$isRubyTable() {
		Object menu = ((AbstractContainerScreen<?>) (Object) this).getMenu();
		return menu instanceof RubyEnchantmentMenu;
	}
}
