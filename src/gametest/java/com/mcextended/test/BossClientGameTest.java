package com.mcextended.test;

import com.mcextended.boss.BabyDevourerEntity;
import com.mcextended.boss.DevourerContent;
import com.mcextended.boss.DevourerEntity;
import com.mcextended.boss.DevourerHeadBlock;
import com.mcextended.boss.DevourerNestPiece;
import com.mcextended.boss.DevourerRewards;
import com.mcextended.client.DevourerRenderer;
import com.mcextended.elite.EliteManager;
import com.mcextended.enchant.ModEnchantments;
import java.util.ArrayList;
import java.util.List;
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

			testSummon(server);
			testNest(context, server);
			testWake(context, server);
			testCharge(context, server);
			testBurrow(context, server);
			testBrood(context, server);
			testRegen(context, server);
			testRenderer(context);
			testRewards(context, server);
			testVoracity(context, server);
			testHead(context, server);
		}
		testStructure(context);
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
		// Un gros bloc d'ardoise des abîmes devant le joueur, où creuser le nid.
		server.runCommand("execute at @p run fill ~-15 ~3 ~25 ~15 ~24 ~55 minecraft:deepslate");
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
			LOGGER.info("[mcextended-test] Nid : {} blocs d'air, {} minerais (dont {} diamants/émeraudes), Dévoreur endormi en {}",
					air, ores, rare, devourer.blockPosition().toShortString());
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
		context.waitTicks(70);
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			for (BlockPos pos : eggs) {
				check(!level.getBlockState(pos).is(DevourerContent.EGG), "ponte : les œufs doivent éclore en 3 s");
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
		context.waitTicks(70);
		server.runOnServer(mc -> check(level(mc).getEntitiesOfClass(BabyDevourerEntity.class, boss.get().getBoundingBox().inflate(20)).isEmpty(),
				"œuf : un œuf cassé ne doit pas éclore"));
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
		waitUntil(context, server, mc -> boss.get().getHealth() > 300.0F, 160);
		server.runOnServer(mc -> {
			check(boss.get().getHealth() >= 325.0F, "régénération : manger un minerai doit le soigner, PV " + boss.get().getHealth());
			check(!DevourerEntity.isEdibleOre(level(mc).getBlockState(meal.get())), "régénération : le minerai doit être mangé");
			LOGGER.info("[mcextended-test] Régénération OK : 300 -> {} PV", boss.get().getHealth());
			boss.get().setCooldown(HOLD);
		});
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
			ItemStack jaw = drops.stream().filter(s -> s.is(Items.NETHERITE_PICKAXE)).findFirst().orElse(ItemStack.EMPTY);
			var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			check(EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.EFFICIENCY), jaw) == 6, "récompenses : la Mâchoire (Efficacité VI) doit tomber");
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
