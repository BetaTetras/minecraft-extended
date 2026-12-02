package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * La fenêtre de la table en rubis : le tirage au hasard du jeu, mais payé en éclats d'écho et limité
 * aux enchantements du mod (voir {@code EnchantmentMenuMixin}).
 */
public class RubyEnchantmentMenu extends EnchantmentMenu {
	public static final Item FUEL = Items.ECHO_SHARD;

	/** Silhouette affichée dans l'emplacement vide des éclats. */
	private static final Identifier EMPTY_SLOT_ECHO_SHARD = MinecraftExtended.id("container/slot/echo_shard");

	private final ContainerLevelAccess tableAccess;

	public RubyEnchantmentMenu(int id, Inventory inventory) {
		this(id, inventory, ContainerLevelAccess.NULL);
	}

	public RubyEnchantmentMenu(int id, Inventory inventory, ContainerLevelAccess access) {
		super(id, inventory, access);
		this.tableAccess = access;
		// Remplace l'emplacement du lapis par celui des éclats d'écho.
		Slot fuel = new Slot(this.slots.get(1).container, 1, 35, 47) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(FUEL);
			}

			@Override
			public Identifier getNoItemIcon() {
				return EMPTY_SLOT_ECHO_SHARD;
			}
		};
		fuel.index = 1;
		this.slots.set(1, fuel);
	}

	@Override
	public MenuType<?> getType() {
		return RubyEnchanting.MENU;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(this.tableAccess, player, RubyEnchanting.TABLE);
	}

	/** Maj + clic : 0 = objet à enchanter, 1 = éclats d'écho, 2 à 37 = inventaire. */
	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (index < 2) {
			if (!moveItemStackTo(stack, 2, 38, true)) {
				return ItemStack.EMPTY;
			}
		} else if (stack.is(FUEL)) {
			if (!moveItemStackTo(stack, 1, 2, true)) {
				return ItemStack.EMPTY;
			}
		} else {
			Slot target = this.slots.get(0);
			if (target.hasItem() || !target.mayPlace(stack)) {
				return ItemStack.EMPTY;
			}
			target.setByPlayer(stack.split(1));
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		if (stack.getCount() == original.getCount()) {
			return ItemStack.EMPTY;
		}
		slot.onTake(player, stack);
		return original;
	}
}
