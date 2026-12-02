package com.mcextended.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Ce que le modèle du Dévoreur a besoin de savoir pour s'animer. */
public class DevourerRenderState extends LivingEntityRenderState {
	/** Avancement de la morsure (0 → 1), pour ouvrir grand les pinces. */
	public float attackAnim;
	/** Endormi dans son nid : enroulé sur lui-même. */
	public boolean dormant;
	/** Le grand Dévoreur : son corps suit le chemin de sa tête (les bébés gardent leur corps droit). */
	public boolean trail;
	/** Pour chaque segment, sa place et sa rotation dans le repère du modèle (calculées par le rendu). */
	public final float[] segmentX = new float[DevourerModel.SEGMENTS];
	public final float[] segmentY = new float[DevourerModel.SEGMENTS];
	public final float[] segmentZ = new float[DevourerModel.SEGMENTS];
	public final float[] segmentYRot = new float[DevourerModel.SEGMENTS];
	/** De combien de blocs il est enfoncé dans le sol. */
	public float sink;
}
