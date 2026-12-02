package com.mcextended.enchant;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Photosynthèse (tout objet avec durabilité, niveau unique) : l'objet tenu ou porté se répare de 1 point par
 * seconde quand le joueur est sous le ciel, en plein jour et sans pluie. Les élytres ne se réparent pas pendant
 * le vol plané (sinon elles ne s'useraient jamais en volant de jour).
 */
public final class Photosynthesis {
	public static final int REPAIR_INTERVAL = 20;
	public static final int REPAIR_AMOUNT = 1;

	private Photosynthesis() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % REPAIR_INTERVAL != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (inSunlight(player)) {
					repair(player);
				}
			}
		});
	}

	/** Sous le ciel, en plein jour, sans pluie (ni orage). */
	public static boolean inSunlight(ServerPlayer player) {
		Level level = player.level();
		BlockPos head = BlockPos.containing(player.getEyePosition());
		return player.isAlive() && level.isBrightOutside() && !level.isRaining() && level.canSeeSky(head);
	}

	/** Répare les objets tenus et portés qui ont Photosynthèse ; renvoie le nombre d'objets réparés. */
	public static int repair(ServerPlayer player) {
		int repaired = 0;
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			ItemStack stack = player.getItemBySlot(slot);
			if (stack.isDamaged() && ModEnchantments.level(stack, ModEnchantments.PHOTOSYNTHESIS) > 0
					&& !(player.isFallFlying() && stack.has(DataComponents.GLIDER))) {
				stack.setDamageValue(Math.max(0, stack.getDamageValue() - REPAIR_AMOUNT));
				repaired++;
			}
		}
		return repaired;
	}
}
