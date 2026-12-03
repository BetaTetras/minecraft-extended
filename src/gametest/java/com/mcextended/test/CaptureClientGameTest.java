package com.mcextended.test;

import com.mcextended.MinecraftExtended;
import com.mcextended.capture.SoulOrb;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de l'orbe d'âme : capture, refus, données gardées, usure. */
public class CaptureClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode survival @a");
			server.runCommand("gamerule doMobSpawning false");
			context.waitTicks(10);
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = (ServerLevel) player.level();
				check(mc.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MinecraftExtended.id("soul_orb"))).isPresent(), "recette manquante");
				BlockPos floor = player.blockPosition().offset(0, 30, 0);
				for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-4, 0, -4), floor.offset(4, 0, 4))) {
					level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
				}
				ItemStack orb = new ItemStack(SoulOrb.ITEM);
				player.setItemInHand(InteractionHand.MAIN_HAND, orb);

				// Refusés : un monstre et un loup en colère.
				use(player, spawn(level, EntityType.ZOMBIE, floor));
				check(!orb.has(SoulOrb.CAPTURED_MOB), "un zombie ne doit pas être capturé");
				Wolf wolf = spawn(level, EntityType.WOLF, floor);
				wolf.setTimeToRemainAngry(400);
				use(player, wolf);
				check(!orb.has(SoulOrb.CAPTURED_MOB), "un loup en colère ne doit pas être capturé");
				wolf.setPersistentAngerEndTime(-1L);
				use(player, wolf);
				check(orb.has(SoulOrb.CAPTURED_MOB) && wolf.isRemoved(), "un loup calme doit être capturé");
				check(!orb.isDamageableItem(), "une orbe pleine ne doit pas être réparable");
				release(player, floor);
				check(!orb.has(SoulOrb.CAPTURED_MOB) && orb.getDamageValue() == 1, "relâcher doit vider l'orbe et l'user de 1");

				// Villageois : vie, métier et échanges gardés.
				Villager villager = spawn(level, EntityType.VILLAGER, floor);
				villager.setVillagerData(villager.getVillagerData().withProfession(level.registryAccess(), VillagerProfession.LIBRARIAN));
				villager.setHealth(7.0F);
				int offers = villager.getOffers().size();
				String first = villager.getOffers().getFirst().getResult().toString();
				check(offers > 0, "préparation : le villageois doit avoir des échanges");
				player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(orb));
				use(player, villager);
				check(villager.isRemoved(), "le villageois doit être capturé");
				player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(orb));
				release(player, floor);
				Villager back = level.getEntitiesOfClass(Villager.class, new AABB(floor).inflate(5)).getFirst();
				check(back.getHealth() == 7.0F, "la vie doit être gardée");
				check(back.getVillagerData().profession().is(VillagerProfession.LIBRARIAN), "le métier doit être gardé");
				check(back.getOffers().size() == offers && back.getOffers().getFirst().getResult().toString().equals(first), "les échanges doivent être gardés");
				check(back.getVillagerXp() > 0, "les échanges doivent être fixés");

				// Dernière utilisation : le mob sort, puis l'orbe casse.
				orb.setDamageValue(SoulOrb.DURABILITY - 1);
				player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(orb));
				use(player, back);
				check(orb.getOrDefault(DataComponents.DAMAGE, 0) == SoulOrb.DURABILITY - 1, "capturer ne doit pas user l'orbe");
				player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(orb));
				release(player, floor);
				check(player.getMainHandItem().isEmpty(), "l'orbe doit casser à la 8e utilisation");
				check(!level.getEntitiesOfClass(Villager.class, new AABB(floor).inflate(5)).isEmpty(), "le mob doit sortir avant la casse");
				LOGGER.info("[mcextended-test] ORBE D'ÂME : TOUT EST PASSÉ");
			});
		}
	}

	private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, BlockPos floor) {
		T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0, 0);
		mob.setPersistenceRequired();
		level.addFreshEntity(mob);
		return mob;
	}

	private static void use(ServerPlayer player, Mob mob) {
		UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, mob, null);
	}

	private static void release(ServerPlayer player, BlockPos floor) {
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
		player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
