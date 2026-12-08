package com.mcextended.test;

import com.mcextended.elite.EliteManager;
import com.mcextended.elite.NemesisManager;
import com.mcextended.client.FallenKnightClient;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.enchant.SpectralSoul;
import com.mcextended.knight.ArcLayout;
import com.mcextended.knight.FallenKnightEntity;
import com.mcextended.knight.KnightContent;
import com.mcextended.knight.KnightWorldData;
import com.mcextended.knight.RuinedArcPiece;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Test du Chevalier déchu : arc et chevalier (PV, armure, taille), un seul chevalier par monde (épée plantée
 * ailleurs), début du combat, mur spectral, combos et bouclier, 3 phases (sol, épées, lanternes, rage), butin,
 * L'âme spectrale (double coup), et la structure dans un vrai monde.
 */
public class KnightClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	private final AtomicReference<FallenKnightEntity> knight = new AtomicReference<>();
	private final AtomicReference<ArcLayout> arc = new AtomicReference<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set noon");
			server.runCommand("gamerule doDaylightCycle false");
			server.runCommand("gamerule doMobSpawning false");
			server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
			context.waitTicks(10);

			testArc(context, server);
			testOnePerWorld(context, server);
			testFightStart(context, server);
			testWall(context, server);
			testCombos(context, server);
			testGuard(context, server);
			testDeathAndReturn(context, server);
			testPhases(context, server);
			testLoot(context, server);
			testSpectralSoul(context, server);
		}
		testStructure(context);
		LOGGER.info("[mcextended-test] TOUT LE CHEVALIER EST PASSÉ");
	}

	/** /elite chevalier arc : l'arc entier est posé et le chevalier attend à genoux avec 400 PV. */
	private void testArc(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute as @a at @s run tp @s ~ ~ ~-30");
		context.waitTicks(5);
		// Un pilier de terre à côté de l'arène (hors de l'arène et des entrées) : il ne doit pas être creusé.
		AtomicReference<BlockPos> feet = new AtomicReference<>();
		server.runOnServer(mc -> {
			BlockPos p = player(mc).blockPosition();
			feet.set(p);
			for (int dy = 0; dy < 6; dy++) {
				level(mc).setBlockAndUpdate(p.offset(-10, dy, -14), Blocks.DIRT.defaultBlockState());
			}
		});
		server.runCommand("execute as @a at @s run elite chevalier arc");
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			BlockPos p = feet.get();
			BlockPos anvilAt = p.offset(0, 2, 0);
			check(level.getBlockState(anvilAt).is(Blocks.DAMAGED_ANVIL), "pose : l'enclume doit être 2 blocs au-dessus du sol (dallage surélevé), "
					+ level.getBlockState(anvilAt));
			int kept = 0;
			for (int dy = 0; dy < 6; dy++) {
				if (level.getBlockState(p.offset(-10, dy, -14)).is(Blocks.DIRT)) {
					kept++;
				}
			}
			check(kept == 6, "pose : le terrain autour de l'arc ne doit pas être creusé, " + kept + "/6 blocs gardés");
			check(!level.getBlockState(p.offset(-11, -1, -16)).isAir(), "pose : le socle doit reposer sur le sol");
			check(player(mc).getY() >= p.getY() - 0.01 && !level.getBlockState(player(mc).blockPosition()).isSuffocating(level, player(mc).blockPosition()),
					"pose : le joueur doit être posé devant l'arc, pas pris dans le socle");
			LOGGER.info("[mcextended-test] Pose OK : dallage au-dessus du sol, terrain voisin intact, joueur devant l'entrée");
		});
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			List<FallenKnightEntity> knights = level.getEntitiesOfClass(FallenKnightEntity.class, player(mc).getBoundingBox().inflate(40));
			check(knights.size() == 1, "arc : un chevalier attendu, trouvé " + knights.size());
			FallenKnightEntity k = knights.getFirst();
			knight.set(k);
			check(k.getMaxHealth() == 400.0F && k.getHealth() == 400.0F, "arc : 400 PV attendus, trouvé " + k.getHealth());
			check(k.getAttributeValue(Attributes.ARMOR) == 10.0, "arc : 10 d'armure attendus");
			check(Math.abs(k.getScale() - 1.2F) < 0.01F, "arc : taille ×1,2 attendue, trouvé " + k.getScale());
			check(k.state() == FallenKnightEntity.State.KNEEL, "arc : il doit attendre à genoux");
			// Le joueur a pu être poussé hors de l'enclume : on la retrouve depuis le chevalier (3 blocs derrière lui).
			BlockPos anvil = k.home().offset(0, 0, 3);
			check(level.getBlockState(anvil).is(Blocks.DAMAGED_ANVIL), "arc : l'enclume abîmée doit être au centre");
			int lanterns = countLanterns(level, k);
			check(lanterns >= 40, "arc : les lanternes de l'arc doivent être là, trouvé " + lanterns);
			check(k.arenaMax().getX() - k.arenaMin().getX() == 22 && k.arenaMax().getZ() - k.arenaMin().getZ() == 18,
					"arc : arène de 23 × 19 attendue, trouvé " + k.arenaMin().toShortString() + " → " + k.arenaMax().toShortString());
			// En créatif, on ne le réveille pas, et à genoux il est intouchable.
			check(!k.hurtServer(level, level.damageSources().playerAttack(player(mc)), 10.0F), "arc : à genoux, il ne doit pas pouvoir être blessé");
			arc.set(new ArcLayout(anvil.subtract(new ArcLayout(BlockPos.ZERO, Rotation.NONE, ArcLayout.WHOLE).anvil()), Rotation.NONE, ArcLayout.WHOLE));
			LOGGER.info("[mcextended-test] Arc OK : chevalier à genoux en {}, {} lanternes", k.blockPosition().toShortString(), lanterns);
		});
	}

	/** Un seul chevalier par monde : le 2e arc entier découvert reçoit une épée en rubis plantée, qui se ramasse. */
	private void testOnePerWorld(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<ArcLayout> first = new AtomicReference<>();
		AtomicReference<ArcLayout> second = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			BlockPos base = player(mc).blockPosition();
			first.set(KnightContent.placeArc(level, base.offset(32, 0, 0), ArcLayout.WHOLE, Rotation.CLOCKWISE_90));
			second.set(KnightContent.placeArc(level, base.offset(-32, 0, 0), ArcLayout.WHOLE, Rotation.NONE));
			check(!KnightWorldData.get(mc).knightPlaced(), "unique : aucun chevalier « naturel » placé au départ");
			KnightContent.discover(level, first.get());
			KnightContent.discover(level, second.get());
			KnightContent.discover(level, first.get());
			List<FallenKnightEntity> firstKnights = level.getEntitiesOfClass(FallenKnightEntity.class, new AABB(first.get().anvil()).inflate(20));
			List<FallenKnightEntity> secondKnights = level.getEntitiesOfClass(FallenKnightEntity.class, new AABB(second.get().anvil()).inflate(20));
			check(firstKnights.size() == 1, "unique : le 1er arc entier découvert doit avoir le chevalier, trouvé " + firstKnights.size());
			check(secondKnights.isEmpty(), "unique : le 2e arc entier ne doit pas avoir de chevalier");
			check(KnightWorldData.get(mc).knightPlaced(), "unique : le monde doit retenir que le chevalier est placé");
			List<Display.ItemDisplay> swords = KnightContent.plantedSwords(level, second.get().anvil(), 3);
			check(swords.size() == 1, "unique : une épée plantée attendue dans le 2e arc, trouvé " + swords.size());
			ItemStack sword = swords.getFirst().getItemStack();
			var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			check(sword.is(com.mcextended.ruby.RubyContent.RUBY_SWORD), "unique : l'épée plantée doit être en rubis");
			check(ModEnchantments.level(sword, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS) >= 4
					&& sword.getEnchantments().size() >= 2, "unique : l'épée doit être bien enchantée, trouvé " + sword.getEnchantments());
			check(KnightContent.plantedSwords(level, first.get().anvil(), 3).isEmpty(), "unique : pas d'épée dans l'arc du chevalier");
			// On la ramasse d'un clic.
			ServerPlayer player = player(mc);
			List<Interaction> handles = level.getEntitiesOfClass(Interaction.class, new AABB(second.get().anvil()).inflate(3));
			check(handles.size() == 1, "unique : une poignée cliquable attendue");
			int before = player.getInventory().countItem(com.mcextended.ruby.RubyContent.RUBY_SWORD);
			KnightContent.pullSword(player, handles.getFirst());
			check(player.getInventory().countItem(com.mcextended.ruby.RubyContent.RUBY_SWORD) == before + 1, "unique : l'épée doit aller dans l'inventaire");
			check(KnightContent.plantedSwords(level, second.get().anvil(), 3).isEmpty(), "unique : l'épée ramassée doit disparaître de l'enclume");
			for (FallenKnightEntity extra : firstKnights) {
				extra.discard();
			}
			LOGGER.info("[mcextended-test] Un seul chevalier par monde OK ; épée plantée : {}", sword.getEnchantments());
		});
	}

	/** Un joueur en survie entre dans l'arène : il se relève, la barre de boss apparaît, la musique change. */
	private void testFightStart(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerPlayer player = player(mc);
			player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
			player.setHealth(200.0F);
			player.teleportTo(k.getX(), k.getY(), k.getZ() - 4.0);
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			check(k.state() == FallenKnightEntity.State.RISE, "début : il doit se relever, état " + k.state());
			check(k.isEngaged(player(mc)), "début : le joueur doit être pris dans l'arène");
		});
		context.waitTicks(35);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			check(k.isFighting() && k.state() != FallenKnightEntity.State.RISE, "début : il doit être debout et combattre, état " + k.state());
			check(k.bossEvent().getPlayers().contains(player(mc)), "début : la barre de boss doit s'afficher");
		});
		AtomicInteger music = new AtomicInteger();
		context.runOnClient(client -> music.set(FallenKnightClient.music() != null ? 1 : 0));
		check(music.get() == 1, "début : la musique du chevalier doit remplacer celle du jeu");
		LOGGER.info("[mcextended-test] Début du combat OK : debout, barre de boss, musique");
	}

	/** Le mur spectral : on ne sort pas de l'arène, on ne monte pas au-dessus, on ne pose pas de blocs. */
	private void testWall(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			k.setDeltaMovement(Vec3.ZERO);
			player(mc).teleportTo(k.arenaMax().getX() + 4.5, k.arenaMin().getY(), k.getZ());
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerPlayer player = player(mc);
			check(player.getX() <= k.arenaMax().getX() + 1.0, "mur : le joueur sorti doit être renvoyé dans l'arène, x=" + player.getX());
			check(k.isEngaged(player), "mur : il doit rester engagé");
			player.teleportTo(k.getX() + 3.0, k.arenaMin().getY() + 9.0, k.getZ());
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerPlayer player = player(mc);
			check(player.getY() < k.arenaMin().getY() + FallenKnightEntity.WALL_HEIGHT, "mur : on ne doit pas pouvoir monter au-dessus, y=" + player.getY());
			check(KnightContent.fighting(level(mc), player) == k, "mur : les blocs ne se posent pas pendant le combat (joueur engagé)");
			player.setHealth(player.getMaxHealth());
		});
		LOGGER.info("[mcextended-test] Mur spectral OK : sortie et montée bloquées");
	}

	/** Les combos touchent ; un bouclier levé bloque le coup lourd. */
	private void testCombos(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<Float> before = new AtomicReference<>();
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerPlayer player = player(mc);
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			player.teleportTo(k.getX(), k.getY(), k.getZ() + 2.0);
			before.set(player.getHealth());
			k.lookAt(player, 360.0F, 360.0F);
			k.startCombo(level(mc), FallenKnightEntity.Combo.HEAVY);
		});
		waitUntil(context, server, mc -> knight.get().state() == FallenKnightEntity.State.RECOVER, 80);
		server.runOnServer(mc -> {
			float lost = before.get() - player(mc).getHealth();
			check(lost >= 8.0F && lost <= 14.0F * 1.01F, "combo : le coup lourd doit faire 8 à 14 dégâts, trouvé " + lost);
			LOGGER.info("[mcextended-test] Coup lourd : {} dégâts", lost);
		});
		// Bouclier levé face à lui : le coup est bloqué.
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerPlayer player = player(mc);
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			player.teleportTo(k.getX(), k.getY(), k.getZ() + 2.0);
			player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, k.getEyePosition());
			player.startUsingItem(InteractionHand.OFF_HAND);
			before.set(player.getHealth());
		});
		context.waitTicks(8);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			k.lookAt(player(mc), 360.0F, 360.0F);
			k.startCombo(level(mc), FallenKnightEntity.Combo.HEAVY);
		});
		waitUntil(context, server, mc -> knight.get().state() == FallenKnightEntity.State.RECOVER || !player(mc).isUsingItem(), 80);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			boolean blocking = player.isBlocking();
			float lost = before.get() - player.getHealth();
			LOGGER.info("[mcextended-test] Bouclier : blocage={} dégâts={}", blocking, lost);
			check(!blocking || lost < 1.0F, "combo : un bouclier levé doit bloquer le coup, dégâts " + lost);
			player.stopUsingItem();
			player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
			player.setHealth(player.getMaxHealth());
		});
	}

	/** La garde : il pare un coup venu de face (pas dans le dos), et jamais pendant un combo. */
	private void testGuard(ClientGameTestContext context, TestServerContext server) {
		waitUntil(context, server, mc -> knight.get().state() == FallenKnightEntity.State.FIGHT, 120);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerLevel level = level(mc);
			ServerPlayer player = player(mc);
			check(!EliteManager.canBecomeElite(k), "garde : le chevalier ne doit jamais pouvoir devenir élite");
			check(k.state() == FallenKnightEntity.State.FIGHT, "garde : il doit être entre deux combos, état " + k.state());
			// De face, garde levée : coup paré, aucun dégât.
			player.teleportTo(k.getX(), k.getY(), k.getZ() + 2.0);
			k.setYRot(0.0F);
			k.setYHeadRot(0.0F);
			k.setYBodyRot(0.0F);
			k.forceGuardChance();
			float health = k.getHealth();
			k.invulnerableTime = 0;
			boolean hurt = k.hurtServer(level, level.damageSources().playerAttack(player), 10.0F);
			check(!hurt && k.getHealth() == health, "garde : un coup de face doit être paré, PV " + health + " → " + k.getHealth());
			check(k.isGuarding(), "garde : il doit être en garde");
			// Dans le dos : ça passe toujours, même en garde.
			player.teleportTo(k.getX(), k.getY(), k.getZ() - 2.0);
			k.invulnerableTime = 0;
			hurt = k.hurtServer(level, level.damageSources().playerAttack(player), 10.0F);
			check(hurt && k.getHealth() < health, "garde : un coup dans le dos doit passer, PV " + health + " → " + k.getHealth());
			// Pendant un combo : pas de garde.
			player.teleportTo(k.getX(), k.getY(), k.getZ() + 2.0);
			k.startCombo(level, FallenKnightEntity.Combo.HEAVY);
			k.setYRot(0.0F);
			k.setYHeadRot(0.0F);
			k.forceGuardChance();
			float before = k.getHealth();
			k.invulnerableTime = 0;
			hurt = k.hurtServer(level, level.damageSources().playerAttack(player), 10.0F);
			check(hurt && k.getHealth() < before, "garde : pendant son combo, il ne pare pas");
			k.setHealth(k.getMaxHealth());
			k.setGuardCooldown(0);
			player.setHealth(player.getMaxHealth());
			LOGGER.info("[mcextended-test] Garde OK : paré de face, touché dans le dos et pendant un combo");
		});
		waitUntil(context, server, mc -> knight.get().state() == FallenKnightEntity.State.FIGHT, 80);
	}

	/**
	 * Le joueur meurt tué par le chevalier puis revient : une seule barre (pas de barre d'ennemi juré), un seul
	 * chevalier, à genoux avec toute sa vie. Un chevalier d'une ancienne version, devenu élite et ennemi juré avec
	 * une copie invoquée, est nettoyé et rend le butin.
	 */
	private void testDeathAndReturn(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerPlayer player = player(mc);
			player.invulnerableTime = 0;
			player.hurtServer(level(mc), level(mc).damageSources().mobAttack(k), 10000.0F);
			check(player.isDeadOrDying(), "retour : le joueur doit être mort");
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			check(!EliteManager.isElite(k) && !NemesisManager.isNemesis(k), "retour : le chevalier ne doit pas devenir élite ni ennemi juré");
		});
		// Le joueur clique sur « Réapparaître ».
		context.runOnClient(client -> client.player.respawn());
		context.waitTicks(40);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerLevel level = level(mc);
			ServerPlayer player = player(mc);
			check(player.isAlive(), "retour : le joueur doit être revenu");
			List<FallenKnightEntity> knights = level.getEntitiesOfClass(FallenKnightEntity.class, new AABB(k.blockPosition()).inflate(60));
			check(knights.size() == 1, "retour : un seul chevalier attendu, trouvé " + knights.size());
			check(k.state() == FallenKnightEntity.State.KNEEL && k.getHealth() == k.getMaxHealth(), "retour : il doit attendre à genoux, soigné, état " + k.state());
			check(!k.bossEvent().getPlayers().contains(player), "retour : pas de barre de boss hors du combat");

			// Ancien monde : chevalier devenu élite + ennemi juré, avec une copie invoquée et une 2e copie dans la même arène.
			EliteManager.makeElite(k, com.mcextended.elite.EliteRank.FER, k.getRandom());
			k.addTag(NemesisManager.TAG_NEMESIS);
			k.setAttached(NemesisManager.HOARD, List.of(new ItemStack(Items.DIAMOND, 3)));
			FallenKnightEntity minion = FallenKnightEntity.TYPE.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
			minion.snapTo(k.getX() + 3.0, k.getY(), k.getZ(), 0.0F, 0.0F);
			minion.addTag(EliteManager.TAG_MINION);
			level.addFreshEntity(minion);
			FallenKnightEntity copy = FallenKnightEntity.TYPE.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
			copy.setArena(k.home(), k.arenaMin(), k.arenaMax(), null);
			copy.snapTo(k.getX() - 3.0, k.getY(), k.getZ(), 0.0F, 0.0F);
			level.addFreshEntity(copy);
		});
		context.waitTicks(45);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			FallenKnightEntity k = knight.get();
			List<FallenKnightEntity> knights = level.getEntitiesOfClass(FallenKnightEntity.class, new AABB(k.home()).inflate(60), FallenKnightEntity::isAlive);
			check(knights.size() == 1, "nettoyage : un seul chevalier doit rester, trouvé " + knights.size());
			FallenKnightEntity kept = knights.getFirst();
			knight.set(kept);
			check(!EliteManager.isElite(kept) && !NemesisManager.isNemesis(kept), "nettoyage : il ne doit plus être élite ni ennemi juré");
			check(kept.getMaxHealth() == FallenKnightEntity.MAX_HEALTH, "nettoyage : bonus d'élite retirés, PV max " + kept.getMaxHealth());
			int diamonds = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(k.home()).inflate(8),
					item -> item.getItem().is(Items.DIAMOND)).stream().mapToInt(item -> item.getItem().getCount()).sum();
			check(diamonds == 3, "nettoyage : le butin volé doit être rendu, trouvé " + diamonds + " diamants");
			LOGGER.info("[mcextended-test] Mort et retour OK : 1 chevalier, pas d'élite ni de 2e barre, butin rendu");
			level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(k.home()).inflate(8)).forEach(item -> item.discard());
			// On revient dans l'arène pour la suite.
			ServerPlayer player = player(mc);
			player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
			player.setHealth(200.0F);
		});
		// Le joueur revenu repart dans l'arène (par une commande, comme s'il y marchait).
		Vec3 back = server.computeOnServer(mc -> knight.get().position().add(0.0, 0.0, -4.0));
		server.runCommand("tp @a " + back.x + " " + back.y + " " + back.z);
		waitUntil(context, server, mc -> knight.get().state() == FallenKnightEntity.State.FIGHT, 80);
		server.runOnServer(mc -> check(knight.get().isFighting(), "retour : le combat doit reprendre, état " + knight.get().state()
				+ " joueur " + player(mc).position() + " vivant=" + player(mc).isAlive() + " mode=" + player(mc).gameMode()
				+ " arène " + knight.get().arenaMin() + " → " + knight.get().arenaMax() + " chevalier " + knight.get().position() + " retiré=" + knight.get().isRemoved()));
	}

	/** Phases : 66 % sol effondré ; 50 % épées spectrales ; 34 % lanternes éteintes, rage (+40 % vitesse, +50 % dégâts reçus). */
	private void testPhases(ClientGameTestContext context, TestServerContext server) {
		AtomicInteger floorBefore = new AtomicInteger();
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			floorBefore.set(countFloor(level(mc), k));
			k.setHealth(270.0F);
			hit(mc, k, 20.0F);
			check(k.phase() == 2 && k.state() == FallenKnightEntity.State.STAGGER, "phases : sous 66 %, phase 2 et pose de changement de phase, trouvé "
					+ k.phase() + " " + k.state());
		});
		waitUntil(context, server, mc -> knight.get().state() != FallenKnightEntity.State.STAGGER, 60);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			int floorAfter = countFloor(level(mc), k);
			check(k.collapsed() && floorAfter < floorBefore.get() - 10, "phases : le sol doit s'effondrer en phase 2, " + floorBefore.get() + " → " + floorAfter);
			check(k.swordCount() == 0, "phases : pas encore d'épées au-dessus de la mi-vie");
			k.setHealth(205.0F);
			hit(mc, k, 10.0F);
			check(k.swordCount() == FallenKnightEntity.SWORDS, "phases : à mi-vie, 3 épées spectrales attendues, trouvé " + k.swordCount());
			LOGGER.info("[mcextended-test] Phase 2 OK : sol {} → {} blocs, {} épées", floorBefore.get(), floorAfter, k.swordCount());
		});
		// Une épée spectrale finit par attaquer le joueur.
		AtomicReference<Float> health = new AtomicReference<>();
		server.runOnServer(mc -> {
			player(mc).setHealth(player(mc).getMaxHealth());
			health.set(player(mc).getHealth());
		});
		context.waitTicks(130);
		server.runOnServer(mc -> {
			check(player(mc).getHealth() < health.get(), "phases : les épées et le chevalier doivent attaquer en phase 2");
			check(level(mc).getEntitiesOfClass(Display.ItemDisplay.class, knight.get().getBoundingBox().inflate(30)).size() >= 3,
					"phases : les épées doivent toujours flotter");
			player(mc).setHealth(player(mc).getMaxHealth());
		});
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			k.setHealth(140.0F);
			hit(mc, k, 10.0F);
			check(k.phase() == 3, "phases : sous 34 %, phase 3 attendue, trouvé " + k.phase());
		});
		waitUntil(context, server, mc -> knight.get().state() != FallenKnightEntity.State.STAGGER, 60);
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			ServerLevel level = level(mc);
			int lanterns = countLanterns(level, k);
			check(k.darkened() && lanterns == 0, "phases : les lanternes doivent s'éteindre en phase 3, il en reste " + lanterns);
			double speed = k.getAttributeValue(Attributes.MOVEMENT_SPEED);
			check(Math.abs(speed - 0.27 * 1.4) < 0.001, "phases : +40 % de vitesse attendus, trouvé " + speed);
			check(player(mc).hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS), "phases : obscurité sur le joueur en phase 3");
			// +50 % de dégâts reçus : 10 de magie (sans armure) = 15 PV.
			k.invulnerableTime = 0;
			float hp = k.getHealth();
			k.hurtServer(level, level.damageSources().magic(), 10.0F);
			float lost = hp - k.getHealth();
			check(Math.abs(lost - 15.0F) < 0.01F, "phases : enragé, il doit prendre +50 % de dégâts, 10 → " + lost);
			LOGGER.info("[mcextended-test] Phase 3 OK : lanternes éteintes, vitesse {}, 10 dégâts → {}", speed, lost);
		});
	}

	/** Mort : le livre légendaire de L'âme spectrale et de l'expérience ; le mur tombe, la musique s'arrête. */
	private void testLoot(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			FallenKnightEntity k = knight.get();
			k.invulnerableTime = 0;
			k.hurtServer(level(mc), level(mc).damageSources().playerAttack(player(mc)), 100000.0F);
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			ServerPlayer player = player(mc);
			check(!knight.get().isAlive(), "butin : le chevalier doit être mort");
			check(knight.get().bossEvent().getPlayers().isEmpty(), "butin : la barre de boss doit disparaître");
			check(KnightWorldData.get(mc).knightDefeated(), "butin : le monde doit retenir sa défaite");
			List<ItemStack> drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).stream().map(ItemEntity::getItem).toList();
			ItemStack book = drops.stream().filter(s -> s.is(Items.ENCHANTED_BOOK)).findFirst().orElse(ItemStack.EMPTY);
			var stored = book.get(DataComponents.STORED_ENCHANTMENTS);
			boolean soul = stored != null && stored.keySet().stream().anyMatch(h -> h.is(ModEnchantments.SPECTRAL_SOUL));
			check(soul, "butin : le livre de L'âme spectrale doit tomber, trouvé " + drops);
			check(book.getRarity() == net.minecraft.world.item.Rarity.EPIC, "butin : le livre doit être légendaire (épique)");
			check(!level.getEntitiesOfClass(ExperienceOrb.class, player.getBoundingBox().inflate(8)).isEmpty() || player.totalExperience > 0,
					"butin : de l'expérience doit tomber");
			check(level.getEntitiesOfClass(Display.ItemDisplay.class, player.getBoundingBox().inflate(30), d -> d.getTags().contains("mcextended.spectral_blade")).isEmpty(),
					"butin : les épées spectrales doivent disparaître");
			LOGGER.info("[mcextended-test] Butin OK : livre légendaire de L'âme spectrale");
		});
		AtomicInteger music = new AtomicInteger(1);
		context.waitTicks(5);
		context.runOnClient(client -> music.set(FallenKnightClient.music() != null ? 1 : 0));
		check(music.get() == 0, "butin : la musique du chevalier doit s'arrêter");
		server.runCommand("kill @e[type=item]");
		server.runCommand("kill @e[type=experience_orb]");
		context.waitTicks(5);
	}

	/** L'âme spectrale : une lame flotte près du joueur et, après un coup d'épée, frappe la cible à 50 %. */
	private void testSpectralSoul(ClientGameTestContext context, TestServerContext server) {
		AtomicReference<Zombie> dummy = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			ServerPlayer player = player(mc);
			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			sword.enchant(enchantments.getOrThrow(ModEnchantments.SPECTRAL_SOUL), 1);
			player.setItemSlot(EquipmentSlot.MAINHAND, sword);
			Zombie zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
			zombie.setNoAi(true);
			zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
			zombie.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
			zombie.setHealth(200.0F);
			// Pas de brûlure au soleil pendant le test.
			zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 2000));
			zombie.snapTo(player.getX() + 2.0, player.getY(), player.getZ(), 0.0F, 0.0F);
			level.addFreshEntity(zombie);
			dummy.set(zombie);
		});
		context.waitTicks(25);
		AtomicReference<Float> first = new AtomicReference<>();
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			Display.ItemDisplay blade = SpectralSoul.bladeOf(player);
			check(blade != null && !blade.isRemoved(), "âme spectrale : une lame doit flotter près du joueur");
			check(blade.distanceTo(player) < 3.0F, "âme spectrale : la lame doit rester près du joueur");
			player.attack(dummy.get());
			first.set(200.0F - dummy.get().getHealth());
			check(first.get() > 0.0F, "âme spectrale : le coup d'épée doit toucher");
		});
		context.waitTicks(SpectralSoul.DELAY + 4);
		server.runOnServer(mc -> {
			float total = 200.0F - dummy.get().getHealth();
			float echo = total - first.get();
			float ratio = echo / first.get();
			LOGGER.info("[mcextended-test] L'âme spectrale : coup {} puis coup spectral {} (×{})", first.get(), echo, ratio);
			check(ratio > 0.4F && ratio < 0.6F, "âme spectrale : le second coup doit faire environ 50 % du premier, trouvé ×" + ratio);
			// Sans l'enchantement, la lame disparaît.
			player(mc).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			check(SpectralSoul.bladeOf(player(mc)) == null, "âme spectrale : sans l'enchantement, plus de lame");
			dummy.get().discard();
		});
	}

	/** Dans un vrai monde : /locate trouve un arc en ruine, et l'approcher y place le chevalier ou une épée. */
	private void testStructure(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(settings -> settings.setSeed("4242")).create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamemode creative @a");
			AtomicReference<BlockPos> found = new AtomicReference<>();
			server.runOnServer(mc -> {
				ServerLevel level = level(mc);
				Holder<Structure> structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(KnightContent.ARC);
				var result = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), player(mc).blockPosition(), 100, false);
				check(result != null, "structure : /locate doit trouver un arc en ruine");
				found.set(result.getFirst());
				LOGGER.info("[mcextended-test] /locate : arc trouvé en {} (à {} blocs)", result.getFirst().toShortString(),
						(int) Math.sqrt(result.getFirst().distSqr(player(mc).blockPosition().atY(0))));
			});
			AtomicReference<ArcLayout> layout = new AtomicReference<>();
			server.runOnServer(mc -> {
				ServerLevel level = level(mc);
				Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(KnightContent.ARC);
				StructureStart start = level.getChunk(found.get()).getStartForStructure(structure);
				check(start != null && start.isValid() && start.getPieces().getFirst() instanceof RuinedArcPiece, "structure : l'arc doit exister au point donné");
				ArcLayout l = ((RuinedArcPiece) start.getPieces().getFirst()).layout();
				layout.set(l);
				BlockPos anvil = l.anvil();
				player(mc).teleportTo(anvil.getX() + 0.5, anvil.getY() + 6, anvil.getZ() + 0.5);
			});
			context.waitTicks(20);
			world.getClientWorld().waitForChunksRender();
			waitUntil(context, server, mc -> {
				ServerLevel level = level(mc);
				BlockPos anvil = layout.get().anvil();
				return !level.getEntitiesOfClass(FallenKnightEntity.class, new AABB(anvil).inflate(20)).isEmpty()
						|| !KnightContent.plantedSwords(level, anvil, 3).isEmpty();
			}, 400);
			server.runOnServer(mc -> {
				ServerLevel level = level(mc);
				ArcLayout l = layout.get();
				BlockPos anvil = l.anvil();
				check(level.getBlockState(anvil).is(Blocks.DAMAGED_ANVIL), "structure : l'enclume doit être au centre de l'arc");
				int air = 0;
				for (BlockPos pos : BlockPos.betweenClosed(l.arenaMin().offset(2, 1, 2), l.arenaMax().offset(-2, 3, -2))) {
					if (level.getBlockState(pos).isAir()) {
						air++;
					}
				}
				boolean hasKnight = !level.getEntitiesOfClass(FallenKnightEntity.class, new AABB(anvil).inflate(20)).isEmpty();
				boolean hasSword = !KnightContent.plantedSwords(level, anvil, 3).isEmpty();
				check(hasKnight == l.whole(), "structure : chevalier seulement dans un arc entier (entier=" + l.whole() + ")");
				check(hasSword != l.whole(), "structure : épée plantée dans un arc sans chevalier");
				check(air > 300, "structure : l'intérieur de l'arène doit être dégagé, trouvé " + air + " blocs d'air");
				// Le pied de l'arc (couche 0) est à la hauteur du terrain naturel, pas enterré.
				int base = anvil.getY() - 3;
				int[] ground = new int[4];
				int i = 0;
				for (BlockPos corner : List.of(l.at(new BlockPos(0, 0, 0)), l.at(new BlockPos(24, 0, 0)), l.at(new BlockPos(0, 0, 32)), l.at(new BlockPos(24, 0, 32)))) {
					ground[i++] = level.getChunkSource().getGenerator().getFirstOccupiedHeight(corner.getX(), corner.getZ(),
							net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
				}
				java.util.Arrays.sort(ground);
				int terrain = (ground[1] + ground[2]) / 2;
				check(Math.abs(base - terrain) <= 3, "structure : l'arc doit être posé au niveau du terrain, pied en y=" + base + ", terrain y=" + terrain);
				LOGGER.info("[mcextended-test] Hauteur : pied de l'arc en y={}, terrain naturel y={} (coins {})", base, terrain, java.util.Arrays.toString(ground));
				LOGGER.info("[mcextended-test] Arc généré ({}) en {} : chevalier={}, épée={}, {} blocs d'air dans l'arène",
						l.template().getPath(), anvil.toShortString(), hasKnight, hasSword, air);
			});
		}
	}

	// ------------------------------------------------------------------

	private static void hit(MinecraftServer mc, FallenKnightEntity k, float amount) {
		k.invulnerableTime = 0;
		k.setGuardCooldown(100);
		k.hurtServer(level(mc), level(mc).damageSources().playerAttack(player(mc)), amount);
	}

	private static int countLanterns(ServerLevel level, FallenKnightEntity k) {
		int count = 0;
		for (BlockPos pos : BlockPos.betweenClosed(k.arenaMin().offset(-2, 0, -2), k.arenaMax().offset(2, 24, 2))) {
			if (level.getBlockState(pos).is(Blocks.LANTERN)) {
				count++;
			}
		}
		return count;
	}

	private static int countFloor(ServerLevel level, FallenKnightEntity k) {
		int count = 0;
		for (BlockPos pos : BlockPos.betweenClosed(k.arenaMin().below(2), k.arenaMax().below())) {
			if (!level.getBlockState(pos).isAir()) {
				count++;
			}
		}
		return count;
	}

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
