package com.mcextended.enchant;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

/**
 * Nuage d'encre (plastron, niveau unique, seulement sur le livre du Calamar géant de l'End) : quand un coup te
 * laisse à 4 cœurs ou moins, tu lâches un nuage d'encre. Les monstres autour sont aveuglés et te perdent de vue
 * pendant 4 s. Recharge de 2 minutes. Les boss (150 PV ou plus) n'y sont pas sensibles.
 */
public final class InkCloud {
	public static final float TRIGGER_HEALTH = 8.0F;
	public static final double RADIUS = 10.0;
	public static final int LOST_TICKS = 4 * 20;
	public static final float BOSS_HEALTH = 150.0F;

	/** Monstre aveuglé → le joueur qu'il a perdu de vue, et jusqu'à quand. */
	private record Lost(UUID player, long until) {
	}

	private static final Map<Mob, Lost> LOST = new WeakHashMap<>();

	private InkCloud() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
			if (target instanceof ServerPlayer player && player.isAlive() && taken > 0.0F && player.getHealth() <= TRIGGER_HEALTH
					&& ModEnchantments.level(player.getItemBySlot(EquipmentSlot.CHEST), ModEnchantments.INK_CLOUD) > 0
					&& Cooldowns.INK_CLOUD.remaining(player) <= 0) {
				release(player);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (LOST.isEmpty()) {
				return;
			}
			LOST.entrySet().removeIf(entry -> {
				Mob mob = entry.getKey();
				Lost lost = entry.getValue();
				if (!mob.isAlive() || mob.level().getGameTime() > lost.until()) {
					return true;
				}
				forget(mob, lost.player());
				return false;
			});
		});
	}

	/** Le nuage : encre tout autour, les monstres proches sont aveuglés et te perdent de vue. */
	public static void release(ServerPlayer player) {
		ServerLevel level = player.level();
		Cooldowns.INK_CLOUD.start(player);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SQUID_SQUIRT, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 1.0, player.getZ(), 250, 2.5, 1.2, 2.5, 0.05);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1.0, player.getZ(), 60, 2.0, 1.0, 2.0, 0.02);
		long until = level.getGameTime() + LOST_TICKS;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RADIUS), m -> m.isAlive() && !isBoss(m))) {
			mob.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, LOST_TICKS, 0));
			LOST.put(mob, new Lost(player.getUUID(), until));
			forget(mob, player.getUUID());
		}
	}

	private static boolean isBoss(LivingEntity entity) {
		return entity.getMaxHealth() >= BOSS_HEALTH;
	}

	private static void forget(Mob mob, UUID player) {
		if (mob.getTarget() != null && mob.getTarget().getUUID().equals(player)) {
			mob.setTarget(null);
			mob.getNavigation().stop();
		}
		if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
				&& mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).map(t -> t.getUUID().equals(player)).orElse(false)) {
			mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
		}
	}

	/** Pour les tests : ce monstre a-t-il perdu ce joueur de vue ? */
	public static boolean hasLost(Mob mob, ServerPlayer player) {
		Lost lost = LOST.get(mob);
		return lost != null && lost.player().equals(player.getUUID());
	}
}
