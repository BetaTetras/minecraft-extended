package com.mcextended.client;

import com.mcextended.knight.FallenKnightEntity;
import com.mcextended.knight.KnightContent;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.sounds.Music;
import org.jspecify.annotations.Nullable;

/** Côté client du Chevalier déchu : son rendu et sa musique. */
public final class FallenKnightClient {
	/** Sa musique, en boucle et sans attente, qui coupe celle du jeu. */
	private static final Music MUSIC = new Music(KnightContent.MUSIC, 0, 0, true);
	private static final double MUSIC_RANGE = 40.0;

	private FallenKnightClient() {
	}

	static void register() {
		EntityModelLayerRegistry.registerModelLayer(FallenKnightRenderer.LAYER, FallenKnightModel::createBodyLayer);
		EntityRenderers.register(FallenKnightEntity.TYPE, FallenKnightRenderer::new);
	}

	/** La musique à jouer : la sienne si un Chevalier déchu se bat à moins de 40 blocs, sinon rien de spécial. */
	public static @Nullable Music music() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return null;
		}
		boolean fighting = !minecraft.level.getEntitiesOfClass(FallenKnightEntity.class,
				minecraft.player.getBoundingBox().inflate(MUSIC_RANGE), FallenKnightEntity::isFighting).isEmpty();
		return fighting ? MUSIC : null;
	}
}
