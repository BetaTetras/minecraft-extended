package com.mcextended.client;

import com.mcextended.arrow.ArrowContent;
import com.mcextended.cage.CageContent;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import com.mcextended.arrow.ArrowMaterial;
import com.mcextended.enchant.RubyEnchanting;
import com.mcextended.meteor.StarLantern;
import com.mcextended.reinforce.ReinforceContent;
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
import com.mcextended.cooking.CookingContent;
import com.mcextended.cooking.SoupCauldronBlock;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;

/** Point d'entrée côté client : les fenêtres (et plus tard le HUD, les touches…). */
public class MinecraftExtendedClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(RubyEnchanting.MENU, EnchantmentScreen::new);
		MenuScreens.register(ReinforceContent.MENU, ReinforceScreen::new);
		ReinforceTooltip.register();
		BlockRenderLayerMap.putBlock(StarLantern.BLOCK, ChunkSectionLayer.CUTOUT);
		// Cage récupérée : une cage ajourée, comme le générateur vanilla, avec son monstre qui tourne.
		BlockRenderLayerMap.putBlock(CageContent.RECOVERED_SPAWNER, ChunkSectionLayer.CUTOUT);
		BlockEntityRenderers.register(CageContent.BLOCK_ENTITY, RecoveredSpawnerRenderer::new);
		// Marmite : la soupe est un peu transparente, comme l'eau d'un chaudron.
		BlockRenderLayerMap.putBlock(CookingContent.SOUP_CAULDRON, ChunkSectionLayer.TRANSLUCENT);
		// Marmite : l'eau garde la couleur du biome tant que la soupe n'est pas cuite, puis prend sa propre texture.
		ColorProviderRegistry.BLOCK.register((state, getter, pos, tint) -> !state.getValue(SoupCauldronBlock.COOKED) && getter != null && pos != null
				? BiomeColors.getAverageWaterColor(getter, pos) : -1, CookingContent.SOUP_CAULDRON);
		DoubleJumpClient.register();
		NightOwlClient.register();
		LiftoffClient.register();
		MegaJumpClient.register();
		SecretPowersClient.register();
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
		EntityRenderers.register(com.mcextended.kraken.KrakenEntity.TYPE, NoopRenderer::new);
		EntityModelLayerRegistry.registerModelLayer(KrakenTentacleRenderer.LAYER, KrakenTentacleModel::createBodyLayer);
		EntityRenderers.register(com.mcextended.kraken.KrakenTentacleEntity.TYPE, KrakenTentacleRenderer::new);
		BlockEntityRenderers.register(com.mcextended.kraken.KrakenContent.TROPHY_ENTITY, TentacleTrophyRenderer::new);
		FallenKnightClient.register();
	}
}
