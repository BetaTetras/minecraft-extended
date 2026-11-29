package com.mcextended.enchant;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Second souffle : un coup mortel laisse le joueur en vie, au prix du plastron, avec une recharge. */
public final class SecondWind {
	/** Part de la durabilité maximale du plastron consommée par un sauvetage. */
	public static final float DURABILITY_COST = 0.25F;

	private SecondWind() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !save(entity, source));
	}

	/** Sauve le joueur si c'est possible, et dit si c'est fait. */
	private static boolean save(LivingEntity entity, DamageSource source) {
		// Le vide et la commande /kill passent outre, comme pour le totem.
		if (!(entity instanceof ServerPlayer player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
		int level = ModEnchantments.level(chestplate, ModEnchantments.SECOND_WIND);
		if (level <= 0 || Cooldowns.SECOND_WIND.remaining(player) > 0) {
			return false;
		}
		if (chestplate.isDamageableItem()) {
			int cost = (int) Math.ceil(chestplate.getMaxDamage() * DURABILITY_COST);
			// Pas assez de durabilité : pas de sauvetage.
			if (chestplate.getMaxDamage() - chestplate.getDamageValue() < cost) {
				return false;
			}
			int damage = chestplate.getDamageValue() + cost;
			if (damage >= chestplate.getMaxDamage()) {
				Item item = chestplate.getItem();
				chestplate.shrink(1);
				player.onEquippedItemBroken(item, EquipmentSlot.CHEST);
			} else {
				chestplate.setDamageValue(damage);
			}
		}
		// Un cœur (2 points de vie) par niveau.
		player.setHealth(2.0F * level);
		Cooldowns.SECOND_WIND.start(player);
		player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.6F, 1.4F);
		player.displayClientMessage(Component.translatable("message.mcextended.second_wind"), true);
		return true;
	}
}
