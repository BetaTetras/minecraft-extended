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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
		state.trail = false;
		state.sink = 0.0F;
		if (entity instanceof DevourerEntity devourer) {
			extractBody(devourer, state, partialTick);
		}
	}

	/**
	 * Place chaque segment là où il est vraiment (il suit le chemin de la tête), converti dans le repère du
	 * modèle : x du modèle = vers la gauche de la bête, -z = vers l'avant, 1 unité = {@link DevourerEntity#modelUnit()} bloc.
	 */
	private static void extractBody(DevourerEntity devourer, DevourerRenderState state, float partialTick) {
		state.trail = true;
		state.sink = devourer.sink(partialTick) * DevourerEntity.SINK_DEPTH;
		// Le corps est orienté comme la tête : on n'utilise pas la rotation « du corps » des monstres normaux.
		float bodyYaw = devourer.getYRot(partialTick);
		state.bodyRot = bodyYaw;
		state.yRot = Mth.wrapDegrees(Mth.rotLerp(partialTick, devourer.yHeadRotO, devourer.yHeadRot) - bodyYaw);
		float yaw = bodyYaw * Mth.DEG_TO_RAD;
		double leftX = Mth.cos(yaw);
		double leftZ = Mth.sin(yaw);
		double fwdX = -Mth.sin(yaw);
		double fwdZ = Mth.cos(yaw);
		float unit = devourer.modelUnit();
		Vec3 origin = devourer.getPosition(partialTick);
		Vec3 front = devourer.joint(0, partialTick);
		for (int i = 0; i < DevourerModel.SEGMENTS; i++) {
			Vec3 joint = devourer.joint(i + 1, partialTick);
			Vec3 offset = joint.subtract(origin);
			state.segmentX[i] = (float) ((offset.x * leftX + offset.z * leftZ) / unit);
			state.segmentZ[i] = (float) (-(offset.x * fwdX + offset.z * fwdZ) / unit);
			state.segmentY[i] = (float) (-offset.y / unit);
			// Le segment regarde vers celui de devant.
			Vec3 dir = front.subtract(joint);
			float segmentYaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0F;
			state.segmentYRot[i] = Mth.wrapDegrees(segmentYaw - bodyYaw) * Mth.DEG_TO_RAD;
			front = joint;
		}
	}

	@Override
	public boolean shouldRender(Monster entity, Frustum frustum, double x, double y, double z) {
		return !entity.isInvisible() && super.shouldRender(entity, frustum, x, y, z);
	}

	@Override
	protected void scale(DevourerRenderState state, PoseStack poseStack) {
		// Enfoncé dans le sol : on le dessine plus bas (le sol cache ce qui est dessous). Ici l'axe y pointe vers le bas.
		if (state.sink > 0.0F) {
			poseStack.translate(0.0F, state.sink / state.scale, 0.0F);
		}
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

	/** Le corps dépasse largement de la boîte de la tête : on l'agrandit pour qu'il ne disparaisse pas en bord d'écran. */
	@Override
	protected AABB getBoundingBoxForCulling(Monster entity) {
		return super.getBoundingBoxForCulling(entity).inflate(entity.getScale() * 1.6, entity.getScale() * 0.3, entity.getScale() * 1.6);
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
