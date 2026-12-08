package com.mcextended.client;

import com.mcextended.cage.RecoveredSpawnerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.SpawnerRenderer;
import net.minecraft.client.renderer.blockentity.state.SpawnerRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Le petit monstre qui tourne dans la cage récupérée, dessiné comme dans un générateur vanilla. */
public class RecoveredSpawnerRenderer implements BlockEntityRenderer<RecoveredSpawnerBlockEntity, SpawnerRenderState> {
	private final EntityRenderDispatcher entityRenderer;

	public RecoveredSpawnerRenderer(BlockEntityRendererProvider.Context context) {
		this.entityRenderer = context.entityRenderer();
	}

	@Override
	public SpawnerRenderState createRenderState() {
		return new SpawnerRenderState();
	}

	@Override
	public void extractRenderState(RecoveredSpawnerBlockEntity cage, SpawnerRenderState state, float partialTick, Vec3 camera,
			ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(cage, state, partialTick, camera, crumbling);
		state.displayEntity = null;
		if (cage.getLevel() == null) {
			return;
		}
		Entity entity = cage.getSpawner().getOrCreateDisplayEntity(cage.getLevel(), cage.getBlockPos());
		if (entity == null) {
			return;
		}
		state.displayEntity = entityRenderer.extractEntity(entity, partialTick);
		state.displayEntity.lightCoords = state.lightCoords;
		state.spin = (float) Mth.lerp(partialTick, cage.getSpawner().getOSpin(), cage.getSpawner().getSpin()) * 10.0F;
		state.scale = 0.53125F;
		float size = Math.max(entity.getBbWidth(), entity.getBbHeight());
		if (size > 1.0F) {
			state.scale /= size;
		}
	}

	@Override
	public void submit(SpawnerRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.displayEntity != null) {
			SpawnerRenderer.submitEntityInSpawner(poseStack, collector, state.displayEntity, entityRenderer, state.spin, state.scale, camera);
		}
	}
}
