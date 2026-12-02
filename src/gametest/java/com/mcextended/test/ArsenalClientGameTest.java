package com.mcextended.test;

import com.mcextended.MinecraftExtended;
import com.mcextended.arrow.ArrowContent;
import com.mcextended.arrow.ArrowMaterial;
import com.mcextended.arrow.MaterialArrow;
import com.mcextended.enchant.Parry;
import com.mcextended.meteor.MeteorContent;
import com.mcextended.meteor.StarLantern;
import com.mcextended.ruby.RubyContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test des lances en rubis et en astérite, des pépites, des flèches en matériaux et de la lanterne d'étoile. */
public class ArsenalClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("difficulty normal");
			server.runCommand("gamemode creative @a");
			server.runCommand("time set midnight");
			server.runCommand("gamerule doMobSpawning false");
			context.waitTicks(10);

			testContent(server);
			testArrows(context, server);
			testLantern(server);
			LOGGER.info("[mcextended-test] ARSENAL : TOUT EST PASSÉ");
		}
	}

	/** Lances, pépites, pointes et flèches : tags, composants et recettes. */
	private void testContent(TestServerContext server) {
		server.runOnServer(mc -> {
			for (Item spear : new Item[] {RubyContent.RUBY_SPEAR, MeteorContent.ASTERITE_SPEAR}) {
				ItemStack stack = new ItemStack(spear);
				check(stack.is(ItemTags.SPEARS), spear + " doit être une lance (tag minecraft:spears)");
				check(stack.has(DataComponents.KINETIC_WEAPON), spear + " doit avoir la charge de lance");
			}
			check(new ItemStack(MeteorContent.ASTERITE_SPEAR).has(DataComponents.DAMAGE_RESISTANT), "la lance en astérite ne brûle pas");
			for (ArrowMaterial material : ArrowMaterial.values()) {
				check(new ItemStack(ArrowContent.arrow(material)).is(ItemTags.ARROWS), material + " : la flèche doit se tirer à l'arc");
			}
			for (String recipe : new String[] {"ruby_spear", "asterite_spear_smithing", "diamond_nugget", "ruby_nugget",
					"netherite_nugget", "netherite_ingot_from_nuggets", "asterite_nugget", "copper_arrowhead", "asterite_arrowhead",
					"iron_arrow", "ruby_arrow", "star_lantern"}) {
				check(mc.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MinecraftExtended.id(recipe))).isPresent(), "recette manquante : " + recipe);
			}
			for (String recipe : new String[] {"diamond_from_nuggets", "ruby_from_nuggets"}) {
				check(mc.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MinecraftExtended.id(recipe))).isEmpty(), "recette en trop : " + recipe);
			}
			LOGGER.info("[mcextended-test] Lances, pépites, pointes et flèches : objets et recettes OK");
		});
	}

	/** Chaque flèche tirée sur un zombie immobile, sur une plateforme en plein ciel. */
	private void testArrows(ClientGameTestContext context, TestServerContext server) {
		BlockPos base = server.computeOnServer(mc -> {
			ServerLevel level = level(mc);
			BlockPos center = player(mc).blockPosition().offset(0, 30, 0);
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -1, -12), center.offset(12, -1, 12))) {
				level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
			}
			return center;
		});

		// Diamant : plus de dégâts qu'une flèche normale sur un zombie en armure de diamant.
		float normal = server.computeOnServer(mc -> shootAndMeasure(mc, base, null, true));
		float diamond = server.computeOnServer(mc -> shootAndMeasure(mc, base.offset(4, 0, 0), ArrowMaterial.DIAMOND, true));
		context.waitTicks(15);
		float[] losses = server.computeOnServer(mc -> new float[] {lost(mc, base), lost(mc, base.offset(4, 0, 0))});
		check(losses[1] > losses[0], "flèche en diamant : plus de dégâts attendus sur une armure en diamant (" + losses[1] + " contre " + losses[0] + ")");
		LOGGER.info("[mcextended-test] Flèche en diamant : {} PV perdus contre {} pour une flèche normale", losses[1], losses[0]);
		server.runCommand("kill @e[type=zombie]");

		// Rubis : plus de dégâts qu'une flèche normale, et la flèche se brise.
		server.runOnServer(mc -> {
			shootAndMeasure(mc, base, null, false);
			shootAndMeasure(mc, base.offset(4, 0, 0), ArrowMaterial.RUBY, false);
		});
		context.waitTicks(15);
		server.runOnServer(mc -> {
			float plain = lost(mc, base);
			float ruby = lost(mc, base.offset(4, 0, 0));
			check(ruby > plain * 1.5F, "flèche en rubis : beaucoup plus de dégâts attendus (" + ruby + " contre " + plain + ")");
			check(arrowsNear(mc, base.offset(4, 0, 0), ArrowMaterial.RUBY) == 0, "la flèche en rubis doit se briser à l'impact");
			LOGGER.info("[mcextended-test] Flèche en rubis : {} PV perdus contre {} et brisée", ruby, plain);
		});
		server.runCommand("kill @e[type=zombie]");

		// Netherite : la cible prend feu. Astérite : la cible est assommée.
		server.runOnServer(mc -> {
			shootAndMeasure(mc, base, ArrowMaterial.NETHERITE, false);
			shootAndMeasure(mc, base.offset(4, 0, 0), ArrowMaterial.ASTERITE, false);
		});
		context.waitTicks(12);
		server.runOnServer(mc -> {
			Zombie burnt = zombieAt(mc, base);
			Zombie stunned = zombieAt(mc, base.offset(4, 0, 0));
			check(burnt != null && burnt.getRemainingFireTicks() > 0, "flèche en netherite : la cible doit brûler");
			check(stunned != null && Parry.isStunned(stunned), "flèche en astérite : la cible doit être assommée");
			LOGGER.info("[mcextended-test] Flèches en netherite (feu) et en astérite (assommé) OK");
		});
		context.waitTicks(MaterialArrow.STUN_TICKS + 5);
		server.runOnServer(mc -> check(!Parry.isStunned(zombieAt(mc, base.offset(4, 0, 0))), "l'étourdissement doit s'arrêter après 1,5 s"));
		server.runCommand("kill @e[type=zombie]");

		// Fer : passe à travers le bouclier.
		server.runOnServer(mc -> {
			Zombie zombie = spawnZombie(mc, base, false);
			zombie.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			zombie.startUsingItem(InteractionHand.OFF_HAND);
		});
		context.waitTicks(10);
		server.runOnServer(mc -> {
			check(zombieAt(mc, base).isBlocking(), "préparation : le zombie doit lever son bouclier");
			shoot(mc, base, ArrowMaterial.IRON);
		});
		context.waitTicks(15);
		server.runOnServer(mc -> {
			check(lost(mc, base) > 0, "flèche en fer : elle doit passer à travers le bouclier");
			LOGGER.info("[mcextended-test] Flèche en fer : {} PV perdus malgré le bouclier", lost(mc, base));
		});
		server.runCommand("kill @e[type=zombie]");
		server.runCommand("kill @e[type=experience_orb]");

		// Or : deux fois plus d'expérience.
		server.runOnServer(mc -> {
			Zombie zombie = spawnZombie(mc, base, false);
			zombie.setHealth(1.0F);
			shoot(mc, base, ArrowMaterial.GOLD);
		});
		context.waitTicks(20);
		server.runOnServer(mc -> {
			int xp = level(mc).getEntitiesOfClass(ExperienceOrb.class, new AABB(base).inflate(6)).stream().mapToInt(ExperienceOrb::getValue).sum();
			check(xp >= 8, "flèche en or : au moins 8 points d'expérience attendus pour un zombie, trouvé " + xp);
			LOGGER.info("[mcextended-test] Flèche en or : {} points d'expérience pour un zombie (5 normalement)", xp);
		});
		server.runCommand("kill @e[type=zombie]");

		// Cuivre : pendant l'orage, la foudre tombe souvent sur la cible.
		server.runCommand("weather thunder");
		int strikes = 0;
		for (int i = 0; i < 8; i++) {
			server.runOnServer(mc -> {
				Zombie zombie = spawnZombie(mc, base, false);
				zombie.setInvulnerable(false);
				shoot(mc, base, ArrowMaterial.COPPER);
			});
			context.waitTicks(6);
			boolean struck = server.computeOnServer(mc -> !level(mc).getEntitiesOfClass(LightningBolt.class, new AABB(base).inflate(8)).isEmpty());
			if (struck) {
				strikes++;
			}
			server.runCommand("kill @e[type=zombie]");
			context.waitTicks(10);
		}
		server.runCommand("weather clear");
		check(strikes >= 1, "flèche en cuivre : la foudre doit tomber au moins une fois sur 8 tirs pendant l'orage");
		LOGGER.info("[mcextended-test] Flèche en cuivre : foudre {} fois sur 8 tirs pendant l'orage", strikes);
	}

	/** Lanterne d'étoile : protège à 48 blocs à l'horizontale, à toute hauteur, et plus du tout une fois cassée. */
	private void testLantern(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerLevel level = level(mc);
			BlockPos lantern = player(mc).blockPosition().offset(0, 2, 0);
			level.setBlockAndUpdate(lantern, StarLantern.BLOCK.defaultBlockState());
			check(level.getBlockState(lantern).getLightEmission() == 15, "la lanterne d'étoile doit éclairer au maximum");
			check(StarLantern.protects(level, lantern.offset(60, 0, 0)), "à 60 blocs, la lanterne doit protéger");
			check(StarLantern.protects(level, lantern.offset(40, -60, 40)), "60 blocs plus bas (à 57 blocs à l'horizontale), la lanterne doit protéger");
			check(!StarLantern.protects(level, lantern.offset(50, 0, 50)), "à 71 blocs, la lanterne ne doit plus protéger");
			level.setBlockAndUpdate(lantern, Blocks.AIR.defaultBlockState());
			check(!StarLantern.protects(level, lantern.offset(10, 0, 0)), "une lanterne cassée ne protège plus");
			LOGGER.info("[mcextended-test] Lanterne d'étoile OK (lumière 15, rayon {} blocs)", StarLantern.RADIUS);
		});
	}

	// ------------------------------------------------------------------

	private static Zombie spawnZombie(MinecraftServer mc, BlockPos pos, boolean diamondArmor) {
		Zombie zombie = EntityType.ZOMBIE.create(level(mc), EntitySpawnReason.COMMAND);
		zombie.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
		zombie.setNoAi(true);
		zombie.setPersistenceRequired();
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			zombie.setItemSlot(slot, ItemStack.EMPTY);
		}
		if (diamondArmor) {
			zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
			zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
		}
		level(mc).addFreshEntity(zombie);
		return zombie;
	}

	/** Fait apparaître un zombie et lui tire une flèche ({@code null} = flèche normale). */
	private static float shootAndMeasure(MinecraftServer mc, BlockPos pos, ArrowMaterial material, boolean diamondArmor) {
		spawnZombie(mc, pos, diamondArmor);
		shoot(mc, pos, material);
		return 0;
	}

	/** Une flèche à vitesse fixe (pas de coup critique), lancée de 4 blocs vers le zombie. */
	private static void shoot(MinecraftServer mc, BlockPos pos, ArrowMaterial material) {
		ServerLevel level = level(mc);
		Vec3 from = new Vec3(pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() - 3.5);
		AbstractArrow arrow = material == null
				? new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null)
				: new MaterialArrow(material, level, from.x, from.y, from.z, new ItemStack(ArrowContent.arrow(material)), null);
		arrow.setOwner(player(mc));
		arrow.pickup = AbstractArrow.Pickup.ALLOWED;
		arrow.shoot(0, 0, 1, 2.0F, 0.0F);
		level.addFreshEntity(arrow);
	}

	private static Zombie zombieAt(MinecraftServer mc, BlockPos pos) {
		List<Zombie> zombies = level(mc).getEntitiesOfClass(Zombie.class, new AABB(pos).inflate(1.5), Zombie::isAlive);
		return zombies.isEmpty() ? null : zombies.getFirst();
	}

	private static float lost(MinecraftServer mc, BlockPos pos) {
		Zombie zombie = zombieAt(mc, pos);
		check(zombie != null, "zombie introuvable en " + pos);
		return zombie.getMaxHealth() - zombie.getHealth();
	}

	private static int arrowsNear(MinecraftServer mc, BlockPos pos, ArrowMaterial material) {
		return level(mc).getEntitiesOfClass(MaterialArrow.class, new AABB(pos).inflate(6), arrow -> arrow.material() == material).size();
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
