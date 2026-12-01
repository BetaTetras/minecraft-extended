package com.mcextended.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Ce que le modèle du Dévoreur a besoin de savoir pour s'animer. */
public class DevourerRenderState extends LivingEntityRenderState {
	/** Avancement de la morsure (0 → 1), pour ouvrir grand les pinces. */
	public float attackAnim;
	/** Endormi dans son nid : enroulé sur lui-même. */
	public boolean dormant;
}
