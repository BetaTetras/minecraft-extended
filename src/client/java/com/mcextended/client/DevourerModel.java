package com.mcextended.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Modèle du Dévoreur : un mille-pattes cuirassé.
 *
 * <p>Une tête (pinces, antennes, yeux) suivie de 8 segments. Chaque segment porte une plaque de roche,
 * une crête, un ventre et une paire de pattes. L'avant est vers -Z. Le moteur réduit le modèle de moitié
 * (voir {@link DevourerRenderer}) : une unité du modèle vaut donc 1/32 de bloc avant la taille ×5.
 *
 * <p>Les positions dans la texture (texOffs) sont les mêmes que dans {@code art/textures/entity/devoreur.py}.
 */
public class DevourerModel extends EntityModel<DevourerRenderState> {
	public static final int SEGMENTS = 8;
	private static final float STEP = 5.0F;
	private static final float HEAD_Z = -20.0F;
	private static final int[] PLATE_W = {12, 14, 14, 14, 13, 12, 10, 8};
	private static final int[][] PLATE_UV = {{0, 0}, {36, 0}, {76, 0}, {0, 10}, {40, 10}, {78, 10}, {0, 20}, {32, 20}};
	/** Ventre et crête : une position de texture par largeur de segment. */
	private static final int[][] BELLY_UV = {{0, 32}, {26, 32}, {26, 32}, {26, 32}, {56, 32}, {0, 32}, {84, 32}, {106, 32}};
	private static final int[][] RIDGE_UV = {{0, 39}, {20, 39}, {20, 39}, {20, 39}, {44, 39}, {0, 39}, {66, 39}, {82, 39}};
	private static final float LEG_DOWN = 0.45F;

	private final ModelPart head;
	private final ModelPart rightMandible;
	private final ModelPart leftMandible;
	private final ModelPart rightAntenna;
	private final ModelPart leftAntenna;
	private final ModelPart[] segments = new ModelPart[SEGMENTS];
	private final ModelPart[] rightLegs = new ModelPart[SEGMENTS];
	private final ModelPart[] leftLegs = new ModelPart[SEGMENTS];

	public DevourerModel(ModelPart root) {
		super(root);
		this.head = root.getChild("head");
		this.rightMandible = head.getChild("right_mandible");
		this.leftMandible = head.getChild("left_mandible");
		this.rightAntenna = head.getChild("right_antenna");
		this.leftAntenna = head.getChild("left_antenna");
		for (int i = 0; i < SEGMENTS; i++) {
			segments[i] = root.getChild("segment" + i);
			rightLegs[i] = segments[i].getChild("right_leg");
			leftLegs[i] = segments[i].getChild("left_leg");
		}
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Tête : bloc cuirassé + dessous (mâchoire).
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
						.texOffs(60, 20).addBox(-5.0F, -4.0F, -3.5F, 10.0F, 5.0F, 7.0F)
						.texOffs(94, 20).addBox(-4.0F, 1.0F, -3.0F, 8.0F, 2.0F, 5.0F),
				PartPose.offset(0.0F, 18.0F, HEAD_Z));

		// Pinces : une base qui part vers l'avant, puis une pointe recourbée vers l'intérieur.
		PartDefinition rightMandible = head.addOrReplaceChild("right_mandible", CubeListBuilder.create()
						.texOffs(0, 44).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F),
				PartPose.offset(3.5F, 1.0F, -3.0F));
		rightMandible.addOrReplaceChild("tip", CubeListBuilder.create()
						.texOffs(14, 44).addBox(-0.5F, -1.0F, -4.0F, 1.0F, 2.0F, 4.0F),
				PartPose.offsetAndRotation(0.0F, 0.0F, -4.5F, 0.0F, 0.9F, 0.0F));
		PartDefinition leftMandible = head.addOrReplaceChild("left_mandible", CubeListBuilder.create().mirror()
						.texOffs(0, 44).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 5.0F),
				PartPose.offset(-3.5F, 1.0F, -3.0F));
		leftMandible.addOrReplaceChild("tip", CubeListBuilder.create().mirror()
						.texOffs(14, 44).addBox(-0.5F, -1.0F, -4.0F, 1.0F, 2.0F, 4.0F),
				PartPose.offsetAndRotation(0.0F, 0.0F, -4.5F, 0.0F, -0.9F, 0.0F));

		// Antennes : fines, pointées vers l'avant et vers le haut.
		head.addOrReplaceChild("right_antenna", CubeListBuilder.create()
						.texOffs(24, 44).addBox(-0.5F, -0.5F, -7.0F, 1.0F, 1.0F, 7.0F),
				PartPose.offset(2.0F, -3.5F, -3.0F));
		head.addOrReplaceChild("left_antenna", CubeListBuilder.create().mirror()
						.texOffs(24, 44).addBox(-0.5F, -0.5F, -7.0F, 1.0F, 1.0F, 7.0F),
				PartPose.offset(-2.0F, -3.5F, -3.0F));

		for (int i = 0; i < SEGMENTS; i++) {
			int w = PLATE_W[i];
			float half = w / 2.0F;
			// Plaque (y 15 → 19), crête par-dessus, ventre en dessous. Le pivot est au milieu du segment.
			PartDefinition segment = root.addOrReplaceChild("segment" + i, CubeListBuilder.create()
							.texOffs(PLATE_UV[i][0], PLATE_UV[i][1]).addBox(-half, -3.0F, -3.0F, w, 4.0F, 6.0F)
							.texOffs(RIDGE_UV[i][0], RIDGE_UV[i][1]).addBox(-half + 3.0F, -4.0F, -2.5F, w - 6.0F, 1.0F, 4.0F)
							.texOffs(BELLY_UV[i][0], BELLY_UV[i][1]).addBox(-half + 2.0F, 1.0F, -2.5F, w - 4.0F, 2.0F, 5.0F),
					PartPose.offset(0.0F, 18.0F, HEAD_Z + 5.0F + i * STEP));

			// Pattes : un fémur qui part sur le côté en descendant, puis un tibia presque vertical.
			PartDefinition right = segment.addOrReplaceChild("right_leg", CubeListBuilder.create()
							.texOffs(54, 44).addBox(0.0F, -0.5F, -0.5F, 6.0F, 1.0F, 1.0F),
					PartPose.offsetAndRotation(half - 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, LEG_DOWN));
			right.addOrReplaceChild("shin", CubeListBuilder.create()
							.texOffs(68, 44).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F),
					PartPose.offsetAndRotation(5.5F, 0.0F, 0.0F, 0.0F, 0.0F, -LEG_DOWN - 0.2F));
			PartDefinition left = segment.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
							.texOffs(54, 44).addBox(-6.0F, -0.5F, -0.5F, 6.0F, 1.0F, 1.0F),
					PartPose.offsetAndRotation(-half + 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, -LEG_DOWN));
			left.addOrReplaceChild("shin", CubeListBuilder.create().mirror()
							.texOffs(68, 44).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F),
					PartPose.offsetAndRotation(-5.5F, 0.0F, 0.0F, 0.0F, 0.0F, LEG_DOWN + 0.2F));

			// Deux pointes au bout de la queue.
			if (i == SEGMENTS - 1) {
				segment.addOrReplaceChild("right_cercus", CubeListBuilder.create()
								.texOffs(40, 44).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 6.0F),
						PartPose.offsetAndRotation(2.0F, -1.0F, 2.5F, 0.3F, 0.35F, 0.0F));
				segment.addOrReplaceChild("left_cercus", CubeListBuilder.create().mirror()
								.texOffs(40, 44).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 6.0F),
						PartPose.offsetAndRotation(-2.0F, -1.0F, 2.5F, 0.3F, -0.35F, 0.0F));
			}
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	@Override
	public void setupAnim(DevourerRenderState state) {
		super.setupAnim(state);
		float walk = state.walkAnimationPos;
		float speed = Math.min(state.walkAnimationSpeed, 1.0F);
		float age = state.ageInTicks;

		// Ondulation : une vague qui parcourt le corps de la tête à la queue, plus forte quand il avance.
		float wave = walk * 0.45F + age * 0.06F;
		float amplitude = 0.5F + 1.5F * speed;
		for (int i = 0; i < SEGMENTS; i++) {
			float phase = wave - (i + 1) * 0.75F;
			segments[i].x = Mth.sin(phase) * amplitude * (0.6F + i * 0.08F);
			segments[i].yRot = Mth.cos(phase) * 0.12F * amplitude;
		}
		float headPhase = wave;
		head.x = Mth.sin(headPhase) * amplitude * 0.5F;
		head.yRot = Mth.cos(headPhase) * 0.1F * amplitude + state.yRot * Mth.DEG_TO_RAD * 0.5F;
		head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.3F;

		// Pattes : chaque paire avance un peu après la précédente (vague), les deux côtés en opposition.
		float stride = walk * 1.3F;
		float legSpeed = 0.15F + 0.85F * speed;
		for (int i = 0; i < SEGMENTS; i++) {
			float phase = stride - i * 0.9F;
			float rightSwing = Mth.cos(phase);
			float leftSwing = Mth.cos(phase + Mth.PI);
			// Le fémur balaie d'avant en arrière ; il se soulève pendant qu'il revient vers l'avant.
			rightLegs[i].yRot = rightSwing * 0.45F * legSpeed;
			rightLegs[i].zRot = LEG_DOWN - Math.max(0.0F, Mth.sin(phase)) * 0.4F * legSpeed;
			leftLegs[i].yRot = leftSwing * 0.45F * legSpeed;
			leftLegs[i].zRot = -LEG_DOWN + Math.max(0.0F, Mth.sin(phase + Mth.PI)) * 0.4F * legSpeed;
		}

		// Pinces : elles claquent doucement au repos, s'ouvrent grand avant de mordre.
		float snap = Mth.sin(age * 0.18F) * 0.5F + 0.5F;
		float bite = state.attackAnim > 0.0F ? Mth.sin(state.attackAnim * Mth.PI) : 0.0F;
		float open = 0.15F + snap * 0.3F + bite * 0.6F;
		rightMandible.yRot = -open;
		leftMandible.yRot = open;

		// Antennes : elles balaient lentement, chacune à son rythme.
		rightAntenna.xRot = -0.45F + Mth.sin(age * 0.11F) * 0.15F;
		rightAntenna.yRot = -0.35F + Mth.cos(age * 0.07F) * 0.15F;
		leftAntenna.xRot = -0.45F + Mth.sin(age * 0.11F + 1.7F) * 0.15F;
		leftAntenna.yRot = 0.35F + Mth.cos(age * 0.07F + 1.1F) * 0.15F;

		if (state.trail) {
			followTrail(state);
		}
		if (state.dormant) {
			coil(age);
		}
	}

	/**
	 * Le grand Dévoreur : la tête est au centre de l'entité, et chaque segment est posé là où il est vraiment
	 * (il suit le chemin de la tête, calculé par l'entité). Pas d'ondulation inventée : les courbes du corps
	 * sont celles de son trajet.
	 */
	private void followTrail(DevourerRenderState state) {
		head.x = 0.0F;
		head.z = 0.0F;
		head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.5F;
		for (int i = 0; i < SEGMENTS; i++) {
			segments[i].x = state.segmentX[i];
			segments[i].y = 18.0F + state.segmentY[i];
			segments[i].z = state.segmentZ[i];
			segments[i].yRot = state.segmentYRot[i];
		}
	}

	/**
	 * Endormi : le corps s'enroule en spirale autour de la tête, pattes repliées, pinces fermées,
	 * avec une lente respiration. Chaque morceau est placé sur la spirale et tourné dans son sens.
	 */
	private void coil(float age) {
		float breath = Mth.sin(age * 0.05F) * 0.3F;
		for (int k = 0; k <= SEGMENTS; k++) {
			float angle = k * 0.62F;
			float radius = 9.0F - k * 0.4F;
			ModelPart part = k == 0 ? head : segments[k - 1];
			part.x = Mth.cos(angle) * radius;
			part.z = Mth.sin(angle) * radius;
			part.yRot = -angle;
			if (k > 0) {
				part.y += breath * (k % 2 == 0 ? 1 : -1) * 0.5F;
			}
		}
		head.xRot = 0.25F;
		head.y += 0.5F;
		for (int i = 0; i < SEGMENTS; i++) {
			rightLegs[i].yRot = 0.0F;
			rightLegs[i].zRot = LEG_DOWN + 0.4F;
			leftLegs[i].yRot = 0.0F;
			leftLegs[i].zRot = -LEG_DOWN - 0.4F;
		}
		rightMandible.yRot = -0.05F;
		leftMandible.yRot = 0.05F;
		rightAntenna.xRot = 0.2F;
		leftAntenna.xRot = 0.2F;
	}
}
