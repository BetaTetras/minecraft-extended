package com.mcextended.enchant;

import com.mcextended.knight.SpectralBlades;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * L'âme spectrale (épée, niveau unique, seulement sur le livre du Chevalier déchu) : une lame spectrale
 * flotte près de l'épaule du joueur. Après chaque coup d'épée, elle file frapper la même cible une fraction
 * de seconde plus tard : un second coup spectral à 50 % des dégâts du premier.
 */
public final class SpectralSoul {
	/** Le second coup fait la moitié des dégâts du premier (avant armure). */
	public static final float ECHO = 0.5F;
	/** Délai entre le coup d'épée et le coup de la lame, en ticks. */
	public static final int DELAY = 6;

	private static final class Blade {
		Display.ItemDisplay display;
		LivingEntity target;
		float damage;
		long strikeAt;
		/** 0 = flotte près du joueur, 1 = file vers la cible, 2 = revient. */
		int mode;
		int ticks;
	}

	private static final Map<UUID, Blade> BLADES = new HashMap<>();
	/** Vrai pendant le coup de la lame : il ne doit pas en déclencher un autre. */
	private static boolean echoing;

	private SpectralSoul() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
			if (echoing || blocked || base <= 0.0F || !(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player
					|| target == player || !has(player)) {
				return;
			}
			Blade blade = BLADES.get(player.getUUID());
			if (blade != null && blade.display != null) {
				blade.target = target;
				blade.damage = base * ECHO;
				blade.strikeAt = player.level().getGameTime() + DELAY;
				blade.mode = 1;
				blade.ticks = 0;
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(SpectralSoul::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			BLADES.values().forEach(blade -> SpectralBlades.remove(blade.display));
			BLADES.clear();
		});
	}

	public static boolean has(ServerPlayer player) {
		return player.getMainHandItem().is(ItemTags.SWORDS) && ModEnchantments.level(player.getMainHandItem(), ModEnchantments.SPECTRAL_SOUL) > 0;
	}

	/** La lame de ce joueur (pour les tests), ou null. */
	public static Display.ItemDisplay bladeOf(ServerPlayer player) {
		Blade blade = BLADES.get(player.getUUID());
		return blade == null ? null : blade.display;
	}

	private static void tick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Blade>> it = BLADES.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Blade> entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive() || player.isSpectator() || !has(player) || entry.getValue().display.isRemoved()
					|| entry.getValue().display.level() != player.level()) {
				SpectralBlades.remove(entry.getValue().display);
				it.remove();
			}
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isAlive() && !player.isSpectator() && has(player)) {
				Blade blade = BLADES.computeIfAbsent(player.getUUID(), id -> new Blade());
				if (blade.display == null) {
					blade.display = SpectralBlades.spawn((ServerLevel) player.level(), shoulder(player), 0.8F, 0);
				}
				move(player, blade);
			}
		}
	}

	/** Là où la lame flotte : au-dessus de l'épaule droite, avec un léger balancement. */
	private static Vec3 shoulder(ServerPlayer player) {
		float yaw = player.getYRot() * Mth.DEG_TO_RAD;
		double bob = Math.sin(player.tickCount * 0.1) * 0.1;
		// Droite du joueur = (-cos, sin) ; un peu en arrière.
		return player.position().add(-Mth.cos(yaw) * 0.75 + Mth.sin(yaw) * 0.3, 2.0 + bob, -Mth.sin(yaw) * 0.75 - Mth.cos(yaw) * 0.3);
	}

	private static void move(ServerPlayer player, Blade blade) {
		ServerLevel level = (ServerLevel) player.level();
		Vec3 rest = shoulder(player);
		blade.ticks++;
		switch (blade.mode) {
			case 1 -> {
				if (blade.target == null || !blade.target.isAlive() || blade.target.level() != level) {
					blade.mode = 2;
					blade.ticks = 0;
					return;
				}
				Vec3 aim = blade.target.getBoundingBox().getCenter();
				Vec3 pos = blade.display.position();
				long left = blade.strikeAt - level.getGameTime();
				Vec3 next = left <= 0 ? aim : pos.lerp(aim, 1.0 / Math.max(1, left));
				SpectralBlades.move(blade.display, next, aim.subtract(pos));
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, next.x, next.y, next.z, 1, 0.05, 0.05, 0.05, 0.0);
				if (left <= 0) {
					strike(level, player, blade.target, blade.damage);
					blade.mode = 2;
					blade.ticks = 0;
				}
			}
			case 2 -> {
				Vec3 pos = blade.display.position().lerp(rest, 0.35);
				SpectralBlades.move(blade.display, pos, new Vec3(0, -1, 0));
				if (blade.ticks > 8) {
					blade.mode = 0;
				}
			}
			default -> SpectralBlades.move(blade.display, rest, new Vec3(0, -1, 0));
		}
	}

	/** Le coup spectral : il passe outre la courte invulnérabilité laissée par le coup d'épée. */
	public static void strike(ServerLevel level, ServerPlayer player, LivingEntity target, float damage) {
		echoing = true;
		try {
			target.invulnerableTime = 0;
			target.hurtServer(level, level.damageSources().playerAttack(player), damage);
		} finally {
			echoing = false;
		}
		level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 8, 0.2, 0.3, 0.2, 0.02);
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.6F);
	}
}
