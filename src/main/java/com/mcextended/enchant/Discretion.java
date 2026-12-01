package com.mcextended.enchant;

import com.mcextended.elite.NemesisManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;

/**
 * Discrétion : les monstres repèrent le porteur de moins loin. Frapper le révèle quelques secondes ;
 * le Warden et les ennemis jurés ne s'y laissent pas prendre.
 */
public final class Discretion {
	/** Part de la distance de repérage en moins, par niveau. */
	private static final double[] REDUCTION = {0.2, 0.35, 0.5};
	/** Durée pendant laquelle un joueur qui vient de frapper est repéré normalement (5 s). */
	public static final int REVEAL_TICKS = 100;

	/** Jusqu'à quand chaque joueur est révélé. Non sauvegardé : ça dure quelques secondes. */
	private static final Map<UUID, Long> REVEALED = new HashMap<>();

	private Discretion() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> reveal(source));
		ServerLivingEntityEvents.AFTER_DEATH.register((target, source) -> reveal(source));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> REVEALED.clear());
	}

	private static void reveal(DamageSource source) {
		if (source.getEntity() instanceof Player player) {
			REVEALED.put(player.getUUID(), player.level().getGameTime() + REVEAL_TICKS);
		}
	}

	/** Par combien multiplier la distance à laquelle {@code looker} repère {@code player} (1 : rien ne change). */
	public static double visibility(Player player, Entity looker) {
		if (!(looker instanceof Mob) || looker instanceof Warden || NemesisManager.isNemesis(looker)) {
			return 1.0;
		}
		int level = ModEnchantments.level(player.getItemBySlot(EquipmentSlot.LEGS), ModEnchantments.DISCRETION);
		if (level <= 0 || player.level().getGameTime() < REVEALED.getOrDefault(player.getUUID(), 0L)) {
			return 1.0;
		}
		return 1.0 - REDUCTION[Math.min(level, REDUCTION.length) - 1];
	}
}
