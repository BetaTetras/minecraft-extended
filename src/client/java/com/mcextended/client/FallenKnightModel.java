package com.mcextended.client;

import com.mcextended.knight.FallenKnightEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * Le corps du Chevalier déchu : le modèle d'un joueur (texture 64 × 64 avec la 2e couche), avec ses poses :
 * à genoux, gestes qui annoncent chaque combo, épée levée au changement de phase.
 */
public class FallenKnightModel extends HumanoidModel<FallenKnightRenderState> {
	public FallenKnightModel(ModelPart root) {
		super(root, RenderTypes::entityTranslucent);
	}

	public static LayerDefinition createBodyLayer() {
		return LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64);
	}

	@Override
	public void setupAnim(FallenKnightRenderState state) {
		super.setupAnim(state);
		if (state.kneel > 0.0F) {
			kneel(state.kneel);
			return;
		}
		if (state.stagger > 0.0F) {
			// Il lève son épée vers le ciel, tête relevée.
			float s = Math.min(1.0F, state.stagger * 2.0F);
			rightArm.xRot = Mth.lerp(s, rightArm.xRot, -Mth.PI * 0.95F);
			leftArm.xRot = Mth.lerp(s, leftArm.xRot, -Mth.PI * 0.85F);
			head.xRot = -0.5F * s;
			hat.xRot = head.xRot;
			return;
		}
		if (state.guard > 0.0F) {
			// La garde : l'épée tenue en travers devant le torse, l'autre main sur la lame.
			float g = Math.min(1.0F, state.guard * 1.5F);
			rightArm.xRot = Mth.lerp(g, rightArm.xRot, -1.35F);
			rightArm.yRot = Mth.lerp(g, rightArm.yRot, -0.75F);
			leftArm.xRot = Mth.lerp(g, leftArm.xRot, -1.2F);
			leftArm.yRot = Mth.lerp(g, leftArm.yRot, 0.65F);
			body.yRot = -0.2F * g;
			return;
		}
		float w = state.windup;
		if (w <= 0.0F) {
			return;
		}
		switch (state.combo) {
			case HEAVY -> {
				// Lame levée bien haut à deux mains.
				rightArm.xRot = Mth.lerp(w, rightArm.xRot, -Mth.PI * 0.95F);
				leftArm.xRot = Mth.lerp(w, leftArm.xRot, -Mth.PI * 0.8F);
				rightArm.zRot = 0.0F;
				body.xRot = -0.15F * w;
			}
			case TRIPLE -> {
				// L'épée armée sur le côté.
				rightArm.xRot = Mth.lerp(w, rightArm.xRot, -1.3F);
				rightArm.yRot = Mth.lerp(w, rightArm.yRot, 0.9F);
				rightArm.zRot = 0.3F * w;
				body.yRot = 0.5F * w;
			}
			case DASH -> {
				// Penché en avant, lame pointée comme une lance.
				rightArm.xRot = Mth.lerp(w, rightArm.xRot, -1.55F);
				leftArm.xRot = Mth.lerp(w, leftArm.xRot, 0.6F);
				body.xRot = 0.35F * w;
				head.xRot = Math.min(head.xRot, 0.0F);
			}
			default -> {
			}
		}
	}

	/**
	 * À genoux : bassin abaissé, une jambe repliée vers l'avant, l'autre posée au sol en arrière, tête baissée,
	 * l'épée plantée devant lui.
	 */
	private void kneel(float k) {
		float drop = 9.0F * k;
		head.y += drop;
		hat.y += drop;
		body.y += drop;
		rightArm.y += drop;
		leftArm.y += drop;
		rightLeg.y += drop;
		leftLeg.y += drop;
		body.xRot = 0.25F * k;
		head.xRot = 0.7F * k;
		hat.xRot = head.xRot;
		head.yRot = 0.0F;
		hat.yRot = 0.0F;
		rightLeg.xRot = -Mth.HALF_PI * k;
		rightLeg.yRot = 0.1F * k;
		leftLeg.xRot = Mth.HALF_PI * 0.95F * k;
		leftLeg.yRot = -0.1F * k;
		leftLeg.z += 1.0F * k;
		rightArm.xRot = -0.55F * k;
		rightArm.yRot = 0.0F;
		rightArm.zRot = 0.0F;
		leftArm.xRot = -0.45F * k;
		leftArm.yRot = 0.35F * k;
		leftArm.zRot = 0.0F;
	}
}
