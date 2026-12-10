package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.kraken.KrakenTentacleEntity;
import com.mcextended.kraken.KrakenTentacleEntity.Attack;
import com.mcextended.kraken.KrakenTentacleEntity.Mode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dessine un tentacule du Calamar géant à partir de son pied, au bord de l'île, quelle que soit la place de sa
 * boîte de collision. Toute l'animation (ondulation, élan, Fouet, Balayage, Agrippe) est calculée ici à partir
 * de l'état envoyé par le serveur.
 */
public class KrakenTentacleRenderer extends EntityRenderer<KrakenTentacleEntity, KrakenTentacleRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MinecraftExtended.id("tentacule_calamar"), "main");
	private static final Identifier TEXTURE = MinecraftExtended.id("textures/entity/tentacule_calamar.png");
	/** 1 segment = 1,3 bloc (13 blocs de long en tout). */
	private static final float SCALE = 1.3F;
	private static final float SEGMENT = SCALE;
	/** Couché sur l'île (un peu moins de 90° pour ne pas s'enfoncer dans le sol). */
	private static final float FLAT = Mth.HALF_PI - 0.06F;
	private static final float SINK_DEPTH = 18.0F;

	private final KrakenTentacleModel model;

	public KrakenTentacleRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new KrakenTentacleModel(context.bakeLayer(LAYER));
	}

	@Override
	public KrakenTentacleRenderState createRenderState() {
		return new KrakenTentacleRenderState();
	}

	@Override
	protected AABB getBoundingBoxForCulling(KrakenTentacleEntity entity) {
		Vec3 pivot = entity.pivot();
		return new AABB(pivot, pivot).inflate(15.0, 18.0, 15.0).expandTowards(0.0, -60.0, 0.0);
	}

	@Override
	public void extractRenderState(KrakenTentacleEntity entity, KrakenTentacleRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		Vec3 pos = entity.getPosition(partialTick);
		Vec3 pivot = entity.pivot();
		state.pivotX = (float) (pivot.x - pos.x);
		state.pivotY = (float) (pivot.y - pos.y);
		state.pivotZ = (float) (pivot.z - pos.z);
		float t = state.ageInTicks;
		float p = entity.progress(partialTick);
		float e = p * p * (3.0F - 2.0F * p);
		float base = entity.inwardYaw();
		float aim = entity.aim();
		state.yaw = base;
		state.sink = 0.0F;
		state.flash = 0.0F;
		state.hurt = entity.hurtFlash(partialTick) > 0.0F;
		state.trunkWave = Mth.sin(t * 0.06F);
		idle(state, t);
		Attack attack = entity.attack();
		switch (entity.mode()) {
			case HIDDEN -> state.sink = SINK_DEPTH + 4.0F;
			case DYING -> dying(state, t, p * KrakenTentacleEntity.DYING_TICKS);
			case RISE -> state.sink = (1.0F - e) * SINK_DEPTH;
			case IDLE -> {
			}
			case WINDUP -> {
				state.flash = e * (0.55F + 0.45F * Mth.sin(t * 0.9F));
				switch (attack) {
					case SLAM -> {
						state.yaw = base + aim;
						windupSlam(state, t, e);
					}
					case SWEEP -> {
						state.yaw = base + aim;
						blend(state, e, flatPose(new float[state.bend.length]));
					}
					case GRAB -> {
						state.yaw = base + aim;
						state.bend[0] = Mth.lerp(e, state.bend[0], -0.3F);
						for (int i = 1; i < state.bend.length; i++) {
							state.bend[i] = Mth.lerp(e, state.bend[i], -0.14F) + Mth.sin(t * 2.5F + i) * 0.03F * e;
						}
					}
					default -> {
					}
				}
			}
			case STRIKE -> {
				switch (attack) {
					case SLAM -> {
						state.yaw = base + aim;
						windupSlam(state, t, 1.0F);
						blend(state, p * p, flatPose(new float[state.bend.length]));
					}
					case SWEEP -> {
						state.yaw = base + Mth.lerp(p, aim, -aim);
						flatPose(state.bend);
					}
					case GRAB -> {
						float[] from = state.bend.clone();
						from[0] = -0.3F;
						for (int i = 1; i < from.length; i++) {
							from[i] = -0.14F;
						}
						System.arraycopy(from, 0, state.bend, 0, from.length);
						float[] reach = new float[state.bend.length];
						state.yaw = reachPose(reach, pivot, entity.target());
						blend(state, e, reach);
					}
					default -> {
					}
				}
			}
			case DOWN -> {
				state.yaw = base + aim;
				flatPose(state.bend);
				state.bend[KrakenTentacleModel.SEGMENTS] += Mth.sin(t * 0.5F) * 0.15F;
				state.bend[KrakenTentacleModel.SEGMENTS - 1] += Mth.sin(t * 0.5F + 1.0F) * 0.08F;
			}
			case HOLD -> {
				Entity held = entity.held();
				Vec3 target = held != null ? held.getPosition(partialTick) : entity.target();
				state.yaw = reachPose(state.bend, pivot, target);
			}
			case RETRACT -> {
				// Il replonge en reprenant sa pose de repos depuis celle de son attaque.
				float[] from = new float[state.bend.length];
				float fromYaw = base;
				switch (attack) {
					case SLAM -> {
						flatPose(from);
						fromYaw = base + aim;
					}
					case SWEEP -> {
						flatPose(from);
						fromYaw = base - aim;
					}
					case GRAB -> fromYaw = reachPose(from, pivot, entity.target());
					default -> System.arraycopy(state.bend, 0, from, 0, from.length);
				}
				float[] rest = state.bend.clone();
				System.arraycopy(from, 0, state.bend, 0, from.length);
				blend(state, e, rest);
				state.yaw = fromYaw + Mth.wrapDegrees(base - fromYaw) * e;
				state.sink = e * e * SINK_DEPTH;
			}
		}
	}

	/**
	 * Mort du calamar : il se tord dans tous les sens en tremblant et en rougissant, puis s'effondre vers l'extérieur et
	 * glisse dans le vide.
	 */
	private void dying(KrakenTentacleRenderState state, float t, float ticks) {
		float agony = Mth.clamp(ticks / KrakenTentacleEntity.AGONY_TICKS, 0.0F, 1.0F);
		float fall = Mth.clamp((ticks - KrakenTentacleEntity.AGONY_TICKS) / (KrakenTentacleEntity.DYING_TICKS - KrakenTentacleEntity.AGONY_TICKS), 0.0F, 1.0F);
		float fe = fall * fall * (3.0F - 2.0F * fall);
		// Des convulsions qui faiblissent, et un tremblement rapide par-dessus.
		float pain = (1.0F - fe) * (0.5F + 0.5F * (1.0F - agony));
		for (int i = 0; i < state.bend.length; i++) {
			float twist = 0.35F * Mth.sin(t * 0.7F + i * 1.3F) + 0.06F * Mth.sin(t * 4.1F + i * 2.0F);
			float collapsed = i == 0 ? -1.25F : -0.12F;
			state.bend[i] = Mth.lerp(fe, twist * pain, collapsed);
		}
		state.yaw += Mth.sin(t * 2.3F) * 8.0F * pain;
		state.trunkWave = Mth.sin(t * 1.5F) * 3.0F * pain;
		state.hurt = fall <= 0.0F && Mth.sin(t * 1.1F) > 0.2F;
		state.sink = fe * fe * (SINK_DEPTH + 8.0F);
	}

	/** Au repos : il ondule doucement, légèrement penché vers l'île. */
	private static void idle(KrakenTentacleRenderState state, float t) {
		for (int i = 0; i < state.bend.length; i++) {
			state.bend[i] = 0.1F * Mth.sin(t * 0.08F + i * 0.6F) + (i == 0 ? 0.06F : 0.03F);
		}
	}

	/** Le Fouet se prépare : il se cambre en arrière et tremble. */
	private static void windupSlam(KrakenTentacleRenderState state, float t, float e) {
		state.bend[0] = Mth.lerp(e, state.bend[0], -0.5F);
		for (int i = 1; i < state.bend.length; i++) {
			state.bend[i] = Mth.lerp(e, state.bend[i], -0.08F) + Mth.sin(t * 3.0F + i) * 0.03F * e;
		}
	}

	/** Couché à plat sur l'île, la pointe un peu relevée. */
	private static float[] flatPose(float[] bend) {
		bend[0] = FLAT;
		for (int i = 1; i < bend.length; i++) {
			bend[i] = i >= bend.length - 3 ? -0.18F : 0.0F;
		}
		return bend;
	}

	private static void blend(KrakenTentacleRenderState state, float amount, float[] to) {
		for (int i = 0; i < state.bend.length; i++) {
			state.bend[i] = Mth.lerp(amount, state.bend[i], to[i]);
		}
	}

	/**
	 * Tendu vers un point : la base pointe droit dessus, ce qui dépasse s'enroule autour (pour l'Agrippe).
	 *
	 * @return la direction (degrés) vers laquelle il se penche
	 */
	private static float reachPose(float[] bend, Vec3 pivot, Vec3 target) {
		double dx = target.x - pivot.x;
		double dy = target.y + 0.9 - pivot.y;
		double dz = target.z - pivot.z;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		double dist = Math.sqrt(horizontal * horizontal + dy * dy);
		bend[0] = (float) Mth.atan2(horizontal, dy);
		int straight = Mth.clamp((int) (dist / SEGMENT), 1, bend.length);
		for (int i = 1; i < bend.length; i++) {
			bend[i] = i < straight ? 0.0F : 0.5F;
		}
		return (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
	}

	@Override
	public void submit(KrakenTentacleRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(state.pivotX, state.pivotY - state.sink, state.pivotZ);
		pose.mulPose(Axis.YP.rotationDegrees(180.0F - state.yaw));
		pose.scale(-SCALE, -SCALE, SCALE);
		model.setupAnim(state);
		int overlay = OverlayTexture.pack(OverlayTexture.u(state.flash), OverlayTexture.v(state.hurt));
		collector.submitModel(model, state, pose, model.renderType(TEXTURE), state.lightCoords, overlay, state.outlineColor, null);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
