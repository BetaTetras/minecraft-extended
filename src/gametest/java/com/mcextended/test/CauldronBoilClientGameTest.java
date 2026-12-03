package com.mcextended.test;

import com.mcextended.cooking.SoupCauldronBlock;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de l'ébullition : un chaudron d'eau plein et chauffé bout, les autres non. */
public class CauldronBoilClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			BlockPos[] pots = new BlockPos[4];
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = (ServerLevel) player.level();
				BlockPos base = player.blockPosition().offset(2, 3, 0);
				pots[0] = base; // plein, sur du magma : bout
				pots[1] = base.offset(0, 0, 3); // plein, sans chaleur
				pots[2] = base.offset(0, 0, -3); // à moitié plein, sur du magma
				pots[3] = base.offset(3, 0, 0); // plein, sur un feu de camp éteint
				BlockState water = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
				level.setBlockAndUpdate(pots[0].below(), Blocks.MAGMA_BLOCK.defaultBlockState());
				level.setBlockAndUpdate(pots[1].below(), Blocks.STONE.defaultBlockState());
				level.setBlockAndUpdate(pots[2].below(), Blocks.MAGMA_BLOCK.defaultBlockState());
				level.setBlockAndUpdate(pots[3].below(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
				level.setBlockAndUpdate(pots[0], water);
				level.setBlockAndUpdate(pots[1], water);
				level.setBlockAndUpdate(pots[2], water.setValue(LayeredCauldronBlock.LEVEL, 2));
				level.setBlockAndUpdate(pots[3], water);
				check(SoupCauldronBlock.isReadyToBoil(level.getBlockState(pots[0]), level, pots[0]), "un chaudron plein sur du magma doit bouillir");
				check(!SoupCauldronBlock.isReadyToBoil(level.getBlockState(pots[1]), level, pots[1]), "sans chaleur, le chaudron ne doit pas bouillir");
				check(!SoupCauldronBlock.isReadyToBoil(level.getBlockState(pots[2]), level, pots[2]), "un chaudron pas plein ne doit pas bouillir");
				check(!SoupCauldronBlock.isReadyToBoil(level.getBlockState(pots[3]), level, pots[3]), "un feu de camp éteint ne doit pas faire bouillir");
			});
			context.waitTicks(20);

			// Côté client : l'animation du chaudron vanilla (via le mixin) doit faire apparaître des bulles.
			int cold = particlesAfterAnimating(context, pots[1]);
			int boiling = particlesAfterAnimating(context, pots[0]);
			LOGGER.info("[mcextended-test] particules : froid = {}, bouillant = {}", cold, boiling);
			check(cold < 10, "un chaudron froid ne doit presque pas faire de particules, obtenu " + cold);
			check(boiling >= 40, "le chaudron bouillant doit faire des bulles, obtenu " + boiling);
			LOGGER.info("[mcextended-test] ÉBULLITION : TOUT EST PASSÉ");
		}
	}

	/** Lance 20 fois l'animation du bloc puis compte les particules apparues. */
	private static int particlesAfterAnimating(ClientGameTestContext context, BlockPos pos) {
		context.runOnClient(mc -> {
			mc.particleEngine.clearParticles();
			ClientLevel level = mc.level;
			BlockState state = level.getBlockState(pos);
			for (int i = 0; i < 20; i++) {
				state.getBlock().animateTick(state, level, pos, level.getRandom());
			}
		});
		context.waitTicks(1);
		return context.computeOnClient(mc -> Integer.parseInt(mc.particleEngine.countParticles()));
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			LOGGER.error("[mcextended-test] ÉCHEC : {}", message);
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
