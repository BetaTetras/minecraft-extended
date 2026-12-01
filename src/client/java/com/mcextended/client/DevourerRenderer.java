package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.boss.DevourerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;

/**
 * Affiche le Dévoreur (et ses bébés, plus petits) avec son modèle de mille-pattes rubis et ses yeux ambre
 * qui brillent dans le noir. Enfoui sous terre, il n'est pas dessiné du tout.
 */
public class DevourerRenderer extends MobRenderer<Monster, DevourerRenderState, DevourerModel> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MinecraftExtended.id("devoreur"), "main");
	private static final Identifier TEXTURE = MinecraftExtended.id("textures/entity/devoreur.png");
	private static final RenderType EYES = RenderTypes.eyes(MinecraftExtended.id("textures/entity/devoreur_eyes.png"));
	/** Le modèle est dessiné à une échelle fine : on le réduit de moitié (la taille ×5 de l'entité s'ajoute). */
	private static final float MODEL_SCALE = 0.5F;

	public DevourerRenderer(EntityRendererProvider.Context context) {
		super(context, new DevourerModel(context.bakeLayer(LAYER)), 0.45F);
		this.addLayer(new Eyes(this));
	}

	@Override
	public DevourerRenderState createRenderState() {
		return new DevourerRenderState();
	}

	@Override
	public void extractRenderState(Monster entity, DevourerRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.attackAnim = entity.getAttackAnim(partialTick);
		state.dormant = entity instanceof DevourerEntity devourer && devourer.isDormant();
	}

	@Override
	public boolean shouldRender(Monster entity, Frustum frustum, double x, double y, double z) {
		return !entity.isInvisible() && super.shouldRender(entity, frustum, x, y, z);
	}

	@Override
	protected void scale(DevourerRenderState state, PoseStack poseStack) {
		poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
	}

	@Override
	protected float getFlipDegrees() {
		return 180.0F;
	}

	@Override
	public Identifier getTextureLocation(DevourerRenderState state) {
		return TEXTURE;
	}

	/** Le corps dépasse largement de sa boîte de collision : on l'agrandit pour qu'il ne disparaisse pas en bord d'écran. */
	@Override
	protected AABB getBoundingBoxForCulling(Monster entity) {
		return super.getBoundingBoxForCulling(entity).inflate(entity.getScale() * 1.0, entity.getScale() * 0.2, entity.getScale() * 1.0);
	}

	private static class Eyes extends EyesLayer<DevourerRenderState, DevourerModel> {
		Eyes(RenderLayerParent<DevourerRenderState, DevourerModel> parent) {
			super(parent);
		}

		@Override
		public RenderType renderType() {
			return EYES;
		}
	}
}
