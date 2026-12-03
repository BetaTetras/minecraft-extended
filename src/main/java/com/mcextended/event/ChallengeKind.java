package com.mcextended.event;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Les 3 cloches de défi : chacune ne sonne que dans son monde, avec ses monstres et son butin. Overworld < Nether < End. */
public enum ChallengeKind {
	OVERWORLD("defi", "overworld", Level.OVERWORLD),
	NETHER("defi_nether", "nether", Level.NETHER),
	END("defi_end", "end", Level.END);

	private final String eventId;
	private final String name;
	private final ResourceKey<Level> dimension;

	ChallengeKind(String eventId, String name, ResourceKey<Level> dimension) {
		this.eventId = eventId;
		this.name = name;
		this.dimension = dimension;
	}

	/** Identifiant de l'événement ({@code /elite evenement defi_nether}…). */
	public String eventId() {
		return eventId;
	}

	/** Suffixe des noms d'objet et de texture ({@code challenge_bell_nether}…). */
	public String suffix() {
		return name;
	}

	public ResourceKey<Level> dimension() {
		return dimension;
	}
}
