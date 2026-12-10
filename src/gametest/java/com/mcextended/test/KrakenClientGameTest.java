package com.mcextended.test;

import com.mcextended.kraken.KrakenEntity;
import com.mcextended.kraken.KrakenTentacleEntity;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Test du Calamar géant de l'End : île de test, réveil, tentacules, coups transmis au calamar, Fouet,
 * Balayage, Agrippe (et se libérer), phase 2, retour au sommeil, mort.
 */
public class KrakenClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	private final AtomicReference<KrakenEntity> kraken = new AtomicReference<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode survival @a");
			server.runCommand("time set noon");
			server.runCommand("gamerule doDaylightCycle false");
			server.runCommand("gamerule doMobSpawning false");
			server.runCommand("effect give @a resistance infinite 1 true");
			server.runCommand("effect give @a regeneration infinite 1 true");
			server.runCommand("execute as @a at @s run tp @s ~ ~40 ~ 0 0");
			context.waitTicks(10);

			testIsland(context, server);
			testTentaclesAndHits(context, server);
			testLook(context, server);
			testSlam(context, server);
			testSweep(context, server);
			testGrab(context, server);
			testPhase2(context, server);
			testSleep(context, server);
			testDeath(context, server);
		}
		LOGGER.info("[mcextended-test] TOUT LE CALAMAR EST PASSÉ");
	}

	/** /elite calamar ile : île ronde de 10 blocs, calamar de 500 PV caché dessous, réveillé par le joueur au centre. */
	private void testIsland(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute as @a at @s run elite calamar ile");
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			ServerPlayer player = player(mc);
			List<KrakenEntity> found = level.getEntitiesOfClass(KrakenEntity.class, player.getBoundingBox().inflate(30));
			check(found.size() == 1, "île : un calamar attendu, trouvé " + found.size());
			KrakenEntity k = found.getFirst();
			kraken.set(k);
			check(k.getMaxHealth() == 500.0F, "île : 500 PV attendus, trouvé " + k.getMaxHealth());
			check(k.getY() < player.getY() - 8.0, "île : le calamar doit être caché sous l'île");
			var top = k.home();
			int blocks = 0;
			for (int dx = -6; dx <= 6; dx++) {
				for (int dz = -6; dz <= 6; dz++) {
					if (level.getBlockState(top.offset(dx, 0, dz)).is(Blocks.END_STONE) || level.getBlockState(top.offset(dx, 0, dz)).is(Blocks.END_STONE_BRICKS)) {
						blocks++;
					}
				}
			}
			// Un disque de rayon 5 : environ π × 5² ≈ 78 blocs.
			check(blocks >= 70 && blocks <= 90, "île : disque de 10 blocs de diamètre attendu, " + blocks + " blocs");
			check(level.getBlockState(top.offset(6, 0, 0)).isAir(), "île : rien au-delà du rayon 5");
			LOGGER.info("[mcextended-test] Île OK : {} blocs sur le dessus, calamar caché {} blocs sous l'île", blocks, Math.round(player.getY() - k.getY()));
		});
		context.waitTicks(5);
		server.runOnServer(mc -> check(kraken.get().isAwake(), "réveil : le joueur au centre doit le réveiller"));
		LOGGER.info("[mcextended-test] Réveil OK");
	}

	/** 4 tentacules sortent du vide autour de l'île ; un coup sur un tentacule enlève de la vie au calamar. */
	private void testTentaclesAndHits(ClientGameTestContext context, TestServerContext server) {
		context.waitTicks(60);
		server.runOnServer(mc -> {
			KrakenEntity k = kraken.get();
			k.autoAttacks = false;
			List<KrakenTentacleEntity> tentacles = k.tentacles();
			check(tentacles.size() == 4, "tentacules : 4 attendus, trouvé " + tentacles.size());
			for (KrakenTentacleEntity t : tentacles) {
				double r = horizontal(t.pivot(), k.center());
				check(Math.abs(r - KrakenEntity.PIVOT_RADIUS) < 0.1, "tentacules : ils doivent sortir au bord de l'île, rayon " + r);
			}
			KrakenTentacleEntity t = tentacles.stream().filter(KrakenTentacleEntity::isPickable).findFirst().orElse(null);
			check(t != null, "tentacules : au moins un doit être sorti");
			float before = k.getHealth();
			k.invulnerableTime = 0;
			t.hurtServer(level(mc), level(mc).damageSources().playerAttack(player(mc)), 20.0F);
			check(k.getHealth() < before - 10.0F, "coups : frapper un tentacule doit blesser le calamar, " + before + " → " + k.getHealth());
			k.setHealth(k.getMaxHealth());
		});
		LOGGER.info("[mcextended-test] Tentacules OK : 4 au bord de l'île, coups transmis au calamar");
	}

	/** Une image pour vérifier le dessin : le joueur regarde un tentacule qui prépare un Fouet. */
	private void testLook(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			KrakenTentacleEntity t = nearestIdle(player);
			Vec3 p = t.pivot();
			// Le joueur recule de l'autre côté de l'île et regarde le tentacule.
			Vec3 c = kraken.get().center();
			Vec3 away = c.add(c.subtract(p).normalize().scale(3.5));
			float yaw = (float) (Mth.atan2(p.z - away.z, p.x - away.x) * Mth.RAD_TO_DEG) - 90.0F;
			player.teleportTo(level(mc), away.x, away.y, away.z, java.util.Set.of(), yaw, -15.0F, true);
			player.setHealth(player.getMaxHealth());
		});
		context.waitTicks(5);
		context.takeScreenshot("mcextended_calamar_repos");
		server.runOnServer(mc -> nearestIdleOrAny(player(mc)).startAttack(KrakenTentacleEntity.Attack.SLAM, player(mc), 1.0F));
		context.waitTicks(28);
		context.takeScreenshot("mcextended_calamar_fouet_elan");
		context.waitTicks(15);
		context.takeScreenshot("mcextended_calamar_fouet_couche");
		context.waitTicks(80);
	}

	/** Le Fouet frappe le joueur qui reste sur la ligne visée. */
	private void testSlam(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<Float> health = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Vec3 c = kraken.get().center();
			player.teleportTo(c.x + 1.5, c.y, c.z);
			player.setHealth(player.getMaxHealth());
			health.set(player.getHealth());
			KrakenTentacleEntity t = nearestIdleOrAny(player);
			t.startAttack(KrakenTentacleEntity.Attack.SLAM, player, 1.0F);
		});
		context.waitTicks(KrakenTentacleEntity.SLAM_WINDUP + KrakenTentacleEntity.SLAM_STRIKE + 4);
		server.runOnServer(mc -> {
			float now = player(mc).getHealth();
			check(now < health.get() - 4.0F, "fouet : le joueur immobile doit être touché, " + health.get() + " → " + now);
			LOGGER.info("[mcextended-test] Fouet OK : {} → {}", health.get(), now);
		});
		context.waitTicks(80);
	}

	/** Le Balayage touche le joueur qui reste au sol. */
	private void testSweep(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<Float> health = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Vec3 c = kraken.get().center();
			player.teleportTo(c.x, c.y, c.z);
			player.setHealth(player.getMaxHealth());
			health.set(player.getHealth());
			nearestIdleOrAny(player).startAttack(KrakenTentacleEntity.Attack.SWEEP, player, 1.0F);
		});
		context.waitTicks(KrakenTentacleEntity.SWEEP_WINDUP + KrakenTentacleEntity.SWEEP_STRIKE + 4);
		server.runOnServer(mc -> {
			float now = player(mc).getHealth();
			check(now < health.get() - 3.0F, "balayage : le joueur au sol doit être touché, " + health.get() + " → " + now);
			LOGGER.info("[mcextended-test] Balayage OK : {} → {}", health.get(), now);
		});
		context.waitTicks(60);
	}

	/** L'Agrippe attrape le joueur immobile et le tire vers le bord ; trois coups sur le tentacule le libèrent. */
	private void testGrab(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<KrakenTentacleEntity> grabber = new AtomicReference<>();
		AtomicReference<Double> startDist = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Vec3 c = kraken.get().center();
			player.teleportTo(c.x, c.y, c.z);
			player.setHealth(player.getMaxHealth());
			KrakenTentacleEntity t = nearestIdleOrAny(player);
			grabber.set(t);
			startDist.set(horizontal(player.position(), t.pivot()));
			t.startAttack(KrakenTentacleEntity.Attack.GRAB, player, 1.0F);
		});
		context.waitTicks(KrakenTentacleEntity.GRAB_WINDUP + KrakenTentacleEntity.GRAB_STRIKE + 15);
		context.takeScreenshot("mcextended_calamar_agrippe");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			KrakenTentacleEntity t = grabber.get();
			check(t.mode() == KrakenTentacleEntity.Mode.HOLD && t.held() == player, "agrippe : le joueur immobile doit être attrapé, mode " + t.mode());
			double dist = horizontal(player.position(), t.pivot());
			check(dist < startDist.get() - 0.5, "agrippe : le joueur doit être tiré vers le bord, " + startDist.get() + " → " + dist);
			for (int i = 0; i < KrakenTentacleEntity.HITS_TO_RELEASE; i++) {
				kraken.get().invulnerableTime = 0;
				t.hurtServer(level(mc), level(mc).damageSources().playerAttack(player), 4.0F);
			}
			check(t.mode() == KrakenTentacleEntity.Mode.RETRACT && t.held() == null, "agrippe : 3 coups doivent le faire lâcher, mode " + t.mode());
			LOGGER.info("[mcextended-test] Agrippe OK : tiré de {} à {} blocs du bord, libéré en 3 coups", String.format("%.1f", startDist.get()), String.format("%.1f", dist));
			kraken.get().setHealth(kraken.get().getMaxHealth());
		});
		context.waitTicks(60);
	}

	/** Sous la moitié de sa vie, deux tentacules de plus sortent du vide. */
	private void testPhase2(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setHealth(player.getMaxHealth());
			kraken.get().setHealth(240.0F);
		});
		context.waitTicks(80);
		server.runOnServer(mc -> {
			int count = kraken.get().tentacles().size();
			check(count == KrakenEntity.TENTACLES_PHASE_2, "phase 2 : 6 tentacules attendus, trouvé " + count);
		});
		LOGGER.info("[mcextended-test] Phase 2 OK : 6 tentacules");
	}

	/** Tout le monde part : il replonge et retrouve toute sa vie. */
	private void testSleep(ClientGameTestContext context, TestServerContext server) {
		// En spectateur, le joueur ne compte plus dans le combat (comme s'il était parti).
		server.runCommand("gamemode spectator @a");
		context.waitTicks(130);
		server.runOnServer(mc -> {
			KrakenEntity k = kraken.get();
			check(!k.isAwake(), "sommeil : sans joueur sur l'île, il doit se rendormir");
			check(k.getHealth() == k.getMaxHealth(), "sommeil : il doit retrouver toute sa vie, " + k.getHealth());
			check(k.tentacles().isEmpty(), "sommeil : plus aucun tentacule");
		});
		LOGGER.info("[mcextended-test] Sommeil OK");
	}

	/** Mort : il lâche beaucoup d'expérience au centre de l'île. */
	private void testDeath(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runOnServer(mc -> {
			Vec3 c = kraken.get().center();
			player(mc).teleportTo(c.x, c.y, c.z);
			player(mc).setHealth(player(mc).getMaxHealth());
		});
		context.waitTicks(70);
		server.runOnServer(mc -> {
			KrakenEntity k = kraken.get();
			check(k.isAwake(), "mort : il doit se réveiller de nouveau");
			k.setHealth(1.0F);
			k.invulnerableTime = 0;
			KrakenTentacleEntity t = k.tentacles().stream().filter(KrakenTentacleEntity::isPickable).findFirst().orElseThrow();
			t.hurtServer(level(mc), level(mc).damageSources().playerAttack(player(mc)), 10.0F);
			check(k.isDeadOrDying(), "mort : il doit mourir");
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			int orbs = level(mc).getEntitiesOfClass(ExperienceOrb.class, player(mc).getBoundingBox().inflate(10)).stream().mapToInt(ExperienceOrb::getValue).sum();
			check(orbs >= 500, "mort : beaucoup d'expérience attendue, trouvé " + orbs);
			LOGGER.info("[mcextended-test] Mort OK : {} points d'expérience", orbs);
		});
	}

	private KrakenTentacleEntity nearestIdle(ServerPlayer player) {
		return kraken.get().tentacles().stream().filter(t -> t.mode() == KrakenTentacleEntity.Mode.IDLE)
				.min(Comparator.comparingDouble(t -> horizontal(t.pivot(), player.position()))).orElseThrow();
	}

	private KrakenTentacleEntity nearestIdleOrAny(ServerPlayer player) {
		List<KrakenTentacleEntity> all = kraken.get().tentacles();
		return all.stream().filter(t -> t.mode() == KrakenTentacleEntity.Mode.IDLE)
				.min(Comparator.comparingDouble(t -> horizontal(t.pivot(), player.position())))
				.orElseGet(() -> all.stream().filter(KrakenTentacleEntity::isPickable).findFirst().orElseThrow());
	}

	private static double horizontal(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static ServerLevel level(MinecraftServer server) {
		return (ServerLevel) player(server).level();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
