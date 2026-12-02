package com.mcextended.enchant;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;

/**
 * Air chaud : en vol plané, s'accroupir donne une poussée comme une fusée (durée de vol 1, 2 ou 3 selon le
 * niveau), sans fusée ni explosion, avec le bruit d'une boule de feu de blaze et des flammes derrière le joueur.
 * Recharge de 5 minutes.
 */
public final class HotAir {
	/** Joueurs accroupis au tick précédent : on réagit seulement à l'appui. */
	private static final Set<UUID> SNEAKING = new HashSet<>();
	/** Ticks de traînée de flammes restants pour chaque joueur (le temps de la poussée). */
	private static final Map<UUID, Integer> TRAIL = new HashMap<>();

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
				flameTrail(player);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TRAIL.clear());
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
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT,
				SoundSource.PLAYERS, 1.0F, 1.0F);
		// À peu près la durée de la poussée d'une fusée de cette durée de vol.
		TRAIL.put(player.getUUID(), 10 * (Math.min(level, 3) + 1));
		return true;
	}

	/** Ticks de traînée de flammes restants (0 : pas de traînée). */
	public static int trailTicks(ServerPlayer player) {
		return TRAIL.getOrDefault(player.getUUID(), 0);
	}

	private static void flameTrail(ServerPlayer player) {
		Integer left = TRAIL.get(player.getUUID());
		if (left == null) {
			return;
		}
		if (left <= 1 || !player.isFallFlying()) {
			TRAIL.remove(player.getUUID());
		} else {
			TRAIL.put(player.getUUID(), left - 1);
		}
		if (player.isFallFlying()) {
			Vec3 behind = player.position().add(0.0, player.getBbHeight() / 2.0, 0.0).subtract(player.getLookAngle().scale(1.2));
			player.level().sendParticles(ParticleTypes.FLAME, behind.x, behind.y, behind.z, 4, 0.15, 0.15, 0.15, 0.01);
		}
	}
}
