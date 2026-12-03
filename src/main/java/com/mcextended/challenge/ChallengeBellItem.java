package com.mcextended.challenge;

import com.mcextended.event.ChallengeEvent;
import com.mcextended.event.ChallengeKind;
import com.mcextended.event.EventManager;
import com.mcextended.event.WorldEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Clic droit dans son monde : lance le défi ; pendant une pause entre deux vagues, l'arrête en gardant le butin. */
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
		for (WorldEvent event : EventManager.active()) {
			if (event instanceof ChallengeEvent challenge && !challenge.isFinished() && challenge.playerId().equals(player.getUUID())) {
				return challenge.tryCashOut(serverPlayer) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
			}
		}
		if (level.dimension() != kind.dimension()) {
			serverPlayer.displayClientMessage(Component.translatable("mcextended.event.defi.wrong_world." + kind.suffix()), true);
			return InteractionResult.FAIL;
		}
		if (EventManager.hasEvent(serverPlayer)) {
			serverPlayer.displayClientMessage(Component.translatable("mcextended.event.defi.busy"), true);
			return InteractionResult.FAIL;
		}
		if (EventManager.start(kind.eventId(), serverPlayer, false) == null) {
			serverPlayer.displayClientMessage(Component.translatable("mcextended.command.event.cannot_start.defi"), true);
			return InteractionResult.FAIL;
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
