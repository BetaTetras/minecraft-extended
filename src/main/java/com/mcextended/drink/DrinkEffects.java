package com.mcextended.drink;

import com.mcextended.MinecraftExtended;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Les effets propres aux boissons (voir {@code DrinkLivingEntityMixin}, {@code DrinkPlayerMixin} et {@link Fizz}). */
public final class DrinkEffects {
	/** Ne gèle pas dans la neige poudreuse. */
	public static final Holder<MobEffect> WARMTH = register("warmth", 0xE8762C);
	/** La faim descend deux fois moins vite. */
	public static final Holder<MobEffect> SLOW_HUNGER = register("slow_hunger", 0xE8484C);
	/** Petits sauts de téléportation au clic droit. */
	public static final Holder<MobEffect> FIZZY = register("fizzy", 0xB56FD6);

	private static class Effect extends MobEffect {
		Effect(int color) {
			super(MobEffectCategory.BENEFICIAL, color);
		}
	}

	private DrinkEffects() {
	}

	private static Holder<MobEffect> register(String name, int color) {
		return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, MinecraftExtended.id(name), new Effect(color));
	}
}
