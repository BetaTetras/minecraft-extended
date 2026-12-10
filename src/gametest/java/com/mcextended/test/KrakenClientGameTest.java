package com.mcextended.test;

import com.mcextended.enchant.Cooldowns;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.enchant.InkCloud;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import com.mcextended.kraken.KrakenContent;
import com.mcextended.kraken.KrakenRewards;
import com.mcextended.kraken.TentacleTrophyBlock;
import com.mcextended.kraken.TentacleTrophyBlockEntity;
import com.mcextended.meteor.MeteorContent;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mcextended.kraken.KrakenEntity;
import com.mcextended.kraken.KrakenIslandPiece;
import com.mcextended.kraken.KrakenWorldData;
import com.mcextended.kraken.KrakenTentacleEntity;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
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
			testInkCloud(context, server);
			testTrophy(context, server);
		}
		testStructure(context);
		LOGGER.info("[mcextended-test] TOUT LE CALAMAR EST PASSÉ");
	}

	/** /elite calamar ile : l'île de l'auteur, calamar de 500 PV caché dessous, réveillé par le joueur sur la plateforme. */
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
			var floor = k.home();
			check(k.radius() == 10.0, "île : plateforme de rayon 10 attendue, trouvé " + k.radius());
			check(!level.getBlockState(floor).isAir() && !level.getBlockState(floor.offset(9, 0, 0)).isAir(), "île : le sol de la plateforme doit être posé");
			check(Math.abs(player.getY() - (floor.getY() + 1)) < 0.6, "île : le joueur doit être debout sur la plateforme, y " + player.getY());
			LOGGER.info("[mcextended-test] Île OK : île de l'auteur posée, sol en {}, calamar caché {} blocs dessous", floor.toShortString(), Math.round(player.getY() - k.getY()));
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
				check(Math.abs(r - k.pivotRadius()) < 0.1, "tentacules : ils doivent sortir au bord de l'île, rayon " + r);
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
		AtomicReference<KrakenTentacleEntity> slammer = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Vec3 c = spot();
			player.teleportTo(c.x + 1.5, c.y, c.z);
			player.setHealth(player.getMaxHealth());
			health.set(player.getHealth());
			KrakenTentacleEntity t = nearestIdleOrAny(player);
			// Les tentacules sont placés au hasard autour de l'île : on met le joueur à portée de celui qui frappe.
			Vec3 in = kraken.get().center().subtract(t.pivot()).multiply(1.0, 0.0, 1.0).normalize();
			player.teleportTo(t.pivot().x + in.x * 6.0, c.y, t.pivot().z + in.z * 6.0);
			slammer.set(t);
			t.startAttack(KrakenTentacleEntity.Attack.SLAM, player, 1.0F);
		});
		context.waitTicks(KrakenTentacleEntity.SLAM_WINDUP + KrakenTentacleEntity.SLAM_STRIKE + 4);
		server.runOnServer(mc -> {
			float now = player(mc).getHealth();
			check(now < health.get() - 4.0F, "fouet : le joueur immobile doit être touché, " + health.get() + " → " + now
					+ ", joueur " + player(mc).position().subtract(kraken.get().center()) + ", tentacule " + slammer.get().mode() + " visée " + slammer.get().aim()
					+ " pied " + slammer.get().pivot().subtract(kraken.get().center()));
			LOGGER.info("[mcextended-test] Fouet OK : {} → {}", health.get(), now);
		});
		context.waitTicks(80);
	}

	/** Le Balayage touche le joueur qui reste au sol. */
	private void testSweep(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<Float> health = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Vec3 c = spot();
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
			Vec3 c = spot();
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
		testPlunge(context, server);
	}

	/** Agrippe jusqu'au bout : arrivé au bord, le tentacule replonge et emporte le joueur dans le vide. */
	private void testPlunge(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<KrakenTentacleEntity> grabber = new AtomicReference<>();
		AtomicReference<Double> startY = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			// Il vole (sinon il tomberait du bord avant d'être attrapé) : on mesure seulement où le tentacule l'emmène.
			player.getAbilities().mayfly = true;
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			KrakenTentacleEntity t = nearestIdleOrAny(player);
			Vec3 in = kraken.get().center().subtract(t.pivot()).multiply(1.0, 0.0, 1.0).normalize();
			player.teleportTo(t.pivot().x + in.x * 0.9, spot().y, t.pivot().z + in.z * 0.9);
			grabber.set(t);
			startY.set(player.getY());
			t.startAttack(KrakenTentacleEntity.Attack.GRAB, player, 1.0F);
		});
		context.waitTicks(KrakenTentacleEntity.GRAB_WINDUP + KrakenTentacleEntity.GRAB_STRIKE + 20 + KrakenTentacleEntity.PLUNGE_TICKS / 2);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.getY() < startY.get() - 5.0, "plongeon : le joueur doit être entraîné vers le vide, y " + startY.get() + " → " + player.getY()
					+ ", tentacule " + grabber.get().mode());
			LOGGER.info("[mcextended-test] Plongeon OK : entraîné de {} à {}", String.format("%.1f", startY.get()), String.format("%.1f", player.getY()));
			player.getAbilities().mayfly = false;
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
			Vec3 c = spot();
			player.teleportTo(c.x, c.y, c.z);
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
		});
		context.waitTicks(40);
	}

	/** Sous la moitié de sa vie, deux tentacules de plus sortent du vide. */
	private void testPhase2(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setHealth(player.getMaxHealth());
			// Il vole : une crevasse peut s'ouvrir sous ses pieds.
			player.getAbilities().mayfly = true;
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			kraken.get().setHealth(240.0F);
		});
		context.waitTicks(80);
		context.takeScreenshot("mcextended_calamar_crevasses");
		server.runOnServer(mc -> {
			int count = kraken.get().tentacles().size();
			check(count == KrakenEntity.TENTACLES_PHASE_2, "phase 2 : 6 tentacules attendus, trouvé " + count);
			check(kraken.get().isCracked(), "phase 2 : l'île doit se fissurer");
			BlockPos floor = kraken.get().home();
			int holes = 0;
			for (int dx = -10; dx <= 10; dx++) {
				for (int dz = -10; dz <= 10; dz++) {
					if (dx * dx + dz * dz <= 81 && level(mc).getBlockState(floor.offset(dx, 0, dz)).isAir()) {
						holes++;
					}
				}
			}
			check(holes >= 15, "phase 2 : des crevasses doivent ouvrir le sol, trouvé " + holes + " trous");
			LOGGER.info("[mcextended-test] Phase 2 OK : 6 tentacules, {} trous dans le sol", holes);
			player(mc).getAbilities().mayfly = false;
			player(mc).getAbilities().flying = false;
			player(mc).onUpdateAbilities();
		});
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
			check(!k.isCracked(), "sommeil : l'île doit se refermer");
		});
		LOGGER.info("[mcextended-test] Sommeil OK");
	}

	/** Mort : il lâche beaucoup d'expérience au centre de l'île. */
	private void testDeath(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runOnServer(mc -> {
			Vec3 c = spot();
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
			// Une partie des orbes est déjà ramassée par le joueur, au centre de l'île.
			int orbs = level(mc).getEntitiesOfClass(ExperienceOrb.class, player(mc).getBoundingBox().inflate(10)).stream().mapToInt(ExperienceOrb::getValue).sum()
					+ player(mc).totalExperience;
			check(orbs >= 1500, "mort : beaucoup d'expérience attendue, trouvé " + orbs);
			List<ItemEntity> items = level(mc).getEntitiesOfClass(ItemEntity.class, player(mc).getBoundingBox().inflate(10));
			var enchantments = level(mc).registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			boolean book = items.stream().anyMatch(i -> i.getItem().is(Items.ENCHANTED_BOOK) && i.getItem().get(DataComponents.STORED_ENCHANTMENTS)
					.getLevel(enchantments.getOrThrow(ModEnchantments.INK_CLOUD)) == 1);
			check(book, "mort : le livre Nuage d'encre doit tomber");
			check(count(items, KrakenContent.TROPHY_ITEM) == 1, "mort : le trophée doit tomber");
			check(count(items, KrakenContent.VOID_ESSENCE) == KrakenRewards.VOID_ESSENCES, "mort : les essences du vide doivent tomber");
			check(count(items, MeteorContent.ASTERITE_UPGRADE_SMITHING_TEMPLATE) == 0 && count(items, MeteorContent.ASTERITE_FRAGMENT) == 0,
					"mort : pas d'astérite");
			check(count(items, Items.SHULKER_SHELL) >= 6 && count(items, Items.ENDER_PEARL) >= 8 && count(items, Items.DRAGON_BREATH) >= 3,
					"mort : carapaces, perles et souffle du dragon");
			LOGGER.info("[mcextended-test] Mort OK : {} points d'expérience", orbs);
			List<KrakenTentacleEntity> dying = level(mc).getEntitiesOfClass(KrakenTentacleEntity.class, player(mc).getBoundingBox().inflate(40));
			check(!dying.isEmpty() && dying.stream().allMatch(t -> t.mode() == KrakenTentacleEntity.Mode.DYING),
					"agonie : les tentacules doivent se tordre, trouvé " + dying.stream().map(KrakenTentacleEntity::mode).toList());
		});
		context.waitTicks(30);
		context.takeScreenshot("mcextended_calamar_agonie");
		server.runOnServer(mc -> check(!level(mc).getEntitiesOfClass(KrakenTentacleEntity.class, player(mc).getBoundingBox().inflate(40)).isEmpty(),
				"agonie : les tentacules doivent survivre au calamar le temps de tomber"));
		context.waitTicks(KrakenTentacleEntity.DYING_TICKS);
		server.runOnServer(mc -> check(level(mc).getEntitiesOfClass(KrakenTentacleEntity.class, player(mc).getBoundingBox().inflate(40)).isEmpty(),
				"agonie : les tentacules doivent finir dans le vide"));
		LOGGER.info("[mcextended-test] Agonie OK : tentacules tordus puis tombés dans le vide");
	}

	/** Nuage d'encre : sous 4 cœurs, les monstres proches sont aveuglés et perdent le joueur de vue ; recharge de 2 min. */
	private void testInkCloud(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<Zombie> zombie = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = level(mc);
			ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
			chest.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ModEnchantments.INK_CLOUD), 1);
			player.setItemSlot(EquipmentSlot.CHEST, chest);
			Vec3 c = spot();
			player.teleportTo(c.x, c.y, c.z);
			player.setHealth(12.0F);
			Zombie z = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
			z.snapTo(c.x + 3, c.y, c.z, 0.0F, 0.0F);
			level.addFreshEntity(z);
			z.setTarget(player);
			zombie.set(z);
			player.hurtServer(level, level.damageSources().generic(), 8.0F);
			check(player.getHealth() <= InkCloud.TRIGGER_HEALTH, "nuage d'encre : le joueur doit tomber sous 4 cœurs, vie " + player.getHealth());
		});
		context.waitTicks(20);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Zombie z = zombie.get();
			check(z.hasEffect(MobEffects.BLINDNESS), "nuage d'encre : le zombie doit être aveuglé");
			check(z.getTarget() == null && InkCloud.hasLost(z, player), "nuage d'encre : le zombie doit avoir perdu le joueur de vue");
			check(Cooldowns.INK_CLOUD.remaining(player) > 2 * 60 * 20 - 40, "nuage d'encre : recharge de 2 minutes attendue");
			z.discard();
			player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			player.setHealth(player.getMaxHealth());
		});
		LOGGER.info("[mcextended-test] Nuage d'encre OK : zombie aveuglé, joueur perdu de vue, recharge lancée");
	}

	/** Le trophée se pose, a son entité de bloc (pour être dessiné) et réagit à la redstone. */
	private void testTrophy(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<BlockPos> at = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			BlockPos pos = BlockPos.containing(spot()).offset(0, 0, 2);
			at.set(pos);
			level(mc).setBlockAndUpdate(pos, KrakenContent.TROPHY.defaultBlockState().setValue(TentacleTrophyBlock.FACING, Direction.WEST));
			check(level(mc).getBlockEntity(pos) instanceof TentacleTrophyBlockEntity, "trophée : il doit avoir son entité de bloc");
			float yaw = (float) (Mth.atan2(pos.getZ() + 0.5 - player.getZ(), pos.getX() + 0.5 - player.getX()) * Mth.RAD_TO_DEG) - 90.0F;
			player.teleportTo(level(mc), pos.getX() - 2.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), -90.0F, 20.0F, true);
		});
		context.waitTicks(10);
		context.takeScreenshot("mcextended_calamar_trophee");
		server.runOnServer(mc -> {
			BlockPos pos = at.get();
			level(mc).setBlockAndUpdate(pos.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());
		});
		context.waitTicks(2);
		server.runOnServer(mc -> check(level(mc).getBlockState(at.get()).getValue(TentacleTrophyBlock.POWERED), "trophée : la redstone doit l'agiter"));
		LOGGER.info("[mcextended-test] Trophée OK : posé, entité de bloc, réagit à la redstone");
	}

	private static int count(List<ItemEntity> items, net.minecraft.world.level.ItemLike item) {
		return items.stream().filter(i -> i.getItem().is(item.asItem())).mapToInt(i -> i.getItem().getCount()).sum();
	}

	/** Dans un vrai monde : l'île est générée dans l'End extérieur, et la première approchée reçoit le calamar. */
	private void testStructure(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(settings -> settings.setSeed("4242")).create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamemode creative @a");
			AtomicReference<BlockPos> floor = new AtomicReference<>();
			server.runOnServer(mc -> {
				ServerLevel end = mc.getLevel(Level.END);
				Holder<Structure> structure = end.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(KrakenContent.ISLAND);
				BlockPos from = new BlockPos(1500, 64, 0);
				var result = end.getChunkSource().getGenerator().findNearestMapStructure(end, HolderSet.direct(structure), from, 100, false);
				check(result != null, "structure : /locate doit trouver une île du calamar dans l'End");
				LOGGER.info("[mcextended-test] /locate : île trouvée en {} (à {} blocs du point de départ)", result.getFirst().toShortString(),
						(int) Math.sqrt(result.getFirst().distSqr(from.atY(0))));
				StructureStart start = end.getChunk(result.getFirst()).getStartForStructure(structure.value());
				check(start != null && start.isValid() && start.getPieces().getFirst() instanceof KrakenIslandPiece, "structure : l'île doit exister au point donné");
				BlockPos f = ((KrakenIslandPiece) start.getPieces().getFirst()).floorCenter();
				floor.set(f);
				player(mc).teleportTo(end, f.getX() + 0.5, f.getY() + 12, f.getZ() + 0.5, java.util.Set.of(), 0.0F, 0.0F, true);
			});
			context.waitTicks(20);
			world.getClientWorld().waitForChunksRender();
			for (int i = 0; i < 300 && !server.computeOnServer(mc -> !mc.getLevel(Level.END)
					.getEntitiesOfClass(KrakenEntity.class, new AABB(floor.get()).inflate(30)).isEmpty()); i++) {
				context.waitTick();
			}
			server.runOnServer(mc -> {
				ServerLevel end = mc.getLevel(Level.END);
				BlockPos f = floor.get();
				check(!end.getBlockState(f).isAir(), "structure : le sol de la plateforme doit être là, " + end.getBlockState(f));
				List<KrakenEntity> found = end.getEntitiesOfClass(KrakenEntity.class, new AABB(f).inflate(30));
				check(found.size() == 1, "structure : un calamar attendu sous l'île approchée, trouvé " + found.size());
				check(found.getFirst().home().equals(f), "structure : le calamar doit garder le centre de la plateforme");
				check(KrakenWorldData.get(mc).placed(), "structure : le monde doit retenir que le calamar est placé");
				LOGGER.info("[mcextended-test] Structure OK : île générée, sol en {}, calamar placé dessous", f.toShortString());
			});
		}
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

	/** Un endroit libre sur la plateforme, à côté du pilier central. */
	private Vec3 spot() {
		return kraken.get().center().add(2.5, 0.0, 0.0);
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
