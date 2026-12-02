package com.mcextended.test;

import com.mcextended.boss.BabyDevourerEntity;
import com.mcextended.boss.DevourerContent;
import com.mcextended.boss.DevourerEggBlock;
import com.mcextended.boss.DevourerEntity;
import com.mcextended.boss.DevourerHeadBlock;
import com.mcextended.boss.DevourerNestPiece;
import com.mcextended.boss.DevourerPartEntity;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.world.phys.Vec3;
import com.mcextended.boss.DevourerRewards;
import com.mcextended.client.DevourerRenderer;
import com.mcextended.elite.EliteManager;
import com.mcextended.enchant.ModEnchantments;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test du boss Dévoreur des Profondeurs : nid, réveil, 3 attaques, régénération, récompenses, Voracité, Tête. */
public class BossClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");
	private static final int HOLD = 100000;
	/**
	 * Vrai : ne lance que les tests des nouveautés de la dernière version (consigne de l'auteur : on ne
	 * relance pas tout à chaque fois). Faux : tout le boss.
	 */
	private static final boolean ONLY_NEW = false;

	private final AtomicReference<DevourerEntity> boss = new AtomicReference<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set noon");
			server.runCommand("gamerule doDaylightCycle false");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
			context.waitTicks(10);

			if (ONLY_NEW) {
				testNest(context, server);
				testWake(context, server);
				testBrood(context, server);
				testBroodLimit(context, server);
				testBossBar(context, server);
			} else {
				testSummon(server);
				testNest(context, server);
				testWake(context, server);
				testHitbox(context, server);
				testCharge(context, server);
				testBurrow(context, server);
				testBurrowAnimation(context, server);
				testBrood(context, server);
				testEggsAlwaysThree(context, server);
				testBroodLimit(context, server);
				testRegen(context, server);
				testRenderer(context);
				testBossBar(context, server);
				testRewards(context, server);
				testVoracity(context, server);
				testHead(context, server);
			}
		}
		if (!ONLY_NEW) {
			testStructure(context);
		}
		LOGGER.info("[mcextended-test] TOUT LE BOSS EST PASSÉ");
	}

	/** Dans un vrai monde (pas plat) : /locate trouve un nid, et le nid généré a sa poche, ses minerais et son Dévoreur endormi. */
	private void testStructure(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(settings -> settings.setSeed("4242")).create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamemode creative @a");
			server.runCommand("locate structure mcextended:nid_devoreur");
			AtomicReference<BlockPos> found = new AtomicReference<>();
			server.runOnServer(mc -> {
				ServerLevel level = level(mc);
				Holder<Structure> nest = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(DevourerContent.NEST);
				check(nest.is(DevourerContent.NESTS), "structure : le nid doit être dans le tag nids_devoreur");
				var result = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(nest), player(mc).blockPosition(), 100, false);
				check(result != null, "structure : /locate doit trouver un nid");
				found.set(result.getFirst());
				LOGGER.info("[mcextended-test] /locate : nid trouvé en {} (à {} blocs)", result.getFirst().toShortString(),
						(int) Math.sqrt(result.getFirst().distSqr(player(mc).blockPosition().atY(0))));
			});

			// On va voir sur place : le tronçon de départ se génère, on lit la pièce pour connaître le centre.
			AtomicReference<BlockPos> center = new AtomicReference<>();
			server.runOnServer(mc -> {
				ServerLevel level = level(mc);
				Structure nest = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(DevourerContent.NEST);
				StructureStart start = level.getChunk(found.get()).getStartForStructure(nest);
				check(start != null && start.isValid(), "structure : le nid doit exister au point donné par /locate");
				check(start.getPieces().size() == 1 && start.getPieces().getFirst() instanceof DevourerNestPiece, "structure : une seule pièce de nid attendue");
				BlockPos c = ((DevourerNestPiece) start.getPieces().getFirst()).center();
				check(c.getY() < 0, "structure : le nid doit être sous la couche 0, trouvé y=" + c.getY());
				center.set(c);
				player(mc).teleportTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
			});
			waitUntil(context, server, mc -> !level(mc).getEntitiesOfClass(DevourerEntity.class, new AABB(center.get()).inflate(16)).isEmpty(), 600);
			server.runOnServer(mc -> {
				ServerLevel level = level(mc);
				BlockPos home = center.get();
				List<DevourerEntity> devourers = level.getEntitiesOfClass(DevourerEntity.class, new AABB(home).inflate(16));
				check(devourers.size() == 1, "structure : un seul Dévoreur par nid attendu, trouvé " + devourers.size());
				DevourerEntity devourer = devourers.getFirst();
				check(devourer.isDormant(), "structure : le Dévoreur du nid doit dormir");
				check(home.equals(devourer.home()), "structure : le Dévoreur doit connaître son nid");
				int ores = 0;
				for (BlockPos pos : BlockPos.betweenClosed(home.offset(-14, -6, -14), home.offset(14, 11, 14))) {
					if (DevourerEntity.isEdibleOre(level.getBlockState(pos))) {
						ores++;
					}
				}
				int air = 0;
				for (BlockPos pos : BlockPos.betweenClosed(home.offset(-10, -4, -10), home.offset(10, 6, 10))) {
					if (level.getBlockState(pos).isAir()) {
						air++;
					}
				}
				check(ores >= 20, "structure : les parois doivent être couvertes de minerais, trouvé " + ores);
				check(air >= 1500, "structure : une grosse poche d'air attendue, trouvé " + air);
				LOGGER.info("[mcextended-test] Nid généré en {} : {} blocs d'air, {} minerais, Dévoreur endormi", home.toShortString(), air, ores);
			});
		}
	}

	// ------------------------------------------------------------------

	private void testSummon(TestServerContext server) {
		server.runOnServer(mc -> {
			DevourerEntity summoned = DevourerEntity.TYPE.create(level(mc), EntitySpawnReason.COMMAND);
			check(summoned != null && summoned.getScale() >= 4.9F, "invoqué : taille ×5 attendue");
			check(summoned.getMaxHealth() == 600.0F && summoned.getHealth() == 600.0F, "invoqué : 600 PV pleins attendus");
			check(!summoned.isDormant(), "invoqué : il doit être réveillé directement");
			check(summoned.isPersistenceRequired() && summoned.fireImmune(), "invoqué : persistant et résistant au feu");
			LOGGER.info("[mcextended-test] Dévoreur invoqué : réveillé, 600 PV, taille {}", summoned.getScale());
		});
	}

	private void testNest(ClientGameTestContext context, TestServerContext server) {
		// Un gros bloc d'ardoise des abîmes devant le joueur, où creuser le nid (en deux fois : /fill est limité).
		server.runCommand("execute at @p run fill ~-26 ~4 ~14 ~26 ~25 ~39 minecraft:deepslate");
		server.runCommand("execute at @p run fill ~-26 ~4 ~40 ~26 ~25 ~66 minecraft:deepslate");
		context.waitTicks(5);
		server.runOnServer(mc -> {
			BlockPos center = player(mc).blockPosition().offset(0, 11, 40);
			DevourerEntity devourer = DevourerContent.generateNest(level(mc), center);
			check(devourer != null, "nid : le Dévoreur doit être créé");
			boss.set(devourer);
		});
		context.waitTicks(20);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(devourer.isAlive() && devourer.isDormant(), "nid : le Dévoreur doit dormir dans son nid");
			check(devourer.home() != null, "nid : le Dévoreur doit connaître son nid");
			ServerLevel level = level(mc);
			int ores = 0;
			int rare = 0;
			BlockPos home = devourer.home();
			for (BlockPos pos : BlockPos.betweenClosed(home.offset(-14, -6, -14), home.offset(14, 11, 14))) {
				if (DevourerEntity.isEdibleOre(level.getBlockState(pos))) {
					ores++;
					if (level.getBlockState(pos).is(Blocks.DEEPSLATE_DIAMOND_ORE) || level.getBlockState(pos).is(Blocks.DEEPSLATE_EMERALD_ORE)) {
						rare++;
					}
				}
			}
			int air = 0;
			for (BlockPos pos : BlockPos.betweenClosed(home.offset(-10, -4, -10), home.offset(10, 6, 10))) {
				if (level.getBlockState(pos).isAir()) {
					air++;
				}
			}
			check(ores >= 20, "nid : les parois doivent être couvertes de minerais, trouvé " + ores);
			check(air >= 1500, "nid : une grosse poche d'air attendue, trouvé " + air + " blocs d'air");
			check(level.getBlockState(devourer.blockPosition().below()).isSolid(), "nid : le Dévoreur doit dormir sur un sol solide");
			check(devourer.bossEvent().getPlayers().isEmpty(), "nid : pas de barre de boss tant qu'il dort");
			int[] size = nestSize(level, home);
			check(size[0] >= 33 && size[1] >= 33, "nid : il doit faire ~35 blocs de large, trouvé " + size[0] + " × " + size[1]);
			check(size[2] >= 12 && size[2] <= 16, "nid : il doit faire 12 à 15 blocs de haut, trouvé " + size[2]);
			check(size[3] >= 24, "nid : le sol doit être plat et dégagé sur une grande largeur, trouvé " + size[3] + " blocs");
			LOGGER.info("[mcextended-test] Taille du nid : {} × {} blocs, {} de haut, sol plat sur {} blocs", size[0], size[1], size[2], size[3]);
			LOGGER.info("[mcextended-test] Nid : {} blocs d'air, {} minerais (dont {} diamants/émeraudes), Dévoreur endormi en {}",
					air, ores, rare, devourer.blockPosition().toShortString());
		});
	}

	/**
	 * Mesure le nid : largeur en x et en z (au-dessus du sol), hauteur au centre, et largeur du sol plat
	 * (cases d'air posées sur la couche du sol, le long de l'axe x).
	 */
	private static int[] nestSize(ServerLevel level, BlockPos home) {
		int floorY = home.getY() - 4;
		BlockPos mid = new BlockPos(home.getX(), floorY + 2, home.getZ());
		int wx = 1 + airRun(level, mid, Direction.EAST) + airRun(level, mid, Direction.WEST);
		int wz = 1 + airRun(level, mid, Direction.SOUTH) + airRun(level, mid, Direction.NORTH);
		int height = 1 + airRun(level, new BlockPos(home.getX(), floorY, home.getZ()), Direction.UP);
		int flat = 0;
		for (int dx = -20; dx <= 20; dx++) {
			BlockPos pos = new BlockPos(home.getX() + dx, floorY, home.getZ());
			if (level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isSolid()) {
				flat++;
			}
		}
		return new int[] {wx, wz, height, flat};
	}

	private static int airRun(ServerLevel level, BlockPos from, Direction direction) {
		int n = 0;
		while (n < 40 && level.getBlockState(from.relative(direction, n + 1)).isAir()) {
			n++;
		}
		return n;
	}

	/** On peut le frapper loin de sa tête : un coup sur un segment de la queue blesse le Dévoreur. */
	private void testHitbox(ClientGameTestContext context, TestServerContext server) {
		// Il avance un peu pour que son corps se déplie derrière lui.
		context.waitTicks(40);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(devourer.parts().size() == DevourerEntity.SEGMENTS, "hitbox : 8 segments attendus, trouvé " + devourer.parts().size());
			// Le segment le plus éloigné de la tête.
			DevourerPartEntity tail = devourer.parts().stream()
					.max(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(devourer))).orElseThrow();
			double far = Math.sqrt(tail.distanceToSqr(devourer));
			check(far > 3.5, "hitbox : la queue doit être loin de la tête, elle est à " + far + " blocs");
			check(!devourer.getBoundingBox().intersects(tail.getBoundingBox()), "hitbox : le segment de queue ne doit pas être dans la boîte de la tête");
			ServerPlayer player = player(mc);
			player.setHealth(player.getMaxHealth());
			player.teleportTo(tail.getX() + 1.5, tail.getY(), tail.getZ());
			player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
			player.resetAttackStrengthTicker();
			float before = devourer.getHealth();
			// Le joueur frappe le segment (comme un clic gauche sur la queue).
			player.attack(tail);
			check(devourer.getHealth() < before, "hitbox : frapper un segment doit blesser le Dévoreur (" + before + " -> " + devourer.getHealth() + ")");
			LOGGER.info("[mcextended-test] Hitbox OK : coup sur le segment {}, à {} blocs de la tête : {} -> {} PV",
					tail.index(), String.format("%.1f", far), before, devourer.getHealth());
			devourer.setHealth(devourer.getMaxHealth());
			devourer.setCooldown(HOLD);
		});
		// Côté client aussi, les segments existent et se visent.
		context.waitTicks(5);
		check(context.computeOnClient(mc -> {
			int pickable = 0;
			for (var entity : mc.level.entitiesForRendering()) {
				if (entity instanceof DevourerPartEntity part && part.isPickable() && part.parent() != null) {
					pickable++;
				}
			}
			return pickable == DevourerEntity.SEGMENTS;
		}), "hitbox : le client doit voir 8 segments qu'on peut viser");
		// Une image pour vérifier à l'œil (F3+B) que les boîtes suivent le corps.
		context.runOnClient(mc -> mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.ALWAYS_ON));
		for (int shot = 0; shot < 2; shot++) {
			// Il tourne autour du joueur un moment (le corps se courbe), puis on le regarde d'en haut.
			context.waitTicks(30);
			String tp = server.computeOnServer(mc -> {
				Vec3 mid = boss.get().joint(4);
				return String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f", mid.x + 5.0, mid.y + 6.5, mid.z + 1.0, mid.x, mid.y, mid.z);
			});
			server.runCommand(tp);
			context.waitTicks(3);
			context.takeScreenshot("mcextended_devoreur_hitbox_" + shot);
		}
		context.runOnClient(mc -> mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.NEVER));
	}

	/** La ponte donne toujours 3 œufs, à 3 places différentes (répété plusieurs fois). */
	private void testEggsAlwaysThree(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=mcextended:bebe_devoreur]");
		for (int round = 0; round < 8; round++) {
			final int r = round;
			server.runOnServer(mc -> {
				ServerLevel level = level(mc);
				DevourerEntity devourer = boss.get();
				int laid = devourer.layEggs(level);
				List<BlockPos> eggs = new ArrayList<>();
				for (BlockPos pos : BlockPos.betweenClosed(devourer.blockPosition().offset(-9, -5, -9), devourer.blockPosition().offset(9, 5, 9))) {
					if (level.getBlockState(pos).is(DevourerContent.EGG)) {
						eggs.add(pos.immutable());
					}
				}
				check(laid == DevourerEntity.EGGS && eggs.size() == DevourerEntity.EGGS,
						"ponte n°" + (r + 1) + " : 3 œufs attendus, pondus " + laid + ", trouvés " + eggs.size());
				for (BlockPos egg : eggs) {
					check(level.getBlockState(egg.below()).isSolid(), "ponte : chaque œuf doit être posé sur un sol solide");
					level.setBlockAndUpdate(egg, Blocks.AIR.defaultBlockState());
				}
				// Il bouge un peu entre deux pontes.
				devourer.teleportTo(devourer.getX() + (r % 2 == 0 ? 2 : -2), devourer.getY(), devourer.getZ() + (r % 3) - 1);
			});
			context.waitTicks(2);
		}
		LOGGER.info("[mcextended-test] Ponte : 3 œufs à chaque fois, 8 pontes de suite");
	}

	/** Il s'enfonce dans le sol petit à petit, puis ressort en montant (pas d'apparition d'un coup). */
	private void testBurrowAnimation(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			player(mc).teleportTo(devourer.getX() + 7, devourer.getY(), devourer.getZ());
			player(mc).setHealth(player(mc).getMaxHealth());
			devourer.startAttack(level(mc), DevourerEntity.Attack.BURROW);
		});
		context.waitTicks(10);
		server.runOnServer(mc -> {
			float sink = boss.get().sink();
			check(sink > 0.2F && sink < 0.8F && !boss.get().isInvisible(), "enfouissement : à mi-chemin il doit être à moitié enfoncé, trouvé " + sink);
			LOGGER.info("[mcextended-test] Enfouissement : à 0,5 s, il est enfoncé à {} %", (int) (sink * 100));
		});
		check(context.computeOnClient(mc -> {
			for (var entity : mc.level.entitiesForRendering()) {
				if (entity instanceof DevourerEntity devourer && devourer.sink(1.0F) > 0.1F) {
					return true;
				}
			}
			return false;
		}), "enfouissement : le client doit le voir s'enfoncer");
		waitUntil(context, server, mc -> boss.get().phase() == DevourerEntity.Phase.EMERGE, 140);
		context.waitTicks(6);
		server.runOnServer(mc -> {
			float sink = boss.get().sink();
			check(boss.get().phase() == DevourerEntity.Phase.EMERGE && sink > 0.1F && sink < 0.9F && !boss.get().isInvisible(),
					"surgissement : il doit sortir du sol en montant, trouvé " + sink + " en phase " + boss.get().phase());
			LOGGER.info("[mcextended-test] Surgissement : 0,3 s après, encore enfoncé à {} %", (int) (sink * 100));
		});
		waitUntil(context, server, mc -> boss.get().phase() == DevourerEntity.Phase.IDLE, 40);
		server.runOnServer(mc -> {
			check(boss.get().sink() == 0.0F, "surgissement : il doit être complètement sorti");
			boss.get().setCooldown(HOLD);
			player(mc).setHealth(player(mc).getMaxHealth());
		});
	}

	private void testWake(ClientGameTestContext context, TestServerContext server) {
		// Un joueur en créatif tout près ne le réveille pas.
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			player(mc).teleportTo(devourer.getX() + 4, devourer.getY(), devourer.getZ());
		});
		context.waitTicks(20);
		server.runOnServer(mc -> check(boss.get().isDormant(), "réveil : un joueur en créatif ne doit pas le réveiller"));

		// Miner un minerai du nid (de loin) le réveille.
		server.runCommand("execute as @p at @s run tp @s ~ ~ ~-40");
		server.runCommand("gamemode survival @a");
		context.waitTicks(5);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(player(mc).distanceTo(devourer) > DevourerEntity.WAKE_RANGE, "réveil : le joueur doit être loin");
			BlockPos ore = devourer.findOre(level(mc));
			check(ore != null, "réveil : il faut un minerai dans le nid");
			player(mc).gameMode.destroyBlock(ore);
			check(!devourer.isDormant(), "réveil : miner un minerai du nid doit le réveiller");
			LOGGER.info("[mcextended-test] Réveil en minant un minerai OK");
			devourer.setDormant(true);
			devourer.setTarget(null);
		});

		// S'approcher à moins de 15 blocs le réveille.
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
			player.setHealth(400.0F);
			DevourerEntity devourer = boss.get();
			player.teleportTo(devourer.getX() + 6, devourer.getY(), devourer.getZ());
		});
		context.waitTicks(15);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(!devourer.isDormant(), "réveil : s'approcher à moins de 15 blocs doit le réveiller");
			check(devourer.getTarget() == player(mc), "réveil : il doit viser le joueur");
			devourer.setCooldown(HOLD);
		});
		context.waitTicks(12);
		server.runOnServer(mc -> {
			check(boss.get().bossEvent().getPlayers().contains(player(mc)), "réveil : la barre de boss doit s'afficher");
			LOGGER.info("[mcextended-test] Réveil à l'approche OK, barre de boss affichée");
		});
	}

	private void testCharge(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			ServerPlayer player = player(mc);
			player.removeAllEffects();
			player.teleportTo(devourer.getX() + 7, devourer.getY(), devourer.getZ());
			devourer.startAttack(level(mc), DevourerEntity.Attack.CHARGE);
		});
		waitUntil(context, server, mc -> player(mc).hasEffect(MobEffects.POISON), 160);
		server.runOnServer(mc -> {
			MobEffectInstance poison = player(mc).getEffect(MobEffects.POISON);
			check(poison != null && poison.getAmplifier() == 1, "charge : la morsure doit donner Poison II");
			check(poison.getDuration() > 20 * 6, "charge : le poison doit durer 8 s, reste " + poison.getDuration());
			check(boss.get().phase() == DevourerEntity.Phase.RETREAT, "charge : il doit s'éloigner après la morsure, phase " + boss.get().phase());
			LOGGER.info("[mcextended-test] Charge OK : Poison II, puis il s'éloigne");
		});
		waitUntil(context, server, mc -> boss.get().phase() == DevourerEntity.Phase.IDLE, 120);
		server.runOnServer(mc -> {
			boss.get().setCooldown(HOLD);
			player(mc).removeAllEffects();
			player(mc).setHealth(player(mc).getMaxHealth());
		});
	}

	private void testBurrow(ClientGameTestContext context, TestServerContext server) {
		// 1. Le joueur reste dans la zone : il est touché.
		AtomicReference<Float> before = new AtomicReference<>();
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			player(mc).teleportTo(devourer.getX() + 6, devourer.getY(), devourer.getZ() + 2);
			devourer.startAttack(level(mc), DevourerEntity.Attack.BURROW);
		});
		waitUntil(context, server, mc -> boss.get().phase() == DevourerEntity.Phase.WARN, 120);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(devourer.isInvisible() && devourer.isInvulnerable(), "enfouissement : sous terre il doit être invisible et intouchable");
			before.set(player(mc).getHealth());
		});
		waitUntil(context, server, mc -> boss.get().phase() == DevourerEntity.Phase.IDLE, 60);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			float after = player(mc).getHealth();
			check(!devourer.isInvisible() && !devourer.isInvulnerable(), "enfouissement : il doit ressortir visible");
			check(after < before.get() - 10.0F, "enfouissement : le surgissement doit blesser le joueur resté dans la zone (" + before.get() + " -> " + after + ")");
			check(devourer.distanceTo(player(mc)) < 4.0F, "enfouissement : il doit surgir là où était le joueur");
			LOGGER.info("[mcextended-test] Enfouissement OK : {} -> {} PV", before.get(), after);
			devourer.setCooldown(HOLD);
			player(mc).setHealth(player(mc).getMaxHealth());
		});
		context.waitTicks(20);

		// 2. Le joueur sort de la zone pendant que le sol tremble : rien.
		server.runOnServer(mc -> boss.get().startAttack(level(mc), DevourerEntity.Attack.BURROW));
		waitUntil(context, server, mc -> boss.get().phase() == DevourerEntity.Phase.WARN, 120);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.teleportTo(player.getX() - 7, player.getY(), player.getZ());
			player.setHealth(player.getMaxHealth());
		});
		waitUntil(context, server, mc -> boss.get().phase() == DevourerEntity.Phase.IDLE, 60);
		server.runOnServer(mc -> {
			// (Le joueur a pu frôler une paroi en étant téléporté : on vérifie seulement qu'il n'a pas pris le gros coup.)
			check(player(mc).getHealth() > player(mc).getMaxHealth() - 10.0F, "enfouissement : hors de la zone, le joueur ne doit pas être touché ("
					+ player(mc).getHealth() + " PV)");
			boss.get().setCooldown(HOLD);
			LOGGER.info("[mcextended-test] Enfouissement esquivé OK");
		});
	}

	private void testBrood(ClientGameTestContext context, TestServerContext server) {
		List<BlockPos> eggs = new ArrayList<>();
		server.runOnServer(mc -> boss.get().startAttack(level(mc), DevourerEntity.Attack.BROOD));
		context.waitTicks(14);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			for (BlockPos pos : BlockPos.betweenClosed(boss.get().blockPosition().offset(-10, -8, -10), boss.get().blockPosition().offset(10, 8, 10))) {
				if (level.getBlockState(pos).is(DevourerContent.EGG)) {
					eggs.add(pos.immutable());
				}
			}
			check(eggs.size() == DevourerEntity.EGGS, "ponte : 3 œufs attendus, trouvé " + eggs.size() + ", phase " + boss.get().phase() + " en " + boss.get().blockPosition().toShortString());
		});
		// La ponte se termine, puis on l'empêche d'attaquer de nouveau pendant qu'on regarde les œufs.
		context.waitTicks(20);
		server.runOnServer(mc -> boss.get().setCooldown(HOLD));
		// ~5 s : les œufs sont toujours là, et ne craquent pas encore.
		context.waitTicks(80);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			for (BlockPos pos : eggs) {
				check(level.getBlockState(pos).is(DevourerContent.EGG) && !level.getBlockState(pos).getValue(DevourerEggBlock.CRACKING),
						"éclosion : à ~5 s, l'œuf doit être encore là et pas encore en train de craquer");
			}
		});
		// ~6,1 s : dernière seconde, ils craquent.
		context.waitTicks(18);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			for (BlockPos pos : eggs) {
				check(level.getBlockState(pos).is(DevourerContent.EGG) && level.getBlockState(pos).getValue(DevourerEggBlock.CRACKING),
						"éclosion : dans la dernière seconde, l'œuf doit craquer");
			}
			LOGGER.info("[mcextended-test] Éclosion : œufs encore là à ~6 s, et ils craquent dans la dernière seconde");
		});
		// ~7,4 s : éclos.
		context.waitTicks(25);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			for (BlockPos pos : eggs) {
				check(!level.getBlockState(pos).is(DevourerContent.EGG), "ponte : les œufs doivent éclore en ~7 s");
			}
			List<BabyDevourerEntity> babies = level.getEntitiesOfClass(BabyDevourerEntity.class, boss.get().getBoundingBox().inflate(20));
			check(babies.size() == eggs.size(), "ponte : un bébé par œuf attendu, trouvé " + babies.size());
			for (BabyDevourerEntity baby : babies) {
				check(baby.getMaxHealth() == 10.0F, "bébé : 10 PV attendus");
				check(!EliteManager.isElite(baby), "bébé : jamais élite");
				check(baby.getScale() < 1.0F, "bébé : il doit être petit");
			}
			LOGGER.info("[mcextended-test] Ponte OK : {} œufs, {} bébés", eggs.size(), babies.size());
			boss.get().setCooldown(HOLD);
		});
		// Un œuf se casse en un coup, sans bébé.
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			BlockPos pos = eggs.getFirst();
			level.setBlockAndUpdate(pos, DevourerContent.EGG.defaultBlockState());
			check(level.getBlockState(pos).getDestroySpeed(level, pos) == 0.0F, "œuf : il doit se casser en un coup");
			player(mc).gameMode.destroyBlock(pos);
			check(!level.getBlockState(pos).is(DevourerContent.EGG), "œuf : cassé par le joueur");
		});
		server.runCommand("kill @e[type=mcextended:bebe_devoreur]");
		context.waitTicks(DevourerEggBlock.HATCH_TICKS + 10);
		server.runOnServer(mc -> check(level(mc).getEntitiesOfClass(BabyDevourerEntity.class, boss.get().getBoundingBox().inflate(20)).isEmpty(),
				"œuf : un œuf cassé ne doit pas éclore"));
	}

	/** Au plus 2 pontes ; ensuite il attend que tous ses bébés et ses œufs aient disparu, puis il peut repondre. */
	private void testBroodLimit(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=mcextended:bebe_devoreur]");
		context.waitTicks(3);
		AtomicInteger eggsBefore = new AtomicInteger();
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			DevourerEntity devourer = boss.get();
			devourer.setCooldown(HOLD);
			check(devourer.canBrood(level), "limite : sans bébé ni œuf, il doit pouvoir pondre");
			while (devourer.broods() < DevourerEntity.MAX_BROODS) {
				devourer.layEggs(level);
			}
			check(!devourer.canBrood(level), "limite : après 2 pontes, il ne doit plus pouvoir pondre");
			check(!devourer.availableAttacks(level, null).contains(DevourerEntity.Attack.BROOD), "limite : après 2 pontes, la ponte ne doit plus être choisie");
			check(devourer.availableAttacks(level, null).size() == 2, "limite : il doit choisir une des 2 autres attaques");
			eggsBefore.set(eggsAround(level, devourer).size());
			devourer.startAttack(level, DevourerEntity.Attack.BROOD);
		});
		// Même forcée, la ponte ne donne aucun œuf de plus.
		context.waitTicks(15);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			int now = eggsAround(level, boss.get()).size();
			check(now == eggsBefore.get(), "limite : une 3e ponte ne doit pas pondre d'œuf (avant " + eggsBefore.get() + ", après " + now + ")");
			LOGGER.info("[mcextended-test] Limite de ponte : 2 pontes ({} œufs), puis plus de ponte", now);
		});
		context.waitTicks(20);
		// Un œuf éclot (le bébé est rattaché à lui), les autres sont cassés : il attend que le bébé meure.
		AtomicReference<BabyDevourerEntity> baby = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			DevourerEntity devourer = boss.get();
			devourer.setCooldown(HOLD);
			List<BlockPos> eggs = eggsAround(level, devourer);
			DevourerEggBlock.hatch(level, eggs.getFirst());
			for (BlockPos pos : eggs.subList(1, eggs.size())) {
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
			List<BabyDevourerEntity> babies = level.getEntitiesOfClass(BabyDevourerEntity.class, devourer.getBoundingBox().inflate(30));
			check(babies.size() == 1, "limite : un seul bébé attendu, trouvé " + babies.size());
			check(devourer.getUUID().equals(babies.getFirst().owner()), "limite : le bébé doit être rattaché à son Dévoreur");
			baby.set(babies.getFirst());
			check(devourer.offspring(level) == 1, "limite : il doit rester 1 descendant (le bébé), trouvé " + devourer.offspring(level));
			check(!devourer.canBrood(level), "limite : tant qu'un bébé vit, il ne doit pas repondre");
		});
		server.runCommand("kill @e[type=mcextended:bebe_devoreur]");
		context.waitTicks(2);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			DevourerEntity devourer = boss.get();
			check(!baby.get().isAlive(), "limite : le bébé doit être mort");
			check(devourer.canBrood(level), "limite : tous ses bébés et œufs ont disparu, il doit pouvoir repondre");
			check(devourer.broods() == 0, "limite : le compteur de pontes doit repartir de zéro");
			check(devourer.availableAttacks(level, null).contains(DevourerEntity.Attack.BROOD), "limite : la ponte doit de nouveau être possible");
			int laid = devourer.layEggs(level);
			check(laid == DevourerEntity.EGGS && devourer.canBrood(level), "limite : il doit repondre (1re ponte du nouveau tour)");
			for (BlockPos pos : eggsAround(level, devourer)) {
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
			LOGGER.info("[mcextended-test] Limite de ponte : reprise OK après la mort des bébés");
		});
	}

	private static List<BlockPos> eggsAround(ServerLevel level, DevourerEntity devourer) {
		List<BlockPos> eggs = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(devourer.blockPosition().offset(-10, -8, -10), devourer.blockPosition().offset(10, 8, 10))) {
			if (level.getBlockState(pos).is(DevourerContent.EGG)) {
				eggs.add(pos.immutable());
			}
		}
		return eggs;
	}

	/**
	 * La barre de boss n'apparaît jamais en double : près du boss, après une mort et une réapparition, et
	 * après que son tronçon a été déchargé puis rechargé (on part très loin et on revient).
	 */
	private void testBossBar(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=mcextended:bebe_devoreur]");
		server.runCommand("gamemode creative @a");
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			devourer.setCooldown(HOLD);
			player(mc).teleportTo(devourer.getX() + 8, devourer.getY(), devourer.getZ());
		});
		context.waitTicks(20);
		checkOneBar(context, server, "près du boss");

		// Le scénario de l'auteur : il meurt près du boss et réapparaît loin (le jeu crée un nouvel objet joueur),
		// le tronçon du Dévoreur est déchargé, puis il revient.
		AtomicReference<Vec3> at = new AtomicReference<>();
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			at.set(devourer.position());
		});
		server.runCommand("execute as @p at @e[type=mcextended:devoreur,limit=1] run spawnpoint @s ~3000 200 ~");
		server.runCommand("kill @p");
		context.waitTicks(10);
		context.runOnClient(mc -> {
			mc.player.respawn();
			mc.setScreen(null);
		});
		waitUntil(context, server, mc -> boss.get().isRemoved(), 2400);
		server.runOnServer(mc -> {
			check(player(mc).distanceToSqr(at.get()) > 1000.0 * 1000.0, "barre : le joueur doit réapparaître loin du boss");
			check(boss.get().isRemoved(), "barre : le Dévoreur doit être déchargé quand on est loin");
		});
		context.waitTicks(5);
		int away = clientBars(context);
		check(away == 0, "barre : mort puis réapparu loin, plus aucune barre ne doit s'afficher, trouvé " + away);
		LOGGER.info("[mcextended-test] Barre : mort, réapparu loin, Dévoreur déchargé, plus de barre affichée");

		// On revient : il est rechargé, une seule barre et un seul Dévoreur.
		server.runOnServer(mc -> player(mc).teleportTo(at.get().x + 8, at.get().y, at.get().z));
		waitUntil(context, server, mc -> !devourers(level(mc)).isEmpty(), 1200);
		context.waitTicks(40);
		server.runOnServer(mc -> {
			List<? extends DevourerEntity> all = devourers(level(mc));
			check(all.size() == 1, "barre : un seul Dévoreur attendu après le retour, trouvé " + all.size());
			boss.set(all.getFirst());
			boss.get().setCooldown(HOLD);
		});
		checkOneBar(context, server, "après la mort, la réapparition loin et le retour");
		server.runCommand("execute as @p at @s run spawnpoint @s ~ ~ ~");
	}

	private void checkOneBar(ClientGameTestContext context, TestServerContext server, String when) {
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(devourer.bossEvent().getPlayers().size() == 1 && devourer.bossEvent().getPlayers().contains(player(mc)),
					"barre (" + when + ") : le joueur doit être le seul inscrit à la barre, trouvé " + devourer.bossEvent().getPlayers().size());
			check(devourers(level(mc)).size() == 1, "barre (" + when + ") : un seul Dévoreur attendu, trouvé " + devourers(level(mc)).size());
		});
		int bars = clientBars(context);
		check(bars == 1, "barre (" + when + ") : une seule barre visible attendue, trouvé " + bars);
		LOGGER.info("[mcextended-test] Barre de boss {} : une seule barre, un seul Dévoreur", when);
	}

	private static List<? extends DevourerEntity> devourers(ServerLevel level) {
		return level.getEntities(DevourerEntity.TYPE, DevourerEntity::isAlive);
	}

	/** Le nombre de barres de boss affichées à l'écran du joueur. */
	private static int clientBars(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			try {
				Field events = BossHealthOverlay.class.getDeclaredField("events");
				events.setAccessible(true);
				return ((Map<?, ?>) events.get(mc.gui.getBossOverlay())).size();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private void testRegen(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<BlockPos> meal = new AtomicReference<>();
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			devourer.setHealth(300.0F);
			meal.set(devourer.findOre(level(mc)));
			check(meal.get() != null, "régénération : il faut un minerai dans le nid");
			check(devourer.startRegen(level(mc)), "régénération : il doit partir manger");
		});
		waitUntil(context, server, mc -> boss.get().getHealth() > 300.0F, 300);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(devourer.getHealth() >= 325.0F, "régénération : manger un minerai doit le soigner, PV " + devourer.getHealth());
			LOGGER.info("[mcextended-test] Régénération OK : 300 -> {} PV", devourer.getHealth());
			// Recharge : il ne peut pas remanger tout de suite.
			check(devourer.regenCooldown() >= DevourerEntity.REGEN_COOLDOWN - 5, "régénération : recharge de 20 s attendue, trouvé " + devourer.regenCooldown());
			devourer.setHealth(300.0F);
			check(!devourer.startRegen(level(mc)), "régénération : pendant la recharge, il ne doit pas remanger");
			devourer.setCooldown(0);
		});
		// Même blessé et libre d'agir, il ne se soigne pas pendant la recharge.
		context.waitTicks(100);
		server.runOnServer(mc -> {
			DevourerEntity devourer = boss.get();
			check(devourer.getHealth() <= 300.0F, "régénération : aucun soin pendant la recharge, PV " + devourer.getHealth());
			check(devourer.regenCooldown() > 0 && devourer.regenCooldown() < DevourerEntity.REGEN_COOLDOWN - 90, "régénération : la recharge doit s'écouler");
			LOGGER.info("[mcextended-test] Recharge de régénération OK : encore {} s", devourer.regenCooldown() / 20);
			devourer.setCooldown(HOLD);
		});
		server.runCommand("kill @e[type=mcextended:bebe_devoreur]");
		server.runOnServer(mc -> boss.get().setCooldown(HOLD));
	}

	private void testRenderer(ClientGameTestContext context) {
		check(context.computeOnClient(mc -> {
			boolean big = false;
			for (var entity : mc.level.entitiesForRendering()) {
				if (entity.getType() == DevourerEntity.TYPE) {
					big = (Object) mc.getEntityRenderDispatcher().getRenderer(entity) instanceof DevourerRenderer;
				}
			}
			return big;
		}), "rendu : le client doit voir le Dévoreur avec son modèle");
		LOGGER.info("[mcextended-test] Rendu du Dévoreur OK");
	}

	private void testRewards(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.teleportTo(boss.get().getX() + 5, boss.get().getY(), boss.get().getZ());
			boss.get().hurtServer(level(mc), level(mc).damageSources().playerAttack(player), 100000.0F);
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			check(!boss.get().isAlive(), "récompenses : le Dévoreur doit être mort");
			check(boss.get().bossEvent().getPlayers().isEmpty(), "récompenses : la barre de boss doit disparaître");
			List<ItemStack> drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(6)).stream().map(ItemEntity::getItem).toList();
			check(drops.stream().anyMatch(s -> s.is(DevourerContent.MANDIBLE)), "récompenses : la Mandibule du Dévoreur doit tomber");
			check(drops.stream().noneMatch(s -> s.is(Items.NETHERITE_PICKAXE)), "récompenses : plus de pioche Mâchoire du Dévoreur");
			check(drops.stream().anyMatch(s -> s.is(Items.ENCHANTED_BOOK) && ModEnchantments.level(storedBook(s), ModEnchantments.VORACITY) == 1),
					"récompenses : le livre de Voracité doit tomber");
			check(drops.stream().anyMatch(s -> s.is(DevourerContent.HEAD_ITEM)), "récompenses : la Tête du Dévoreur doit tomber");
			check(drops.stream().anyMatch(s -> s.is(Items.RAW_IRON)) && drops.stream().anyMatch(s -> s.is(Items.DIAMOND)), "récompenses : des minerais divers doivent tomber");
			check(drops.stream().noneMatch(DevourerRewards::isHeart), "récompenses : plus de Cœur du Dévoreur");
			check(drops.stream().noneMatch(s -> s.is(Items.NETHERITE_INGOT) || s.is(Items.TOTEM_OF_UNDYING) || s.is(Items.ENCHANTED_GOLDEN_APPLE)),
					"récompenses : plus de netherite, totem ni pommes");
			LOGGER.info("[mcextended-test] Récompenses OK : {} objets", drops.size());
		});
		server.runCommand("kill @e[type=item]");
		server.runCommand("kill @e[type=experience_orb]");
		context.waitTicks(5);
	}

	private static ItemStack storedBook(ItemStack book) {
		// Le livre garde ses enchantements dans « stored_enchantments » : on les copie sur un objet pour lire le niveau.
		ItemStack copy = new ItemStack(Items.DIAMOND_PICKAXE);
		var stored = book.get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);
		if (stored != null) {
			copy.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, stored);
		}
		return copy;
	}

	private void testVoracity(ClientGameTestContext context, TestServerContext server) {
		// 40 blocs de pierre minés loin du joueur (pour que l'XP reste par terre) : environ 10 points d'XP attendus.
		AtomicReference<BlockPos> start = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
			pickaxe.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ModEnchantments.VORACITY), 1);
			player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pickaxe);
			BlockPos base = player.blockPosition().offset(-30, 0, -30);
			start.set(base);
			for (int i = 0; i < 40; i++) {
				BlockPos pos = base.offset(i % 8, 0, i / 8);
				level.setBlockAndUpdate(pos, i % 2 == 0 ? Blocks.STONE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState());
				player.gameMode.destroyBlock(pos);
			}
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			BlockPos base = start.get();
			int xp = 0;
			for (ExperienceOrb orb : level(mc).getEntitiesOfClass(ExperienceOrb.class, new AABB(base).inflate(12))) {
				xp += orb.getValue();
			}
			check(xp > 0 && xp <= 40, "Voracité : miner de la pierre doit donner un peu d'XP, trouvé " + xp);
			LOGGER.info("[mcextended-test] Voracité OK : {} XP pour 40 blocs de roche", xp);
		});
	}

	private void testHead(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<BlockPos> at = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			BlockPos pos = player(mc).blockPosition().offset(3, 0, 0);
			at.set(pos);
			level.setBlockAndUpdate(pos, DevourerContent.HEAD.defaultBlockState().setValue(DevourerHeadBlock.FACING, Direction.WEST));
			level.setBlockAndUpdate(pos.offset(0, 0, 3), DevourerContent.HEAD.defaultBlockState().setValue(DevourerHeadBlock.WALL, true));
			check(!level.getBlockState(pos).getValue(DevourerHeadBlock.OPEN), "tête : pinces fermées au repos");
			level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
		});
		AtomicInteger opened = new AtomicInteger();
		for (int i = 0; i < 20; i++) {
			context.waitTick();
			server.runOnServer(mc -> {
				if (level(mc).getBlockState(at.get()).getValue(DevourerHeadBlock.OPEN)) {
					opened.incrementAndGet();
				}
			});
		}
		check(opened.get() > 0 && opened.get() < 20, "tête : alimentée, les pinces doivent claquer (ouvertes " + opened.get() + "/20 ticks)");
		server.runOnServer(mc -> level(mc).setBlockAndUpdate(at.get().east(), Blocks.AIR.defaultBlockState()));
		context.waitTicks(12);
		server.runOnServer(mc -> check(!level(mc).getBlockState(at.get()).getValue(DevourerHeadBlock.OPEN), "tête : sans courant, les pinces se referment"));
		LOGGER.info("[mcextended-test] Tête du Dévoreur OK : pinces qui claquent ({} ticks ouvertes sur 20)", opened.get());
	}

	// ------------------------------------------------------------------

	private void waitUntil(ClientGameTestContext context, TestServerContext server, Function<MinecraftServer, Boolean> condition, int maxTicks) {
		for (int i = 0; i < maxTicks; i++) {
			if (server.computeOnServer(condition::apply)) {
				return;
			}
			context.waitTick();
		}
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
