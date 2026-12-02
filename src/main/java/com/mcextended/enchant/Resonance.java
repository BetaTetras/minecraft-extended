package com.mcextended.enchant;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** Résonance : accroupi et immobile, on repère les monstres alentour, visibles à travers les murs. */
public final class Resonance {
	/** Temps à rester immobile, en ticks (2 s). */
	public static final int STILL_TICKS = 40;
	/** Durée pendant laquelle les monstres brillent (3 s). */
	public static final int GLOW_TICKS = 60;
	/** Portée : 12, 18 puis 24 blocs. */
	private static final int BASE_RANGE = 6;
	private static final int RANGE_PER_LEVEL = 6;

	private static final class State {
		private Vec3 position = Vec3.ZERO;
		private int still;
	}

	private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

	private Resonance() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Resonance::tick));
	}

	private static void tick(ServerPlayer player) {
		int level = ModEnchantments.level(player.getItemBySlot(EquipmentSlot.HEAD), ModEnchantments.RESONANCE);
		State state = STATES.get(player);
		if (state == null) {
			if (level <= 0) {
				return;
			}
			state = new State();
			STATES.put(player, state);
		}
		boolean still = player.position().distanceToSqr(state.position) < 0.0001;
		state.position = player.position();
		if (level <= 0 || !player.isShiftKeyDown() || !still || Cooldowns.RESONANCE.remaining(player) > 0) {
			state.still = 0;
			return;
		}
		if (++state.still >= STILL_TICKS) {
			state.still = 0;
			Cooldowns.RESONANCE.start(player);
			pulse(player, BASE_RANGE + RANGE_PER_LEVEL * level);
		}
	}

	private static void pulse(ServerPlayer player, int range) {
		for (LivingEntity monster : player.level().getEntitiesOfClass(LivingEntity.class,
				player.getBoundingBox().inflate(range),
				entity -> entity instanceof Enemy && entity.isAlive() && entity.distanceToSqr(player) <= (double) range * range)) {
			monster.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0, false, false), player);
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1.0F, 0.8F);
	}
}
