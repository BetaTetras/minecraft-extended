package com.mcextended.drink;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Une boisson en bouteille : elle donne ses effets une fois bue, et l'ivresse si c'est un alcool. */
public class DrinkItem extends Item {
	private static final int TRACKER_RADIUS = 40;
	private static final int BREATH_RANGE = 8;

	private final Drink drink;

	public DrinkItem(Drink drink, Properties properties) {
		super(properties);
		this.drink = drink;
	}

	private static Fermentation quality(ItemStack stack) {
		return stack.getOrDefault(DrinkContent.QUALITY, Fermentation.YOUNG);
	}

	private List<MobEffectInstance> effects(ItemStack stack) {
		return drink == Drink.SMOOTHIE ? SmoothieFruit.effects(stack.getOrDefault(DrinkContent.FRUITS, List.of())) : drink.effects(quality(stack));
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
		if (level instanceof ServerLevel server) {
			// Avant le « super », qui retire la boisson de la pile.
			if (drink.alcohol > 0 && drinker instanceof ServerPlayer player) {
				Drunkenness.add(player, drink.alcohol);
			}
			special(server, drinker, quality(stack));
			effects(stack).forEach(drinker::addEffect);
		}
		return super.finishUsingItem(stack, level, drinker);
	}

	/** Ce qu'une boisson fait en plus de ses effets de potion. */
	private void special(ServerLevel level, LivingEntity drinker, Fermentation quality) {
		switch (drink) {
			case GROG -> drinker.heal(4.0F * quality.duration);
			case HONEY_SYRUP -> drinker.heal(4.0F);
			case APPLE_JUICE -> remove(drinker, MobEffects.HUNGER, MobEffects.POISON);
			case HERBAL_TEA -> remove(drinker, MobEffects.SLOWNESS, MobEffects.WEAKNESS);
			case COFFEE -> sober(drinker, 2);
			case CHOCOLATE_MILK -> {
				sober(drinker, Drunkenness.MAX);
				drinker.getActiveEffects().stream().map(MobEffectInstance::getEffect)
						.filter(effect -> effect.value().getCategory() == MobEffectCategory.HARMFUL).toList().forEach(drinker::removeEffect);
			}
			// Plus on est ivre, plus on frappe fort (Force III au plus).
			case BLOOD_MOON -> drinker.addEffect(new MobEffectInstance(MobEffects.STRENGTH, Math.round(60 * 20 * quality.duration),
					Math.clamp(Drunkenness.level(drinker) - 1 + quality.bonus, 0, 2)));
			case TRACKER_EYE -> level.getEntitiesOfClass(LivingEntity.class, drinker.getBoundingBox().inflate(TRACKER_RADIUS), entity -> entity instanceof Enemy)
					.forEach(monster -> monster.addEffect(new MobEffectInstance(MobEffects.GLOWING, Math.round(30 * 20 * quality.duration)), drinker));
			case EMBER_BREATH -> breatheFire(level, drinker, quality);
			default -> {
			}
		}
	}

	@SafeVarargs
	private static void remove(LivingEntity drinker, Holder<MobEffect>... effects) {
		for (Holder<MobEffect> effect : effects) {
			drinker.removeEffect(effect);
		}
	}

	private static void sober(LivingEntity drinker, int levels) {
		if (drinker instanceof ServerPlayer player && Drunkenness.level(player) > 0) {
			Drunkenness.add(player, -levels);
		}
	}

	/** Un cône de flammes devant le buveur : brûle, blesse et repousse (ni les joueurs, ni ses animaux). */
	private static void breatheFire(ServerLevel level, LivingEntity drinker, Fermentation quality) {
		Vec3 eye = drinker.getEyePosition();
		Vec3 look = drinker.getLookAngle();
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, drinker.getBoundingBox().inflate(BREATH_RANGE))) {
			Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
			if (target == drinker || target instanceof Player || target.isAlliedTo(drinker) || to.length() > BREATH_RANGE
					|| to.normalize().dot(look) < 0.75 || !drinker.hasLineOfSight(target)) {
				continue;
			}
			target.igniteForSeconds(5.0F * quality.duration);
			target.hurtServer(level, drinker instanceof Player player ? level.damageSources().playerAttack(player) : level.damageSources().mobAttack(drinker),
					6.0F * quality.duration);
			target.knockback(1.0, -look.x, -look.z);
		}
		for (int i = 1; i <= BREATH_RANGE * 2; i++) {
			Vec3 at = eye.add(look.scale(i * 0.5));
			double spread = i * 0.06;
			level.sendParticles(ParticleTypes.FLAME, at.x, at.y - 0.2, at.z, 3 + i / 2, spread, spread, spread, 0.02);
		}
		level.playSound(null, drinker.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		if (drink.maker == Drink.Maker.BARREL) {
			lines.accept(Component.translatable("mcextended.drink.quality." + quality(stack).id).withStyle(ChatFormatting.GOLD));
		}
		for (MobEffectInstance effect : effects(stack)) {
			MutableComponent line = Component.translatable(effect.getDescriptionId());
			if (effect.getAmplifier() > 0) {
				line.append(" ").append(Component.translatable("enchantment.level." + (effect.getAmplifier() + 1)));
			}
			int seconds = effect.getDuration() / 20;
			lines.accept(line.append(" (" + seconds / 60 + ":" + String.format("%02d", seconds % 60) + ")").withStyle(ChatFormatting.BLUE));
		}
		switch (drink) {
			case GROG, HONEY_SYRUP, APPLE_JUICE, HERBAL_TEA, COFFEE, CHOCOLATE_MILK, BLOOD_MOON, TRACKER_EYE, EMBER_BREATH, END_SODA ->
					lines.accept(Component.translatable("item.mcextended." + drink.id + ".desc").withStyle(ChatFormatting.BLUE));
			default -> {
			}
		}
		if (drink.alcohol > 0) {
			lines.accept(Component.translatable("mcextended.drink.alcohol", drink.alcohol).withStyle(ChatFormatting.RED));
		}
	}
}
