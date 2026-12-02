package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.arrow.ArrowMaterial;
import com.mcextended.arrow.MaterialArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

/** Dessine une flèche en matériau comme une flèche normale, avec la texture de son matériau. */
public class MaterialArrowRenderer extends ArrowRenderer<MaterialArrow, ArrowRenderState> {
	private final Identifier texture;

	public MaterialArrowRenderer(EntityRendererProvider.Context context, ArrowMaterial material) {
		super(context);
		this.texture = MinecraftExtended.id("textures/entity/projectiles/" + material.id() + "_arrow.png");
	}

	@Override
	protected Identifier getTextureLocation(ArrowRenderState state) {
		return texture;
	}

	@Override
	public ArrowRenderState createRenderState() {
		return new ArrowRenderState();
	}
}
