package com.mcextended.enchant;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;

/**
 * Air chaud : en vol plané, s'accroupir donne une poussée comme une fusée (durée de vol 1, 2 ou 3 selon le
 * niveau), sans fusée ni explosion. Recharge de 5 minutes.
 */
public final class HotAir {
	/** Joueurs accroupis au tick précédent : on réagit seulement à l'appui. */
	private static final Set<UUID> SNEAKING = new HashSet<>();

	private HotAir() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				boolean sneaking = player.isShiftKeyDown();
				boolean pressed = sneaking && !SNEAKING.contains(player.getUUID());
				if (sneaking) {
					SNEAKING.add(player.getUUID());
				} else {
					SNEAKING.remove(player.getUUID());
				}
				if (pressed) {
					boost(player);
				}
			}
		});
	}

	public static boolean boost(ServerPlayer player) {
		ItemStack elytra = player.getItemBySlot(EquipmentSlot.CHEST);
		int level = ModEnchantments.level(elytra, ModEnchantments.HOT_AIR);
		if (level <= 0 || !player.isFallFlying() || Cooldowns.HOT_AIR.remaining(player) > 0) {
			return false;
		}
		Cooldowns.HOT_AIR.start(player);
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(Math.min(level, 3), List.of()));
		player.level().addFreshEntity(new FireworkRocketEntity(player.level(), rocket, player));
		return true;
	}
}
