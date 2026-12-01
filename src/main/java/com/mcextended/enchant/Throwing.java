package com.mcextended.enchant;

import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

/**
 * Lancée (épée, hache, lance ; I à III) : accroupi + clic droit lance l'arme. Elle fait les dégâts d'un coup
 * normal et coûte 3 de durabilité. I : l'arme reste là où elle tombe ; II : ses enchantements s'appliquent à
 * la cible ; III : elle revient au lanceur comme un trident avec Loyauté.
 */
public final class Throwing {
	public static final int DURABILITY_COST = 3;
	public static final float SPEED = 2.5F;
	/** Petit délai entre deux lancers (utile en créatif, où l'arme reste en main). */
	public static final int COOLDOWN_TICKS = 10;

	private Throwing() {
	}

	static void register() {
		ThrownWeapon.init();
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack weapon = player.getItemInHand(hand);
			if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || player.isSpectator()
					|| ModEnchantments.level(weapon, ModEnchantments.THROWING) <= 0
					|| player.getCooldowns().isOnCooldown(weapon)) {
				return InteractionResult.PASS;
			}
			if (level instanceof ServerLevel) {
				throwWeapon(player);
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** Lance l'arme tenue en main ; renvoie l'arme lancée, ou {@code null} si elle s'est cassée. */
	public static ThrownWeapon throwWeapon(Player player) {
		ItemStack weapon = player.getMainHandItem();
		// Les dégâts d'un coup normal : l'attribut d'attaque, arme en main (avec Force, l'armure en rubis…).
		float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		player.getCooldowns().addCooldown(weapon, COOLDOWN_TICKS);
		weapon.hurtAndBreak(DURABILITY_COST, player, InteractionHand.MAIN_HAND);
		if (weapon.isEmpty()) {
			return null;
		}
		ThrownWeapon thrown = new ThrownWeapon(player.level(), player, weapon.copyWithCount(1), damage);
		thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, SPEED, 1.0F);
		if (player.hasInfiniteMaterials()) {
			thrown.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
		} else {
			weapon.shrink(1);
		}
		player.level().addFreshEntity(thrown);
		player.level().playSound(null, thrown, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		player.awardStat(Stats.ITEM_USED.get(thrown.getItem().getItem()));
		return thrown;
	}
}
