package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.knight.FallenKnightEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Le Chevalier déchu : un fantôme translucide et bleuté, toujours lumineux. En phase 3, son aura se fissure
 * (texture fissurée, teinte plus froide et plus opaque).
 */
public class FallenKnightRenderer extends HumanoidMobRenderer<FallenKnightEntity, FallenKnightRenderState, FallenKnightModel> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(MinecraftExtended.id("chevalier_dechu"), "main");
	private static final Identifier TEXTURE = MinecraftExtended.id("textures/entity/chevalier_dechu.png");
	private static final Identifier CRACKED = MinecraftExtended.id("textures/entity/chevalier_dechu_fissure.png");

	public FallenKnightRenderer(EntityRendererProvider.Context context) {
		super(context, new FallenKnightModel(context.bakeLayer(LAYER)), 0.0F);
	}

	@Override
	public FallenKnightRenderState createRenderState() {
		return new FallenKnightRenderState();
	}

	@Override
	public void extractRenderState(FallenKnightEntity knight, FallenKnightRenderState state, float partialTick) {
		super.extractRenderState(knight, state, partialTick);
		state.phase = knight.phase();
		state.combo = knight.combo();
		state.kneel = switch (knight.state()) {
			case KNEEL -> 1.0F;
			case RISE -> 1.0F - knight.stateProgress(partialTick, FallenKnightEntity.riseTicks());
			default -> 0.0F;
		};
		state.windup = knight.state() == FallenKnightEntity.State.WINDUP ? knight.stateProgress(partialTick, knight.windupTicks()) : 0.0F;
		state.guard = knight.guardProgress(partialTick);
		state.stagger = knight.state() == FallenKnightEntity.State.STAGGER ? knight.stateProgress(partialTick, FallenKnightEntity.staggerTicks()) : 0.0F;
	}

	@Override
	public Identifier getTextureLocation(FallenKnightRenderState state) {
		return state.phase >= 3 ? CRACKED : TEXTURE;
	}

	@Override
	protected RenderType getRenderType(FallenKnightRenderState state, boolean visible, boolean translucent, boolean glowing) {
		if (!visible && !translucent) {
			return glowing ? RenderTypes.outline(getTextureLocation(state)) : null;
		}
		return RenderTypes.entityTranslucent(getTextureLocation(state));
	}

	/** Bleuté et à moitié transparent ; plus opaque quand il prépare un coup (on le lit mieux). */
	@Override
	protected int getModelTint(FallenKnightRenderState state) {
		int alpha = state.phase >= 3 ? 200 : 165;
		if (state.windup > 0.0F) {
			alpha = Math.min(235, alpha + (int) (50 * state.windup));
		}
		return state.phase >= 3 ? ARGB.color(alpha, 170, 215, 255) : ARGB.color(alpha, 190, 225, 255);
	}

	@Override
	protected int getBlockLightLevel(FallenKnightEntity knight, BlockPos pos) {
		return 15;
	}
}
