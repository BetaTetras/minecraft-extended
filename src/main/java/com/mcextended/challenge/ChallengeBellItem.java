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
			serverPlayer.displayClientMessage(Component.translatable("mcextended.event.defi.wrong_world." + kind.suffix()), true);
			return InteractionResult.FAIL;
		}
		if (EventManager.hasEvent(serverPlayer)) {
			serverPlayer.displayClientMessage(Component.translatable("mcextended.event.defi.busy"), true);
			return InteractionResult.FAIL;
		}
		WorldEvent event = EventManager.start(kind.eventId(), serverPlayer, false);
		if (event == null) {
			serverPlayer.displayClientMessage(Component.translatable("mcextended.command.event.cannot_start.defi"), true);
			return InteractionResult.FAIL;
		}
		((ChallengeEvent) event).placeBell(player.getItemInHand(hand));
		return InteractionResult.SUCCESS_SERVER;
	}
}
