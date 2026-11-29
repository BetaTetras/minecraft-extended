package com.mcextended.event;

import net.minecraft.world.BossEvent;

/** Rareté d'un événement. */
public enum EventTier {
	/** Environ une nuit sur quatre. */
	COMMUN(BossEvent.BossBarColor.YELLOW, 0),
	/** Environ une nuit sur douze, menace 20+. */
	RARE(BossEvent.BossBarColor.BLUE, 1),
	/** Environ une nuit sur trente, menace 50+. */
	TRES_RARE(BossEvent.BossBarColor.RED, 2),
	/** ??? */
	SECRET(BossEvent.BossBarColor.PURPLE, 3);

	private final BossEvent.BossBarColor color;
	private final int rewardBonus;

	EventTier(BossEvent.BossBarColor color, int rewardBonus) {
		this.color = color;
		this.rewardBonus = rewardBonus;
	}

	public BossEvent.BossBarColor color() {
		return color;
	}

	/** Combien de rangs au-dessus de la menace actuelle vaut la récompense. */
	public int rewardBonus() {
		return rewardBonus;
	}
}
