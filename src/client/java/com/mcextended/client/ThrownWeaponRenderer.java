package com.mcextended.client;

import com.mcextended.enchant.ThrownWeapon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** L'arme lancée (Lancée) : l'objet lui-même, qui tourne sur lui-même en vol et se plante pointe en avant. */
public class ThrownWeaponRenderer extends EntityRenderer<ThrownWeapon, ThrownWeaponRenderer.State> {
	/** Tours par seconde en vol. */
	private static final float SPIN_DEGREES_PER_TICK = 40.0F;

	private final ItemModelResolver itemModelResolver;

	public ThrownWeaponRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModelResolver = context.getItemModelResolver();
	}

	public static class State extends ThrownItemRenderState {
		float yRot;
		float xRot;
		float spin;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ThrownWeapon weapon, State state, float partialTick) {
		super.extractRenderState(weapon, state, partialTick);
		this.itemModelResolver.updateForNonLiving(state.item, weapon.getItem(), ItemDisplayContext.FIXED, weapon);
		state.yRot = weapon.getYRot(partialTick);
		state.xRot = weapon.getXRot(partialTick);
		// Planté ou en retour : plus de rotation, la pointe vers l'avant.
		boolean flying = !weapon.isNoPhysics() && weapon.getDeltaMovement().lengthSqr() > 0.01;
		state.spin = flying ? (weapon.tickCount + partialTick) * SPIN_DEGREES_PER_TICK : 0.0F;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(state.yRot - 90.0F));
		pose.mulPose(Axis.ZP.rotationDegrees(state.xRot - 45.0F - state.spin));
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
