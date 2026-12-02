package com.mcextended.enchant;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

/**
 * Traque : la cible touchée par une flèche brille et subit plus de dégâts de toutes les attaques.
 * Chaque tireur n'a qu'une cible marquée à la fois.
 */
public final class HuntersMark {
	/** Durée de la marque (6 s). */
	public static final int MARK_TICKS = 120;
	/** Dégâts en plus par niveau (0.1 = +10 %). */
	public static final float BONUS_PER_LEVEL = 0.1F;

	private record Mark(UUID target, long until, int level) {
	}

	/** La marque de chaque tireur. Non sauvegardée : elle dure quelques secondes. */
	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private HuntersMark() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
			if (!blocked) {
				mark(target, source);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> MARKS.clear());
	}

	private static void mark(LivingEntity target, DamageSource source) {
		if (!(source.getDirectEntity() instanceof AbstractArrow arrow) || source.getEntity() == null
				|| source.getEntity() == target) {
			return;
		}
		ItemStack weapon = arrow.getWeaponItem();
		int level = weapon == null ? 0 : ModEnchantments.level(weapon, ModEnchantments.HUNTERS_MARK);
		if (level <= 0) {
			return;
		}
		MARKS.put(source.getEntity().getUUID(),
				new Mark(target.getUUID(), target.level().getGameTime() + MARK_TICKS, level));
		target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS, 0, false, false), source.getEntity());
	}

	/** Les attaques sur une cible marquée font plus mal (les marques de plusieurs tireurs ne s'ajoutent pas). */
	static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
		if (MARKS.isEmpty() || source.getEntity() == null) {
			return amount;
		}
		long now = target.level().getGameTime();
		int level = 0;
		for (Mark mark : MARKS.values()) {
			if (mark.target().equals(target.getUUID()) && now < mark.until()) {
				level = Math.max(level, mark.level());
			}
		}
		return amount * (1.0F + BONUS_PER_LEVEL * level);
	}
}
