package com.mcextended.test;

import com.mcextended.challenge.ChallengeBell;
import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import com.mcextended.event.ChallengeEvent;
import com.mcextended.event.ChallengeKind;
import com.mcextended.event.EventManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de la cloche de défi : vagues, pause, départ avec le butin, fuite, usure de la cloche. */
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
			// En créatif, les objets ne s'usent pas : on garde l'invulnérabilité mais on réactive l'usure de la cloche.
			server.runOnServer(mc -> player(mc).getAbilities().instabuild = false);

			testPeaceful(context, server);
			testCashOut(context, server);
			testWrongWorld(context, server);
			testAllWaves(context, server, ChallengeKind.OVERWORLD, new int[] {8, 12, 15, 18, 20}, new int[] {0, 1, 2, 3, 3}, EliteRank.DIAMANT);
			testAllWaves(context, server, ChallengeKind.NETHER, new int[] {10, 12, 15, 18, 20}, new int[] {1, 2, 2, 3, 3}, EliteRank.NETHERITE);
			testAllWaves(context, server, ChallengeKind.END, new int[] {10, 12, 15, 18, 20}, new int[] {1, 2, 2, 3, 3}, EliteRank.NETHERITE);
			testFlee(context, server);
			testDeath(context, server);
			LOGGER.info("[mcextended-test] CLOCHE DE DÉFI : TOUT EST PASSÉ");
		}
	}

	/** En Paisible, le défi ne démarre pas et la cloche ne perd pas d'utilisation. */
	private void testPeaceful(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("difficulty peaceful");
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.OVERWORLD));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
			check(challenge(mc) == null, "le défi ne doit pas démarrer en Paisible");
			ItemStack bell = player(mc).getMainHandItem();
			check(bell.is(ChallengeBell.OVERWORLD) && bell.getDamageValue() == 0, "un défi qui ne démarre pas ne doit pas user la cloche");
		});
		server.runCommand("difficulty normal");
		context.waitTicks(5);
	}

	/** Vague 1 tenue, puis départ pendant la pause : on garde 1 objet, la cloche perd une utilisation. */
	private void testCashOut(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.OVERWORLD));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
		});
		context.waitTicks(5);
		server.runOnServer(mc -> {
			ChallengeEvent challenge = challenge(mc);
			check(challenge != null, "la cloche aurait dû lancer le défi");
			check(challenge.wave() == 1 && challenge.eventMobs().size() == 8, "vague 1 : 8 monstres attendus, " + challenge.eventMobs().size() + " trouvés");
			check(!challenge.tryCashOut(player(mc)), "on ne doit pas pouvoir s'arrêter pendant une vague");
			challenge.eventMobs().forEach(m -> kill(mc, m));
		});
		context.waitTicks(25);
		server.runOnServer(mc -> {
			ChallengeEvent challenge = challenge(mc);
			check(challenge != null && challenge.inPause() && challenge.loot().size() == 1, "après la vague 1 : pause et 1 objet de butin attendus");
			ItemStack prize = challenge.loot().getFirst();
			check(prize.isEnchanted(), "le butin de la vague 1 doit être enchanté : " + prize);
			// Clic droit avec la cloche pendant la pause = départ avec le butin.
			player(mc).getCooldowns().removeCooldown(player(mc).getCooldowns().getCooldownGroup(player(mc).getMainHandItem()));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
			check(challenge.isFinished() && challenge.won(), "le défi aurait dû s'arrêter avec le butin");
			check(player(mc).getInventory().contains(s -> s.getItem() == prize.getItem()), "le butin aurait dû arriver dans l'inventaire");
			ItemStack bell = player(mc).getMainHandItem();
			check(bell.is(ChallengeBell.OVERWORLD) && bell.getDamageValue() == 1, "la cloche aurait dû perdre une utilisation");
		});
		reset(context, server);
	}

	/**
	 * Les 5 vagues d'une cloche, à sa dernière utilisation : bons monstres et élites, chef du bon rang,
	 * 5 objets de butin dont la pièce finale du bon matériau, cloche cassée à la fin.
	 */
	private void testAllWaves(ClientGameTestContext context, TestServerContext server, ChallengeKind kind, int[] expected, int[] expectedElites, EliteRank chief) {
		String name = kind.suffix();
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			ItemStack bell = new ItemStack(ChallengeBell.item(kind));
			bell.setDamageValue(1);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, bell);
			// Lancé par commande : on peut tester les cloches du Nether et de l'End sans changer de monde.
			check(EventManager.start(kind.eventId(), player(mc), true) != null, name + " : le défi n'a pas démarré");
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
			int prizes = 0;
			boolean finalPrize = false;
			for (ItemStack stack : player(mc).getInventory()) {
				if (!stack.isEmpty() && !stack.is(ChallengeBell.item(kind))) {
					prizes++;
					for (Item item : ChallengeEvent.finalPrizes(kind)) {
						finalPrize |= stack.is(item);
					}
				}
			}
			check(prizes == 5, name + " : 5 objets de butin attendus, " + prizes + " trouvés");
			check(finalPrize, name + " : la vague 5 doit donner la pièce finale de cette cloche");
			check(!player(mc).getInventory().contains(s -> s.is(ChallengeBell.item(kind))), name + " : la cloche aurait dû se casser après sa 2e utilisation");
		});
		reset(context, server);
	}

	/** Une cloche ne sonne que dans son monde : celle du Nether ne fait rien dans l'Overworld, et ne s'use pas. */
	private void testWrongWorld(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.NETHER));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
			check(challenge(mc) == null, "la cloche du Nether ne doit pas sonner dans l'Overworld");
			check(player(mc).getMainHandItem().getDamageValue() == 0, "une cloche qui ne sonne pas ne doit pas s'user");
		});
		context.waitTicks(5);
	}

	/** Mourir pendant le défi : défi perdu, et la cloche s'use quand même. */
	private void testDeath(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ChallengeBell.OVERWORLD));
			player(mc).getMainHandItem().use(level(mc), player(mc), InteractionHand.MAIN_HAND);
			check(challenge(mc) != null, "mort : le défi n'a pas démarré");
		});
		server.runCommand("kill @p");
		context.waitTicks(20);
		server.runOnServer(mc -> {
			check(challenge(mc) == null, "mort : le défi aurait dû être perdu");
			int damage = -1;
			for (ItemStack stack : player(mc).getInventory()) {
				if (stack.is(ChallengeBell.OVERWORLD)) {
					damage = stack.getDamageValue();
				}
			}
			for (ItemEntity dropped : level(mc).getEntitiesOfClass(ItemEntity.class, player(mc).getBoundingBox().inflate(64), e -> e.getItem().is(ChallengeBell.OVERWORLD))) {
				damage = dropped.getItem().getDamageValue();
			}
			check(damage == 1, "mort : la cloche aurait dû perdre une utilisation (usure trouvée : " + damage + ")");
		});
		reset(context, server);
	}

	/** S'éloigner de plus de 32 blocs : défi perdu, aucun butin. */
	private void testFlee(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			player(mc).getInventory().clearContent();
			check(EventManager.start("defi", player(mc), false) != null, "le défi n'a pas démarré");
			challenge(mc).eventMobs().forEach(m -> kill(mc, m));
		});
		context.waitTicks(25);
		server.runOnServer(mc -> check(challenge(mc).loot().size() == 1, "1 objet de butin attendu avant la fuite"));
		server.runCommand("execute as @p at @s run tp @s ~40 ~ ~");
		context.waitTicks(25);
		server.runOnServer(mc -> {
			check(challenge(mc) == null, "fuir à plus de 32 blocs aurait dû faire perdre le défi");
			int items = 0;
			for (ItemStack stack : player(mc).getInventory()) {
				if (!stack.isEmpty()) {
					items++;
				}
			}
			check(items == 0, "après une fuite, aucun butin ne doit être donné");
		});
		reset(context, server);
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
