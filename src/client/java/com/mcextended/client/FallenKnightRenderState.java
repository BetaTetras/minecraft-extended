package com.mcextended.client;

import com.mcextended.knight.FallenKnightEntity;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Ce qu'il faut pour dessiner le Chevalier déchu à un instant donné. */
public class FallenKnightRenderState extends HumanoidRenderState {
	/** 1 = à genoux, 0 = debout (entre les deux pendant qu'il se relève). */
	public float kneel;
	public FallenKnightEntity.Combo combo = FallenKnightEntity.Combo.NONE;
	/** Avancement du geste qui annonce le combo (0 à 1). */
	public float windup;
	/** Changement de phase : épée levée vers le ciel (0 à 1). */
	public float stagger;
	public int phase = 1;
	/** La garde : épée en travers devant lui (0 à 1). */
	public float guard;
}
