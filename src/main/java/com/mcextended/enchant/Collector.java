package com.mcextended.enchant;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Collectionneur (épée, hache, arc, arbalète, trident, lance ; niveau unique) : le butin d'un mob tué avec
 * cette arme va dans l'inventaire (ce qui ne rentre pas tombe au sol), et son expérience arrive directement.
 */
public final class Collector {
	private record Collecting(LivingEntity killed, ServerPlayer player) {
	}

	/** Le mob dont on ramasse le butin en ce moment (le butin tombe d'un coup, sur le fil du serveur). */
	private static @Nullable Collecting current;

	private Collector() {
	}

	/** Début du butin d'un mob (appelé avant qu'il ne tombe). */
	public static void start(LivingEntity killed, DamageSource source) {
		current = null;
		ItemStack weapon = source.getWeaponItem();
		if (source.getEntity() instanceof ServerPlayer player && weapon != null
				&& ModEnchantments.level(weapon, ModEnchantments.COLLECTOR) > 0) {
			current = new Collecting(killed, player);
		}
	}

	public static void stop() {
		current = null;
	}

	/** Le joueur qui ramasse le butin de {@code entity}, ou {@code null}. */
	public static @Nullable ServerPlayer collectorOf(Entity entity) {
		Collecting collecting = current;
		return collecting != null && collecting.killed() == entity ? collecting.player() : null;
	}

	/** Met l'objet dans l'inventaire ; renvoie ce qui n'y rentre pas (vide si tout est rentré). */
	public static ItemStack collect(ServerPlayer player, ItemStack stack) {
		player.getInventory().add(stack);
		return stack;
	}
}
