package com.mcextended.drink;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Les fruits d'un smoothie : chacun apporte son effet, deux fois le même fruit double la durée. */
public enum SmoothieFruit implements StringRepresentable {
	APPLE("apple", Items.APPLE, MobEffects.REGENERATION, 5),
	GOLDEN_APPLE("golden_apple", Items.GOLDEN_APPLE, MobEffects.ABSORPTION, 60),
	MELON("melon", Items.MELON_SLICE, DrinkEffects.SLOW_HUNGER, 45),
	SWEET_BERRIES("sweet_berries", Items.SWEET_BERRIES, MobEffects.SPEED, 30),
	GLOW_BERRIES("glow_berries", Items.GLOW_BERRIES, MobEffects.NIGHT_VISION, 30),
	CHORUS("chorus_fruit", Items.CHORUS_FRUIT, MobEffects.SLOW_FALLING, 20);

	public static final Codec<SmoothieFruit> CODEC = StringRepresentable.fromEnum(SmoothieFruit::values);
	public static final StreamCodec<ByteBuf, SmoothieFruit> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[i], SmoothieFruit::ordinal);

	private final String id;
	public final Item item;
	private final Holder<MobEffect> effect;
	private final int seconds;

	SmoothieFruit(String id, Item item, Holder<MobEffect> effect, int seconds) {
		this.id = id;
		this.item = item;
		this.effect = effect;
		this.seconds = seconds;
	}

	public static @Nullable SmoothieFruit of(ItemStack stack) {
		for (SmoothieFruit fruit : values()) {
			if (stack.is(fruit.item)) {
				return fruit;
			}
		}
		return null;
	}

	/** Les fruits triés, ou {@code null} si ce n'est pas un smoothie (que des fruits, au moins 2 différents). */
	public static @Nullable List<SmoothieFruit> mix(List<ItemStack> ingredients) {
		List<SmoothieFruit> fruits = new ArrayList<>();
		for (ItemStack stack : ingredients) {
			SmoothieFruit fruit = of(stack);
			if (fruit == null) {
				return null;
			}
			fruits.add(fruit);
		}
		// Triés : deux smoothies identiques s'empilent, quel que soit l'ordre des fruits.
		fruits.sort(null);
		return fruits.stream().distinct().count() >= 2 ? List.copyOf(fruits) : null;
	}

	public static List<MobEffectInstance> effects(List<SmoothieFruit> fruits) {
		Map<SmoothieFruit, Integer> seconds = new EnumMap<>(SmoothieFruit.class);
		fruits.forEach(fruit -> seconds.merge(fruit, fruit.seconds, Integer::sum));
		return seconds.entrySet().stream().map(entry -> new MobEffectInstance(entry.getKey().effect, entry.getValue() * 20)).toList();
	}

	@Override
	public String getSerializedName() {
		return id;
	}
}
