package com.mcextended.client;

import com.mcextended.enchant.ModEnchantments;
import com.mcextended.enchant.Unnatural;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Prémonition (arc, arbalète) : pendant qu'on bande l'arc, ou qu'une arbalète chargée est en main, on suit la
 * trajectoire de la flèche. Le monstre qu'elle toucherait brille en rouge, seulement pour ce joueur : tout
 * se passe dans son jeu, le serveur n'en sait rien.
 */
public final class PremonitionClient {
	/** Contour rouge. */
	public static final int OUTLINE_COLOR = 0xFFFF2020;
	/** Ticks de vol simulés au plus (10 s). */
	private static final int MAX_TICKS = 200;
	/** Marge autour des monstres, comme pour une vraie flèche. */
	private static final double MARGIN = 0.3;

	private static int targetId = -1;

	private PremonitionClient() {
	}

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			Entity target = client.player == null ? null : predictTarget(client.player);
			targetId = target == null ? -1 : target.getId();
		});
	}

	public static boolean isTarget(Entity entity) {
		return targetId != -1 && entity.getId() == targetId;
	}

	/** Le monstre que toucherait le tir, ou {@code null} (pas d'arc bandé ni d'arbalète chargée, ou aucun monstre). */
	public static @Nullable Entity predictTarget(Player player) {
		float speed = 0.0F;
		boolean gravity = true;
		double straight = 0.0;
		if (player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem && hasPremonition(player.getUseItem())) {
			// Contre nature : tout droit sur les 40 premiers blocs.
			straight = Unnatural.has(player.getUseItem()) ? Unnatural.STRAIGHT_DISTANCE : 0.0;
			float power = BowItem.getPowerForTime(player.getTicksUsingItem());
			// En dessous, l'arc ne tire pas.
			speed = power < 0.1F ? 0.0F : power * 3.0F;
		} else {
			for (InteractionHand hand : InteractionHand.values()) {
				ItemStack stack = player.getItemInHand(hand);
				if (stack.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(stack) && hasPremonition(stack)) {
					boolean rocket = stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY)
							.contains(Items.FIREWORK_ROCKET);
					speed = rocket ? 1.6F : 3.15F;
					gravity = !rocket;
					break;
				}
			}
		}
		if (speed <= 0.0F) {
			return null;
		}
		return simulate(player, player.getEyePosition().subtract(0.0, 0.1, 0.0),
				player.getLookAngle().scale(speed), gravity, straight);
	}

	private static boolean hasPremonition(ItemStack stack) {
		return ModEnchantments.level(stack, ModEnchantments.PREMONITION) > 0;
	}

	/** Suit la flèche tick par tick (comme le jeu : déplacement, freinage de 1 %, chute de 0,05). */
	private static @Nullable Entity simulate(Player player, Vec3 position, Vec3 velocity, boolean gravity, double straight) {
		Level level = player.level();
		Vec3 start = position;
		for (int tick = 0; tick < MAX_TICKS && position.y > level.getMinY(); tick++) {
			Vec3 next = position.add(velocity);
			HitResult block = level.clip(new ClipContext(position, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (block.getType() != HitResult.Type.MISS) {
				next = block.getLocation();
			}
			Entity hit = null;
			double best = Double.MAX_VALUE;
			for (Entity entity : level.getEntities(player, new AABB(position, next).inflate(1.0),
					entity -> entity instanceof Mob && entity.isAlive() && !entity.isSpectator())) {
				var clip = entity.getBoundingBox().inflate(MARGIN).clip(position, next);
				if (clip.isPresent() && position.distanceToSqr(clip.get()) < best) {
					best = position.distanceToSqr(clip.get());
					hit = entity;
				}
			}
			if (hit != null) {
				return hit;
			}
			if (block.getType() != HitResult.Type.MISS) {
				return null;
			}
			position = next;
			velocity = velocity.scale(0.99);
			if (gravity && position.distanceToSqr(start) > straight * straight) {
				velocity = velocity.subtract(0.0, 0.05, 0.0);
			}
		}
		return null;
	}
}
