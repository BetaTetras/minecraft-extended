package com.mcextended.test;

import com.mcextended.challenge.ChallengeBell;
import com.mcextended.challenge.ChallengeBellItem;
import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import com.mcextended.event.ChallengeEvent;
import com.mcextended.event.ChallengeKind;
import com.mcextended.event.EventManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de la cloche de défi : vagues, cloche posée au centre, butin des monstres, zone, mort, retour dans le monde. */
public class ChallengeClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set noon");
			context.waitTicks(10);
			// Comme en survie (objets consommés), mais on garde l'invulnérabilité.
			server.runOnServer(mc -> player(mc).getAbilities().instabuild = false);

			testPeaceful(context, server);
			testCashOut(context, server);
			testWrongWorld(context, server);
			testAllWaves(context, server, ChallengeKind.OVERWORLD, new int[] {8, 12, 15, 18, 20}, new int[] {0, 1, 2, 3, 3}, EliteRank.DIAMANT);
			testAllWaves(context, server, ChallengeKind.NETHER, new int[] {10, 12, 15, 18, 20}, new int[] {1, 2, 2, 3, 3}, EliteRank.NETHERITE);
			testAllWaves(context, server, ChallengeKind.END, new int[] {10, 12, 15, 18, 20}, new int[] {1, 2, 2, 3, 3}, EliteRank.NETHERITE);
			testStray(context, server);
			testFlee(context, server);
			testDeath(context, server);
		}
		testServerStop(context);
		LOGGER.info("[mcextended-test] CLOCHE DE DÉFI : TOUT EST PASSÉ");
	}

	/** En Paisible, le défi ne démarre pas et la cloche reste dans la main. */
	private void testPeaceful(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("difficulty peaceful");
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.OVERWORLD));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
			check(challenge(mc) == null, "le défi ne doit pas démarrer en Paisible");
			check(player(mc).getMainHandItem().is(ChallengeBell.OVERWORLD), "un défi qui ne démarre pas ne doit pas consommer la cloche");
		});
		server.runCommand("difficulty normal");
		context.waitTicks(5);
	}

	/**
	 * La cloche quitte la main et flotte au centre ; le butin des monstres va dans le butin du défi ; clic droit sur la
	 * cloche pendant la pause = départ avec tout. Les clics passent par le vrai client.
	 */
	private void testCashOut(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.OVERWORLD));
			player(mc).getCooldowns().removeCooldown(player(mc).getCooldowns().getCooldownGroup(player(mc).getMainHandItem()));
		});
		context.waitTicks(5);
		context.runOnClient(client -> client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND));
		context.waitTicks(15);
		float[] yaw = new float[1];
		server.runOnServer(mc -> {
			ChallengeEvent challenge = challenge(mc);
			check(challenge != null, "la cloche aurait dû lancer le défi");
			check(challenge.wave() == 1 && challenge.eventMobs().size() == 8, "vague 1 : 8 monstres attendus, " + challenge.eventMobs().size() + " trouvés");
			check(!hasBell(mc), "la cloche aurait dû quitter l'inventaire");
			check(challenge.bellDisplay().isAlive() && challenge.bellDisplay() instanceof Display.ItemDisplay shown && shown.getItemStack().is(ChallengeBell.OVERWORLD),
					"la cloche aurait dû apparaître au centre");
			yaw[0] = challenge.bellDisplay().getYRot();
		});
		check(!context.computeOnClient(client -> client.player.getInventory().contains(s -> s.is(ChallengeBell.OVERWORLD))), "le client voit encore la cloche dans l'inventaire");
		clickBell(context);
		server.runOnServer(mc -> {
			ChallengeEvent challenge = challenge(mc);
			check(challenge != null, "on ne doit pas pouvoir s'arrêter pendant une vague");
			check(challenge.bellDisplay().getYRot() != yaw[0], "la cloche aurait dû tourner");
			// Un objet du joueur au sol, à côté d'un monstre qui meurt avec un diamant sur lui.
			Mob carrier = challenge.eventMobs().getFirst();
			carrier.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND));
			carrier.setGuaranteedDrop(EquipmentSlot.OFFHAND);
			ItemEntity mine = new ItemEntity(level(mc), carrier.getX(), carrier.getY(), carrier.getZ(), new ItemStack(Items.EMERALD));
			mine.setNeverPickUp();
			level(mc).addFreshEntity(mine);
			challenge.eventMobs().forEach(m -> kill(mc, m));
			check(challenge.mobLoot().stream().anyMatch(s -> s.is(Items.DIAMOND)), "le diamant du monstre aurait dû aller dans le butin du défi");
			check(challenge.mobLoot().stream().noneMatch(s -> s.is(Items.EMERALD)) && mine.isAlive(), "l'objet du joueur ne doit pas être pris");
			List<ItemEntity> ground = level(mc).getEntitiesOfClass(ItemEntity.class, player(mc).getBoundingBox().inflate(48), e -> e != mine && e.getItem().is(Items.DIAMOND));
			check(ground.isEmpty(), "le diamant du monstre ne doit pas être au sol");
		});
		context.waitTicks(25);
		List<ItemStack> expected = new ArrayList<>();
		server.runOnServer(mc -> {
			ChallengeEvent challenge = challenge(mc);
			check(challenge != null && challenge.inPause() && challenge.prizes().size() == 1, "après la vague 1 : pause et 1 pièce d'équipement attendues");
			check(challenge.prizes().getFirst().isEnchanted(), "le butin de la vague 1 doit être enchanté");
			expected.addAll(challenge.prizes());
			expected.addAll(challenge.mobLoot());
		});
		clickBell(context);
		server.runOnServer(mc -> {
			check(challenge(mc) == null, "clic droit sur la cloche pendant la pause : le défi aurait dû s'arrêter");
			for (ItemStack stack : expected) {
				check(player(mc).getInventory().countItem(stack.getItem()) >= stack.getCount(), "butin manquant dans l'inventaire : " + stack);
			}
			checkNothingLeft(mc, "départ");
			checkBellGone(mc, "départ");
		});
		reset(context, server);
	}

	/** Vrai clic droit du client sur la cloche posée. */
	private static void clickBell(ClientGameTestContext context) {
		context.runOnClient(client -> {
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity instanceof Interaction) {
					client.gameMode.interact(client.player, entity, InteractionHand.MAIN_HAND);
					return;
				}
			}
			throw new AssertionError("[mcextended-test] ÉCHEC : cloche introuvable côté client");
		});
		context.waitTicks(5);
	}

	/**
	 * Les 5 vagues d'une cloche : bons monstres et élites, chef du bon rang,
	 * 5 objets de butin dont la pièce finale du bon matériau, cloche éclatée à la fin.
	 */
	private void testAllWaves(ClientGameTestContext context, TestServerContext server, ChallengeKind kind, int[] expected, int[] expectedElites, EliteRank chief) {
		String name = kind.suffix();
		ChallengeEvent[] running = new ChallengeEvent[1];
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			// Lancé par commande : on peut tester les cloches du Nether et de l'End sans changer de monde.
			check(EventManager.start(kind.eventId(), player(mc), true) != null, name + " : le défi n'a pas démarré");
			running[0] = challenge(mc);
		});
		for (int wave = 1; wave <= 5; wave++) {
			int number = wave;
			context.waitTicks(5);
			server.runOnServer(mc -> {
				ChallengeEvent challenge = challenge(mc);
				check(challenge != null && challenge.wave() == number, name + " : vague " + number + " attendue");
				long alive = challenge.eventMobs().stream().filter(Mob::isAlive).count();
				check(alive == expected[number - 1], name + " vague " + number + " : " + expected[number - 1] + " monstres attendus, " + alive + " trouvés");
				long elites = challenge.eventMobs().stream().filter(m -> m.isAlive() && EliteManager.isElite(m)).count();
				check(elites == expectedElites[number - 1], name + " vague " + number + " : " + expectedElites[number - 1] + " élites attendus, " + elites + " trouvés");
				if (number == 5) {
					check(challenge.eventMobs().stream().anyMatch(m -> m.isAlive() && EliteManager.getRank(m) == chief),
							name + " vague 5 : un chef élite " + chief + " attendu");
				}
				challenge.eventMobs().forEach(m -> kill(mc, m));
			});
			context.waitTicks(25);
			if (wave < 5) {
				server.runOnServer(mc -> challenge(mc).skipPause());
				context.waitTicks(15);
			}
		}
		server.runOnServer(mc -> {
			check(challenge(mc) == null, name + " : le défi aurait dû se terminer après la vague 5");
			List<ItemStack> prizes = running[0].prizes();
			check(prizes.size() == 5, name + " : 5 pièces d'équipement attendues, " + prizes.size() + " trouvées");
			Item last = prizes.getLast().getItem();
			check(List.of(ChallengeEvent.finalPrizes(kind)).contains(last), name + " : la vague 5 doit donner la pièce finale de cette cloche");
			check(player(mc).getInventory().contains(s -> s.is(last)), name + " : la pièce finale aurait dû arriver dans l'inventaire");
			checkNothingLeft(mc, name + " : victoire");
			checkBellGone(mc, name + " : victoire");
		});
		reset(context, server);
	}

	/** Une cloche ne sonne que dans son monde : celle du Nether ne fait rien dans l'Overworld, et reste dans la main. */
	private void testWrongWorld(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.NETHER));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
			check(challenge(mc) == null, "la cloche du Nether ne doit pas sonner dans l'Overworld");
			check(player(mc).getMainHandItem().is(ChallengeBell.NETHER), "une cloche qui ne sonne pas doit rester dans la main");
		});
		context.waitTicks(5);
	}

	/** Tué par un monstre du défi : monstres disparus, inventaire au sol (pas volé), cloche éclatée. */
	private void testDeath(ClientGameTestContext context, TestServerContext server) {
		startWithBell(server);
		server.runOnServer(mc -> {
			player(mc).getInventory().add(new ItemStack(Items.DIAMOND, 3));
			player(mc).getAbilities().invulnerable = false;
			player(mc).hurtServer(level(mc), level(mc).damageSources().mobAttack(challenge(mc).eventMobs().getFirst()), 100000.0F);
			check(player(mc).isDeadOrDying(), "mort : le joueur aurait dû mourir");
			check(challenge(mc) == null, "mort : le défi aurait dû être perdu");
			checkNothingLeft(mc, "mort");
			List<ItemEntity> diamonds = level(mc).getEntitiesOfClass(ItemEntity.class, player(mc).getBoundingBox().inflate(16), e -> e.getItem().is(Items.DIAMOND));
			check(!diamonds.isEmpty(), "mort : l'inventaire du joueur aurait dû tomber au sol");
			checkBellGone(mc, "mort");
		});
	}

	/** Hors du cercle : Assombrissement et compte à rebours, annulé si on revient ; à 0, tout disparaît. */
	private void testFlee(ClientGameTestContext context, TestServerContext server) {
		startWithBell(server);
		server.runOnServer(mc -> challenge(mc).eventMobs().forEach(m -> kill(mc, m)));
		context.waitTicks(25);
		server.runOnServer(mc -> challenge(mc).skipPause());
		context.waitTicks(15);
		BlockPos[] center = new BlockPos[1];
		server.runOnServer(mc -> {
			check(challenge(mc).prizes().size() == 1 && challenge(mc).wave() == 2, "vague 2 avec 1 pièce de butin attendue avant la fuite");
			center[0] = challenge(mc).center();
			player(mc).teleportTo(center[0].getX() + 40.5, center[0].getY() + 20, center[0].getZ() + 0.5);
		});
		context.waitTicks(60);
		server.runOnServer(mc -> {
			check(challenge(mc) != null && challenge(mc).isOutside(), "hors zone : compte à rebours attendu, pas d'échec immédiat");
			check(player(mc).hasEffect(MobEffects.DARKNESS), "hors zone : Assombrissement attendu");
			player(mc).teleportTo(center[0].getX() + 0.5, center[0].getY(), center[0].getZ() + 0.5);
		});
		context.waitTicks(80);
		server.runOnServer(mc -> {
			check(challenge(mc) != null && !challenge(mc).isOutside(), "de retour : le compte à rebours aurait dû s'annuler");
			check(!player(mc).hasEffect(MobEffects.DARKNESS), "de retour : l'Assombrissement aurait dû s'effacer");
			player(mc).teleportTo(center[0].getX() + 40.5, center[0].getY() + 20, center[0].getZ() + 0.5);
		});
		context.waitTicks(180);
		server.runOnServer(mc -> check(challenge(mc) != null, "le défi ne doit pas être perdu avant 10 s"));
		context.waitTicks(40);
		server.runOnServer(mc -> {
			check(challenge(mc) == null, "après 10 s hors zone, le défi aurait dû être perdu");
			checkNothingLeft(mc, "fuite");
			check(player(mc).getInventory().isEmpty(), "après une fuite, aucun butin ne doit être donné");
			checkBellGone(mc, "fuite");
			player(mc).teleportTo(center[0].getX() + 0.5, center[0].getY(), center[0].getZ() + 0.5);
		});
		reset(context, server);
	}

	/** Une cloche laissée par un plantage : retirée, sans rien laisser au sol. */
	private void testStray(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute at @p run summon item_display ~ ~2 ~ {Tags:[\"mcextended.challenge.vieux\"],item:{id:\"mcextended:challenge_bell_overworld\",count:1}}");
		server.runCommand("execute at @p run summon zombie ~5 ~ ~ {Tags:[\"mcextended.challenge.vieux\"]}");
		context.waitTicks(5);
		server.runOnServer(mc -> {
			checkNothingLeft(mc, "plantage");
			checkBellGone(mc, "plantage");
		});
		reset(context, server);
	}

	/** Quitter le monde en plein défi : au retour, ni cloche (flottante, au sol ou dans l'inventaire) ni monstre. */
	private void testServerStop(ClientGameTestContext context) {
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			world.getServer().runCommand("difficulty normal");
			world.getServer().runCommand("gamemode creative @a");
			context.waitTicks(10);
			world.getServer().runOnServer(mc -> player(mc).getAbilities().instabuild = false);
			startWithBell(world.getServer());
			context.waitTicks(20);
			save = world.getWorldSave();
		}
		try (TestSingleplayerContext world = save.open()) {
			world.getClientWorld().waitForChunksRender();
			context.waitTicks(20);
			world.getServer().runOnServer(mc -> {
				checkNothingLeft(mc, "retour dans le monde");
				checkBellGone(mc, "retour dans le monde");
			});
		}
	}

	// ------------------------------------------------------------------

	private static ChallengeEvent challenge(MinecraftServer mc) {
		for (var event : EventManager.active()) {
			if (event instanceof ChallengeEvent challenge && !challenge.isFinished()) {
				return challenge;
			}
		}
		return null;
	}

	private static void startWithBell(TestServerContext server) {
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.OVERWORLD));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
			check(challenge(mc) != null, "le défi n'a pas démarré");
		});
	}

	/** Plus aucune entité du défi (cloche, monstres) dans le monde. */
	private static void checkNothingLeft(MinecraftServer mc, String when) {
		for (Entity entity : level(mc).getAllEntities()) {
			check(!ChallengeEvent.isChallengeMob(entity), when + " : il reste " + entity);
		}
	}

	/** La cloche a éclaté : ni dans l'inventaire, ni au sol. */
	private static void checkBellGone(MinecraftServer mc, String when) {
		check(!hasBell(mc), when + " : la cloche ne doit pas revenir dans l'inventaire");
		for (Entity entity : level(mc).getAllEntities()) {
			check(!(entity instanceof ItemEntity item && item.getItem().getItem() instanceof ChallengeBellItem), when + " : la cloche ne doit pas tomber au sol");
		}
	}

	private static boolean hasBell(MinecraftServer mc) {
		return player(mc).getInventory().contains(s -> s.getItem() instanceof ChallengeBellItem);
	}

	private void reset(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> EventManager.stop(player(mc)));
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
	}

	private static void kill(MinecraftServer mc, Mob mob) {
		if (mob.isAlive()) {
			mob.hurtServer(level(mc), level(mc).damageSources().playerAttack(player(mc)), 100000.0F);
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
