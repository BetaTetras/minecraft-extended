package com.mcextended.enchant;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Terreur du Vide (bottes, niveau unique, seulement sur le livre du Calamar géant de l'End) : un joueur qui tombe
 * dans le vide est ramené sur le dernier bloc solide où il se tenait. Recharge de 10 minutes.
 */
public final class VoidTerror {
	/** On le rattrape dès qu'il passe sous le bas du monde (le vide ne blesse que 64 blocs plus bas). */
	private record Safe(ResourceKey<Level> dimension, Vec3 pos) {
	}

	private static final Map<UUID, Safe> LAST_SAFE = new HashMap<>();

	private VoidTerror() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				tick(player);
			}
		});
	}

	private static void tick(ServerPlayer player) {
		if (player.isSpectator() || !player.isAlive()) {
			return;
		}
		ServerLevel level = player.level();
		if (player.onGround()) {
			BlockPos below = player.getOnPos();
			if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
				LAST_SAFE.put(player.getUUID(), new Safe(level.dimension(), new Vec3(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5)));
			}
			return;
		}
		if (player.getY() >= level.getMinY() || player.getDeltaMovement().y >= 0.0) {
			return;
		}
		if (ModEnchantments.level(player.getItemBySlot(EquipmentSlot.FEET), ModEnchantments.VOID_TERROR) <= 0
				|| Cooldowns.VOID_TERROR.remaining(player) > 0) {
			return;
		}
		Safe safe = LAST_SAFE.get(player.getUUID());
		if (safe == null || safe.dimension() != level.dimension()) {
			return;
		}
		rescue(player, level, safe.pos());
	}

	/** Le ramène sur son dernier bloc solide. */
	public static void rescue(ServerPlayer player, ServerLevel level, Vec3 to) {
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.4, 0.8, 0.4, 0.1);
		player.teleportTo(level, to.x, to.y, to.z, java.util.Set.of(Relative.X_ROT, Relative.Y_ROT), 0.0F, 0.0F, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
		player.resetFallDistance();
		Cooldowns.VOID_TERROR.start(player);
		level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.6F);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, to.y + 1.0, to.z, 60, 0.4, 0.8, 0.4, 0.1);
	}

	/** Pour les tests : le dernier bloc solide retenu pour ce joueur. */
	public static Vec3 lastSafe(ServerPlayer player) {
		Safe safe = LAST_SAFE.get(player.getUUID());
		return safe == null ? null : safe.pos();
	}
}
