package com.mcextended.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Un tentacule du Calamar géant : 10 segments empilés (chacun enfant du précédent, donc les courbures
 * s'additionnent) et une pointe, plus un « tronc » qui descend dans le vide sous le pied.
 *
 * <p>Tous les segments ont la même boîte ; ils s'amincissent grâce à l'échelle (12 % de moins à chaque segment,
 * qui se cumule). L'intérieur du tentacule (les ventouses) est vers -Z, c'est-à-dire vers l'île.
 * Positions dans la texture : voir {@code art/textures/entity/tentacule_calamar.py}.
 */
public class KrakenTentacleModel extends EntityModel<KrakenTentacleRenderState> {
	public static final int SEGMENTS = 10;
	/** Le tronc descend loin sous l'île (environ 45 blocs) : vu d'en dessous, le tentacule sort bien du vide. */
	public static final int TRUNK = 34;
	/** Le tronc s'épaissit seulement sur ses premiers segments. */
	private static final int TRUNK_GROWING = 6;
	/** Chaque segment est 12 % plus fin que le précédent. */
	private static final float TAPER = 0.88F;
	private static final float TRUNK_GROW = 1.05F;

	private final ModelPart[] segments = new ModelPart[SEGMENTS];
	private final ModelPart[] trunk = new ModelPart[TRUNK];
	private final ModelPart tip;

	public KrakenTentacleModel(ModelPart root) {
		super(root);
		ModelPart part = root;
		for (int i = 0; i < SEGMENTS; i++) {
			part = part.getChild("segment" + i);
			segments[i] = part;
		}
		tip = part.getChild("tip");
		part = root;
		for (int i = 0; i < TRUNK; i++) {
			part = part.getChild("trunk" + i);
			trunk[i] = part;
		}
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition parent = root;
		for (int i = 0; i < SEGMENTS; i++) {
			CubeListBuilder cubes = CubeListBuilder.create()
					.texOffs(0, 0).addBox(-10.0F, -16.0F, -10.0F, 20.0F, 16.0F, 20.0F)
					// Une ventouse sur la face intérieure.
					.texOffs(0, 40).addBox(-4.0F, -12.0F, -12.0F, 8.0F, 8.0F, 2.0F);
			parent = parent.addOrReplaceChild("segment" + i, cubes, PartPose.offset(0.0F, i == 0 ? 0.0F : -16.0F, 0.0F));
		}
		parent.addOrReplaceChild("tip", CubeListBuilder.create()
						.texOffs(80, 0).addBox(-6.0F, -14.0F, -6.0F, 12.0F, 14.0F, 12.0F),
				PartPose.offset(0.0F, -16.0F, 0.0F));
		parent = root;
		for (int i = 0; i < TRUNK; i++) {
			parent = parent.addOrReplaceChild("trunk" + i, CubeListBuilder.create()
							.texOffs(0, 0).addBox(-10.0F, 0.0F, -10.0F, 20.0F, 16.0F, 20.0F),
					PartPose.offset(0.0F, i == 0 ? 0.0F : 16.0F, 0.0F));
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(KrakenTentacleRenderState state) {
		super.setupAnim(state);
		for (int i = 0; i < SEGMENTS; i++) {
			segments[i].xRot = state.bend[i];
			float taper = i == 0 ? 1.0F : TAPER;
			segments[i].xScale = taper;
			segments[i].zScale = taper;
		}
		tip.xRot = state.bend[SEGMENTS];
		tip.xScale = TAPER;
		tip.zScale = TAPER;
		trunk[0].visible = state.showTrunk;
		for (int i = 0; i < TRUNK; i++) {
			// Le tronc ondule un peu, en sens inverse du bas du tentacule.
			// Il ondule doucement sur toute sa longueur (une courbure qui change de sens, sans s'enrouler).
			trunk[i].xRot = -state.bend[0] * (i == 0 ? 0.15F : 0.0F) + state.trunkWave * 0.05F * Mth.sin(i * 0.3F + 0.5F);
			float grow = i == 0 || i > TRUNK_GROWING ? 1.0F : TRUNK_GROW;
			trunk[i].xScale = grow;
			trunk[i].zScale = grow;
		}
	}
}
