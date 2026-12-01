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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * L'arme lancée (Lancée), dessinée une seule fois comme le trident, la pointe dans le sens du vol. L'objet est
 * plat : on le fait tourner autour de son axe de vol pour qu'il soit toujours de face pour la caméra. Une lance
 * vole bien droite ; une épée ou une hache tournoie en vol, puis se plante pointe en avant.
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

	/** Direction du vol d'après les angles du projectile (inclinaison positive vers le haut). */
	public static Vector3f forward(float yRot, float xRot) {
		float yaw = yRot * Mth.DEG_TO_RAD;
		float pitch = xRot * Mth.DEG_TO_RAD;
		return new Vector3f(Mth.sin(yaw) * Mth.cos(pitch), Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
	}

	/**
	 * L'orientation de l'objet : son axe X suit le vol, sa face (axe Z) regarde au mieux vers la caméra en
	 * tournant seulement autour de l'axe de vol.
	 */
	public static Quaternionf facing(Vector3f forward, Vector3f toCamera) {
		Vector3f normal = new Vector3f(toCamera).sub(new Vector3f(forward).mul(toCamera.dot(forward)));
		if (normal.lengthSquared() < 1.0E-6F) {
			// Caméra dans l'axe du vol : face à l'horizontale.
			normal = new Vector3f(forward).cross(0.0F, 1.0F, 0.0F);
			if (normal.lengthSquared() < 1.0E-6F) {
				normal.set(0.0F, 0.0F, 1.0F);
			}
		}
		normal.normalize();
		Vector3f up = new Vector3f(normal).cross(forward).normalize();
		return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(forward).normalize(), up, normal));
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
		Vector3f toCamera = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
		pose.mulPose(facing(forward(state.yRot, state.xRot), toCamera));
		// Épée et hache : elles tournoient dans le plan où on les voit.
		pose.mulPose(Axis.ZP.rotationDegrees(-state.spin));
		pose.scale(SCALE, SCALE, SCALE);
		// La pointe (en haut à droite de la texture) sur l'axe X.
		pose.mulPose(Axis.ZP.rotationDegrees(-45.0F));
		// Le modèle « au sol » est décalé d'un huitième de bloc vers le haut : on le recentre.
		pose.translate(0.0F, -0.125F, 0.0F);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
