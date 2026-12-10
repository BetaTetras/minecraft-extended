package com.mcextended.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** Ce qu'il faut pour dessiner un tentacule du Calamar géant à un instant donné. */
public class KrakenTentacleRenderState extends EntityRenderState {
	/** Le pied du tentacule (au bord de l'île), par rapport à la position de l'entité. */
	public float pivotX;
	public float pivotY;
	public float pivotZ;
	/** Direction vers laquelle il se penche (degrés, comme la rotation des entités). */
	public float yaw;
	/** De combien de blocs il est encore enfoncé dans le vide (quand il sort ou replonge). */
	public float sink;
	/** Courbure de chaque segment (radians, positif = vers l'île) ; la dernière case est la pointe. */
	public final float[] bend = new float[KrakenTentacleModel.SEGMENTS + 1];
	public float trunkWave;
	/** Lueur blanche de l'élan (0 à 1) et flash rouge quand il est touché. */
	public float flash;
	public boolean hurt;
	/** Le tronc qui descend dans le vide (caché pour le trophée). */
	public boolean showTrunk = true;
}
