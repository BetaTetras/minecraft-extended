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
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * L'arme lancée (Lancée). L'objet est dessiné deux fois en croix (comme une flèche), pour se voir sous tous les
 * angles, la pointe dans le sens du vol. Une lance vole bien droite ; une épée ou une hache tourne sur elle-même
 * en vol, puis se plante pointe en avant.
 */
public class ThrownWeaponRenderer extends EntityRenderer<ThrownWeapon, ThrownWeaponRenderer.State> {
	private static final float SPIN_DEGREES_PER_TICK = 40.0F;
	/** Le modèle « au sol » est à moitié taille : on le remet à la taille d'un bloc. */
	private static final float SCALE = 2.0F;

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

	/** Les lances volent droit ; les épées et les haches tournent. */
	public static boolean spins(ItemStack weapon) {
		return !weapon.is(ItemTags.SPEARS);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ThrownWeapon weapon, State state, float partialTick) {
		super.extractRenderState(weapon, state, partialTick);
		// Le modèle « au sol » n'est ni tourné ni retourné (celui « encadré » est vu de dos) : dans les textures
		// des armes, la pointe est en haut à droite.
		this.itemModelResolver.updateForNonLiving(state.item, weapon.getItem(), ItemDisplayContext.GROUND, weapon);
		state.yRot = weapon.getYRot(partialTick);
		state.xRot = weapon.getXRot(partialTick);
		boolean flying = !weapon.isNoPhysics() && weapon.getDeltaMovement().lengthSqr() > 0.01;
		state.spin = flying && spins(weapon.getItem()) ? (weapon.tickCount + partialTick) * SPIN_DEGREES_PER_TICK : 0.0F;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		// Comme une flèche : l'axe X local suit la direction du vol (cap puis inclinaison).
		pose.mulPose(Axis.YP.rotationDegrees(state.yRot - 90.0F));
		pose.mulPose(Axis.ZP.rotationDegrees(state.xRot - state.spin));
		pose.scale(SCALE, SCALE, SCALE);
		for (int copy = 0; copy < 2; copy++) {
			pose.pushPose();
			pose.mulPose(Axis.XP.rotationDegrees(90.0F * copy));
			// La pointe (en haut à droite de la texture) sur l'axe X.
			pose.mulPose(Axis.ZP.rotationDegrees(-45.0F));
			// Le modèle « au sol » est décalé d'un huitième de bloc vers le haut : on le recentre.
			pose.translate(0.0F, -0.125F, 0.0F);
			state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
			pose.popPose();
		}
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
