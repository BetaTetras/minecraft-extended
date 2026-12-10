package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.kraken.TentacleTrophyBlock;
import com.mcextended.kraken.TentacleTrophyBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Le trophée « Tentacule du Calamar » : un tentacule du calamar en miniature (le même modèle, sans le tronc),
 * qui ondule doucement. Alimenté par la redstone, il s'agite.
 */
public class TentacleTrophyRenderer implements BlockEntityRenderer<TentacleTrophyBlockEntity, TentacleTrophyRenderer.State> {
	private static final Identifier TEXTURE = MinecraftExtended.id("textures/entity/tentacule_calamar.png");
	/** Le trophée fait à peu près un bloc de haut ; il est un peu épaissi pour ne pas ressembler à une ficelle. */
	private static final float SCALE = 0.09F;
	private static final float WIDTH = 0.3F;

	public static class State extends BlockEntityRenderState {
		final KrakenTentacleRenderState tentacle = new KrakenTentacleRenderState();
		float yaw;
	}

	private final KrakenTentacleModel model;

	public TentacleTrophyRenderer(BlockEntityRendererProvider.Context context) {
		this.model = new KrakenTentacleModel(context.bakeLayer(KrakenTentacleRenderer.LAYER));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TentacleTrophyBlockEntity trophy, State state, float partialTick, Vec3 camera,
			ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(trophy, state, partialTick, camera, crumbling);
		boolean powered = state.blockState.hasProperty(TentacleTrophyBlock.POWERED) && state.blockState.getValue(TentacleTrophyBlock.POWERED);
		state.yaw = state.blockState.hasProperty(TentacleTrophyBlock.FACING) ? state.blockState.getValue(TentacleTrophyBlock.FACING).toYRot() : 0.0F;
		float t = (trophy.getLevel() == null ? 0 : trophy.getLevel().getGameTime()) + partialTick
				+ (trophy.getBlockPos().asLong() & 63L);
		float[] bend = state.tentacle.bend;
		// Au repos : il se courbe vers l'avant et ondule ; alimenté : il se tord dans tous les sens, plus vite.
		// Une vague qui remonte le long du tentacule ; les segments du bas bougent moins que ceux du haut.
		float speed = powered ? 0.22F : 0.07F;
		float amplitude = powered ? 0.12F : 0.05F;
		for (int i = 0; i < bend.length; i++) {
			float weight = 0.4F + 0.6F * i / (bend.length - 1);
			bend[i] = amplitude * weight * Mth.sin(t * speed - i * 0.45F) + 0.04F;
		}
		// La pointe s'enroule.
		bend[bend.length - 1] += 0.5F;
		bend[bend.length - 2] += 0.4F;
		state.tentacle.showTrunk = false;
		state.tentacle.flash = 0.0F;
		state.tentacle.hurt = false;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5F, 0.0F, 0.5F);
		pose.mulPose(Axis.YP.rotationDegrees(180.0F - state.yaw));
		pose.scale(-WIDTH, -SCALE, WIDTH);
		collector.submitModel(model, state.tentacle, pose, model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, 0, state.breakProgress);
		pose.popPose();
	}
}
