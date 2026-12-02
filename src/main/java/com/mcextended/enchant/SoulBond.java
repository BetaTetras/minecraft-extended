package com.mcextended.enchant;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Lien d'âme : l'objet reste dans l'inventaire à la mort (personne ne peut le ramasser), mais perd un
 * quart de sa durabilité maximale sans jamais casser.
 */
public final class SoulBond {
	/** Part de la durabilité maximale perdue à chaque mort. */
	public static final float DEATH_COST = 0.25F;

	private SoulBond() {
	}

	static void register() {
		// Le joueur qui réapparaît reprend ce qui est resté dans l'inventaire du mort.
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			if (alive) {
				return;
			}
			Inventory old = oldPlayer.getInventory();
			for (int slot = 0; slot < old.getContainerSize(); slot++) {
				ItemStack stack = old.getItem(slot);
				if (isBound(stack)) {
					newPlayer.getInventory().setItem(slot, stack.copy());
				}
			}
		});
	}

	private static boolean isBound(ItemStack stack) {
		return !stack.isEmpty() && ModEnchantments.level(stack, ModEnchantments.SOUL_BOND) > 0;
	}

	/**
	 * Retire de l'inventaire les objets liés, le temps que le reste tombe (voir {@code InventoryMixin}),
	 * et leur fait payer la mort. La clé est leur emplacement.
	 */
	public static Map<Integer, ItemStack> takeOut(Inventory inventory) {
		Map<Integer, ItemStack> bound = new HashMap<>();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (isBound(stack)) {
				wear(stack);
				bound.put(slot, stack);
				inventory.setItem(slot, ItemStack.EMPTY);
			}
		}
		return bound;
	}

	private static void wear(ItemStack stack) {
		if (stack.isDamageableItem()) {
			int cost = (int) Math.ceil(stack.getMaxDamage() * DEATH_COST);
			// Au pire il reste 1 point de durabilité.
			stack.setDamageValue(Math.min(stack.getMaxDamage() - 1, stack.getDamageValue() + cost));
		}
	}
}
