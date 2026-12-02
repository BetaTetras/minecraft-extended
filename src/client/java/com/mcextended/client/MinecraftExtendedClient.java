package com.mcextended.client;

import com.mcextended.arrow.ArrowContent;
import com.mcextended.arrow.ArrowMaterial;
import com.mcextended.enchant.RubyEnchanting;
import com.mcextended.meteor.StarLantern;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import com.mcextended.enchant.ThrownWeapon;
import com.mcextended.boss.BabyDevourerEntity;
import com.mcextended.boss.DevourerEntity;
import com.mcextended.boss.DevourerPartEntity;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;

/** Point d'entrée côté client : les fenêtres (et plus tard le HUD, les touches…). */
public class MinecraftExtendedClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(RubyEnchanting.MENU, EnchantmentScreen::new);
		BlockRenderLayerMap.putBlock(StarLantern.BLOCK, ChunkSectionLayer.CUTOUT);
		DoubleJumpClient.register();
		NightOwlClient.register();
		LiftoffClient.register();
		MegaJumpClient.register();
		ChargedStrikeClient.register();
		CooldownDisplay.register();
		PremonitionClient.register();
		EntityRenderers.register(ThrownWeapon.TYPE, ThrownWeaponRenderer::new);
		for (ArrowMaterial material : ArrowMaterial.values()) {
			EntityRenderers.register(ArrowContent.entityType(material), context -> new MaterialArrowRenderer(context, material));
		}
		EntityModelLayerRegistry.registerModelLayer(DevourerRenderer.LAYER, DevourerModel::createBodyLayer);
		EntityRenderers.register(DevourerEntity.TYPE, DevourerRenderer::new);
		EntityRenderers.register(BabyDevourerEntity.TYPE, DevourerRenderer::new);
		// Les segments du Dévoreur ne sont que des boîtes de collision : rien à dessiner.
		EntityRenderers.register(DevourerPartEntity.TYPE, NoopRenderer::new);
	}
}
