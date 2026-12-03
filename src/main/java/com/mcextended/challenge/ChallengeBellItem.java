package com.mcextended.challenge;

import com.mcextended.event.ChallengeKind;
import com.mcextended.event.EventManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Clic droit dans son monde : lance le défi, et la cloche va se poser au centre de la zone. */
public class ChallengeBellItem extends Item {
	private final ChallengeKind kind;

	public ChallengeBellItem(ChallengeKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	public ChallengeKind kind() {
		return kind;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		player.getCooldowns().addCooldown(player.getItemInHand(hand), 20);
		if (level.dimension() != kind.dimension()) {
			serverPlayer.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8F, 1.0F);
			return InteractionResult.FAIL;
		}
		if (EventManager.hasEvent(serverPlayer)) {
			serverPlayer.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8F, 1.0F);
			return InteractionResult.FAIL;
		}
		if (EventManager.start(kind.eventId(), serverPlayer, false) == null) {
			serverPlayer.level().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8F, 1.0F);
			return InteractionResult.FAIL;
		}
		// Usage unique : la cloche quitte la main, flotte au centre de la zone et éclate à la fin du défi.
		player.getItemInHand(hand).shrink(1);
		return InteractionResult.SUCCESS_SERVER;
	}
}
