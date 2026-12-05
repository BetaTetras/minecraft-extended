package com.mcextended.test;

import com.mcextended.MinecraftExtended;
import com.mcextended.client.ReinforceScreen;
import com.mcextended.client.SecretPowersClient;
import com.mcextended.reinforce.EffectCategory;
import com.mcextended.reinforce.EffectRarity;
import com.mcextended.reinforce.ReinforceContent;
import com.mcextended.reinforce.ReinforceEffect;
import com.mcextended.reinforce.ReinforceFeedback;
import com.mcextended.reinforce.ReinforceGrade;
import com.mcextended.reinforce.ReinforceMenu;
import com.mcextended.reinforce.ReinforceRoll;
import com.mcextended.reinforce.Reinforcement;
import com.mcextended.reinforce.ReinforceSecret;
import com.mcextended.reinforce.ReinforceSecrets;
import com.mcextended.reinforce.SecretPowers;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test du renforcement (étape 1) : enclume en netherite, fenêtre, paiement, attributs, infobulle, tirage. */
public class ReinforceClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");
	private static final int ROLLS = 10_000;
	/** {@code -PonlyNew} : seulement les tests des secrets (voir build.gradle). */
	private static final boolean ONLY_NEW = Boolean.getBoolean("mcextended.test.onlyNew");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamemode survival @a");
			server.runCommand("gamerule doMobSpawning false");
			context.waitTicks(5);
			if (ONLY_NEW) {
				LOGGER.info("[mcextended-test] Seulement les tests des secrets (-PonlyNew)");
				testSecrets(context, server);
				LOGGER.info("[mcextended-test] RENFORCEMENT (secrets) : TOUS LES TESTS SONT PASSÉS");
				return;
			}
			testRecipeAndBlock(context, server);
			testMenu(server);
			testFeedback(context, server);
			testCommands(context, server);
			testAttributes(context, server);
			testKnockback(context, server);
			testTooltip(context);
			testMergedAttributes(context);
			testAnvilLook(context, server);
			testScreenLook(context, server);
			server.runOnServer(ReinforceClientGameTest::testRollStats);
			testSecrets(context, server);
		}
		LOGGER.info("[mcextended-test] RENFORCEMENT : TOUS LES TESTS SONT PASSÉS");
	}

	private void testRecipeAndBlock(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			var recipe = mc.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MinecraftExtended.id("netherite_anvil")));
			check(recipe.isPresent() && recipe.get().value() instanceof SmithingTransformRecipe, "recette de l'enclume en netherite manquante");
			ItemStack made = ((SmithingTransformRecipe) recipe.get().value()).assemble(new SmithingRecipeInput(
					new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), new ItemStack(Items.ANVIL), new ItemStack(Items.NETHERITE_INGOT)),
					mc.registryAccess());
			check(made.is(ReinforceContent.NETHERITE_ANVIL_ITEM), "la recette doit donner l'enclume en netherite, trouvé " + made);

			BlockPos pos = anvilPos(player);
			level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(pos, ReinforceContent.NETHERITE_ANVIL.defaultBlockState());
			List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, null, player, new ItemStack(Items.DIAMOND_PICKAXE));
			check(drops.size() == 1 && drops.getFirst().is(ReinforceContent.NETHERITE_ANVIL_ITEM), "l'enclume doit se récupérer, trouvé " + drops);
			player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
		});
		context.waitTicks(10);
		check(context.computeOnClient(mc -> mc.screen instanceof ReinforceScreen), "la fenêtre de renforcement doit s'ouvrir côté joueur");
		LOGGER.info("[mcextended-test] Recette et enclume OK");
	}

	private void testMenu(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.containerMenu instanceof ReinforceMenu, "menu serveur attendu");
			ReinforceMenu menu = (ReinforceMenu) player.containerMenu;
			check(menu.stillValid(player), "la fenêtre doit rester valide près de l'enclume");
			check(!menu.getSlot(ReinforceMenu.ITEM_SLOT).mayPlace(new ItemStack(Items.DIAMOND)), "un objet sans durabilité ne se renforce pas");

			// Mauvais matériau : pas de résultat.
			menu.getSlot(ReinforceMenu.ITEM_SLOT).set(new ItemStack(Items.DIAMOND_SWORD));
			menu.getSlot(ReinforceMenu.MATERIAL_SLOT).set(new ItemStack(Items.IRON_INGOT, 3));
			check(!menu.getSlot(ReinforceMenu.RESULT_SLOT).hasItem(), "le fer ne doit pas renforcer une épée en diamant");

			// Bon matériau mais pas assez d'XP.
			menu.getSlot(ReinforceMenu.MATERIAL_SLOT).set(new ItemStack(Items.DIAMOND, 2));
			check(menu.getCost() == 5, "le diamant doit coûter 5 niveaux, trouvé " + menu.getCost());
			player.setExperienceLevels(4);
			check(!menu.getSlot(ReinforceMenu.RESULT_SLOT).mayPickup(player), "4 niveaux ne doivent pas suffire");

			// Le résultat affiché ne montre pas le tirage.
			player.setExperienceLevels(20);
			ItemStack preview = menu.getSlot(ReinforceMenu.RESULT_SLOT).getItem();
			check(preview.is(Items.DIAMOND_SWORD) && !preview.has(ReinforceContent.REINFORCEMENT), "le résultat ne doit pas montrer le tirage à l'avance");
			menu.clicked(ReinforceMenu.RESULT_SLOT, 0, ClickType.PICKUP, player);
			ItemStack taken = menu.getCarried();
			check(taken.is(Items.DIAMOND_SWORD) && taken.has(ReinforceContent.REINFORCEMENT), "l'épée prise doit être renforcée");
			check(player.experienceLevel == 15, "5 niveaux doivent être payés, reste " + player.experienceLevel);
			check(menu.getSlot(ReinforceMenu.MATERIAL_SLOT).getItem().getCount() == 1, "1 seul diamant doit être pris");
			check(!menu.getSlot(ReinforceMenu.ITEM_SLOT).hasItem(), "l'emplacement de l'objet doit être vidé");
			Reinforcement first = taken.get(ReinforceContent.REINFORCEMENT);
			check(ReinforceFeedback.running() >= 1, "la séquence de sons doit démarrer quand on prend l'objet");
			LOGGER.info("[mcextended-test] Premier renforcement : {}", first);

			// Nouvel essai sur la même épée (Maj + clic) : le renforcement est remplacé, et l'aperçu n'a plus l'ancien.
			menu.setCarried(ItemStack.EMPTY);
			menu.getSlot(ReinforceMenu.ITEM_SLOT).set(taken);
			check(!menu.getSlot(ReinforceMenu.RESULT_SLOT).getItem().has(ReinforceContent.REINFORCEMENT), "l'aperçu ne doit pas garder l'ancien renforcement");
			player.getInventory().clearContent();
			menu.clicked(ReinforceMenu.RESULT_SLOT, 0, ClickType.QUICK_MOVE, player);
			ItemStack moved = player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(Items.DIAMOND_SWORD)).findFirst().orElse(ItemStack.EMPTY);
			check(moved.has(ReinforceContent.REINFORCEMENT), "Maj + clic : l'épée doit arriver renforcée dans l'inventaire");
			check(player.experienceLevel == 10, "Maj + clic : 5 niveaux doivent être payés, reste " + player.experienceLevel);
			check(!menu.getSlot(ReinforceMenu.MATERIAL_SLOT).hasItem(), "le 2e diamant doit être pris");

			// Coûts des autres matériaux.
			int[] expected = {3, 3, 8, 10, 2, 2};
			Item[][] pairs = {
					{Items.IRON_PICKAXE, Items.IRON_INGOT}, {Items.CHAINMAIL_HELMET, Items.IRON_INGOT},
					{com.mcextended.ruby.RubyContent.RUBY_SWORD, com.mcextended.ruby.RubyContent.RUBY},
					{Items.NETHERITE_AXE, Items.NETHERITE_INGOT}, {Items.BOW, Items.STRING}, {Items.WOODEN_SHOVEL, Items.OAK_PLANKS}};
			for (int i = 0; i < pairs.length; i++) {
				menu.getSlot(ReinforceMenu.ITEM_SLOT).set(new ItemStack(pairs[i][0]));
				menu.getSlot(ReinforceMenu.MATERIAL_SLOT).set(new ItemStack(pairs[i][1]));
				check(menu.getSlot(ReinforceMenu.RESULT_SLOT).hasItem() && menu.getCost() == expected[i],
						pairs[i][0] + " + " + pairs[i][1] + " : coût " + expected[i] + " attendu, trouvé " + menu.getCost());
			}
			menu.getSlot(ReinforceMenu.ITEM_SLOT).set(new ItemStack(Items.TRIDENT));
			menu.getSlot(ReinforceMenu.MATERIAL_SLOT).set(new ItemStack(Items.PRISMARINE_SHARD));
			check(menu.getSlot(ReinforceMenu.RESULT_SLOT).hasItem(), "le trident se renforce avec un éclat de prismarine");
			menu.getSlot(ReinforceMenu.ITEM_SLOT).set(ItemStack.EMPTY);
			menu.getSlot(ReinforceMenu.MATERIAL_SLOT).set(ItemStack.EMPTY);
			player.closeContainer();
		});
		LOGGER.info("[mcextended-test] Fenêtre, matériau et XP OK");
	}

	/** La séquence (2 coups puis le coup du grade) se joue jusqu'au bout pour chaque grade. */
	private void testFeedback(ClientGameTestContext context, TestServerContext server) {
		context.waitTicks(30);
		server.runOnServer(mc -> {
			check(ReinforceFeedback.running() == 0, "les séquences des renforcements précédents doivent être finies");
			ServerPlayer player = player(mc);
			for (ReinforceGrade grade : ReinforceGrade.values()) {
				ReinforceFeedback.start((ServerLevel) player.level(), anvilPos(player), grade);
			}
			check(ReinforceFeedback.running() == ReinforceGrade.values().length, "une séquence par grade attendue");
		});
		context.waitTicks(30);
		server.runOnServer(mc -> check(ReinforceFeedback.running() == 0, "toutes les séquences doivent être jouées jusqu'au bout"));
		LOGGER.info("[mcextended-test] Sons et particules des 7 grades OK");
	}

	/** Les commandes de test sur l'objet tenu en main. */
	private void testCommands(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD)));
		server.runCommand("execute as @p run renforcement grade legendaire");
		server.runOnServer(mc -> {
			Reinforcement r = player(mc).getMainHandItem().get(ReinforceContent.REINFORCEMENT);
			check(r != null && r.grade() == ReinforceGrade.LEGENDAIRE, "/renforcement grade legendaire : " + r);
		});
		server.runCommand("execute as @p run renforcement effet massacreur mcextended:veloce emousse");
		server.runOnServer(mc -> {
			Reinforcement r = player(mc).getMainHandItem().get(ReinforceContent.REINFORCEMENT);
			check(r != null && r.effects().equals(List.of(ReinforceEffect.MASSACREUR, ReinforceEffect.VELOCE, ReinforceEffect.EMOUSSE))
					&& r.grade() == ReinforceGrade.LEGENDAIRE, "/renforcement effet : effets exacts attendus, trouvé " + r);
		});
		server.runCommand("execute as @p run renforcement effet massacreur inconnu");
		server.runOnServer(mc -> check(player(mc).getMainHandItem().get(ReinforceContent.REINFORCEMENT).effects().size() == 3,
				"un effet inconnu ne doit rien changer"));
		server.runCommand("execute as @p run renforcement info");
		server.runCommand("execute as @p run renforcement retirer");
		server.runOnServer(mc -> {
			check(!player(mc).getMainHandItem().has(ReinforceContent.REINFORCEMENT), "/renforcement retirer doit enlever le renforcement");
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.waitTicks(25);
		LOGGER.info("[mcextended-test] Commandes /renforcement OK");
	}

	/** Contrôle visuel de l'enclume (capture pour vérification, pas pour l'auteur). */
	private void testAnvilLook(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			BlockPos center = anvilPos(player);
			Direction[] facings = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
			for (int i = 0; i < 4; i++) {
				BlockPos pos = center.relative(Direction.EAST, i * 2 - 3);
				level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
				level.setBlockAndUpdate(pos, ReinforceContent.NETHERITE_ANVIL.defaultBlockState()
						.setValue(net.minecraft.world.level.block.AnvilBlock.FACING, facings[i]));
			}
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ReinforceContent.NETHERITE_ANVIL_ITEM));
		});
		BlockPos[] center = new BlockPos[1];
		server.runOnServer(mc -> center[0] = anvilPos(player(mc)));
		for (int shot = 0; shot < 2; shot++) {
			double dz = shot == 0 ? 3.0 : -3.0;
			server.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f",
					center[0].getX() + 0.5 + (shot == 0 ? -2.0 : 2.0), center[0].getY() + 2.0, center[0].getZ() + 0.5 + dz,
					center[0].getX() + 0.5, center[0].getY() + 0.3, center[0].getZ() + 0.5));
			context.waitTicks(20);
			context.takeScreenshot("mcextended_enclume_netherite_" + shot);
		}
		server.runOnServer(mc -> player(mc).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
	}

	/** Capture de la fenêtre et des icônes de grade sur les objets (pour montrer le rendu). */
	private void testScreenLook(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.getInventory().clearContent();
			Item[] items = {Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.NETHERITE_AXE, Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE,
					Items.BOW, Items.IRON_SWORD};
			ReinforceGrade[] grades = ReinforceGrade.values();
			for (int i = 0; i < grades.length; i++) {
				player.getInventory().setItem(i, reinforced(items[i], grades[i], ReinforceEffect.DURABLE));
			}
			player.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 12));
			BlockPos pos = anvilPos(player);
			ServerLevel level = (ServerLevel) player.level();
			level.setBlockAndUpdate(pos, ReinforceContent.NETHERITE_ANVIL.defaultBlockState());
			player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
			ReinforceMenu menu = (ReinforceMenu) player.containerMenu;
			menu.getSlot(ReinforceMenu.ITEM_SLOT).set(reinforced(Items.DIAMOND_SWORD, ReinforceGrade.EPIQUE, ReinforceEffect.BRUTAL));
			menu.getSlot(ReinforceMenu.MATERIAL_SLOT).set(new ItemStack(Items.DIAMOND));
			player.setExperienceLevels(30);
		});
		context.waitTicks(20);
		check(context.computeOnClient(mc -> mc.screen instanceof ReinforceScreen), "la fenêtre doit être ouverte pour la capture");
		context.runOnClient(mc -> mc.getToastManager().clear());
		context.waitTicks(2);
		context.takeScreenshot("mcextended_renforcement_fenetre");
		check(context.computeOnClient(mc -> mc.screen instanceof ReinforceScreen), "la fenêtre de renforcement doit rester ouverte");
		server.runOnServer(mc -> player(mc).closeContainer());
		context.waitTicks(10);
		context.takeScreenshot("mcextended_renforcement_barre");
		server.runOnServer(mc -> player(mc).getInventory().clearContent());
	}

	/** L'infobulle montre une seule ligne par attribut, avec le total (objet + renforcement), sans accumulation. */
	private void testMergedAttributes(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			String damage = Component.translatable(Attributes.ATTACK_DAMAGE.value().getDescriptionId()).getString();
			String speed = Component.translatable(Attributes.ATTACK_SPEED.value().getDescriptionId()).getString();
			ItemStack sword = reinforced(Items.DIAMOND_SWORD, ReinforceGrade.LEGENDAIRE, ReinforceEffect.MASSACREUR, ReinforceEffect.EMOUSSE, ReinforceEffect.VELOCE);
			checkAttributeLine(mc, sword, damage, " 11 " + damage);
			checkAttributeLine(mc, sword, speed, " 1.76 " + speed);
			ItemStack upgraded = sword.transmuteCopy(Items.NETHERITE_SWORD, 1);
			checkAttributeLine(mc, upgraded, damage, " 12 " + damage);
			ReinforceContent.apply(upgraded, Reinforcement.of(ReinforceGrade.COMMUN, List.of(ReinforceEffect.AIGUISE)));
			checkAttributeLine(mc, upgraded, damage, " 9 " + damage);
			checkAttributeLine(mc, upgraded, speed, " 1.6 " + speed);
			String armor = Component.translatable(Attributes.ARMOR.value().getDescriptionId()).getString();
			checkAttributeLine(mc, reinforced(Items.IRON_HELMET, ReinforceGrade.RARE, ReinforceEffect.BLINDE, ReinforceEffect.FISSURE), armor, "+3 " + armor);
		});
		LOGGER.info("[mcextended-test] Stats additionnées dans l'infobulle OK");
	}

	private static void checkAttributeLine(net.minecraft.client.Minecraft mc, ItemStack stack, String attribute, String expected) {
		List<String> lines = stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream()
				.map(Component::getString).filter(line -> line.endsWith(attribute)).toList();
		check(lines.size() == 1 && lines.getFirst().equals(expected), "une seule ligne « " + expected + " » attendue, trouvé " + lines);
	}

	private void testAttributes(ClientGameTestContext context, TestServerContext server) {
		double[] base = new double[3];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
			player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			base[0] = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
			base[1] = player.getAttributeValue(Attributes.ARMOR);
			base[2] = player.getAttributeValue(Attributes.MAX_HEALTH);
			player.setItemInHand(InteractionHand.MAIN_HAND, reinforced(Items.DIAMOND_SWORD, ReinforceGrade.COMMUN, ReinforceEffect.AIGUISE, ReinforceEffect.DURABLE));
			player.setItemSlot(EquipmentSlot.HEAD, reinforced(Items.IRON_HELMET, ReinforceGrade.LEGENDAIRE, ReinforceEffect.RENFORCE, ReinforceEffect.VITALITE));
		});
		context.waitTicks(3);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
			check(Math.abs(damage - base[0] - 1) < 1e-6, "Aiguisé doit ajouter 1 dégât : " + base[0] + " → " + damage);
			check(Math.abs(player.getAttributeValue(Attributes.ARMOR) - base[1] - 1) < 1e-6, "Renforcé doit ajouter 1 armure");
			check(Math.abs(player.getAttributeValue(Attributes.MAX_HEALTH) - base[2] - 2) < 1e-6, "Vitalité doit ajouter 1 cœur");
			check(player.getMainHandItem().getMaxDamage() == 1561 + 100, "Durable : 1661 attendu, trouvé " + player.getMainHandItem().getMaxDamage());
			ItemStack cursed = reinforced(Items.GOLDEN_SWORD, ReinforceGrade.RATE, ReinforceEffect.MAUDIT);
			check(cursed.getMaxDamage() == 32 / Reinforcement.MIN_DURABILITY_DIVISOR, "Maudit : pas moins d'un quart de la durabilité, trouvé " + cursed.getMaxDamage());
			// Les bonus suivent l'objet amélioré : ils s'ajoutent aux valeurs de la netherite.
			ItemStack upgraded = player.getMainHandItem().transmuteCopy(Items.NETHERITE_SWORD, 1);
			check(upgraded.getMaxDamage() == 2031 + 100, "après amélioration : 2131 attendu, trouvé " + upgraded.getMaxDamage());
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Attributs et durabilité OK");
	}

	/** Mou : la cible ne recule pas ; sans Mou, elle recule. */
	private void testKnockback(ClientGameTestContext context, TestServerContext server) {
		for (boolean soft : new boolean[] {true, false}) {
			Zombie[] zombie = new Zombie[1];
			server.runOnServer(mc -> {
				ServerPlayer player = player(mc);
				ServerLevel level = (ServerLevel) player.level();
				BlockPos pos = player.blockPosition().relative(Direction.EAST, 2);
				zombie[0] = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
				zombie[0].snapTo(pos.getX() + 0.5, player.getY(), pos.getZ() + 0.5, 0, 0);
				zombie[0].setNoAi(true);
				zombie[0].setPersistenceRequired();
				level.addFreshEntity(zombie[0]);
				player.setItemInHand(InteractionHand.MAIN_HAND, soft
						? reinforced(Items.WOODEN_SWORD, ReinforceGrade.RATE, ReinforceEffect.MOU) : new ItemStack(Items.WOODEN_SWORD));
			});
			context.waitTicks(25);
			server.runOnServer(mc -> {
				ServerPlayer player = player(mc);
				player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, zombie[0].getEyePosition());
				zombie[0].setDeltaMovement(0, 0, 0);
				player.attack(zombie[0]);
				double push = zombie[0].getDeltaMovement().horizontalDistance();
				check(zombie[0].getHealth() < zombie[0].getMaxHealth(), "le zombie doit être touché");
				check(soft ? push < 1e-3 : push > 0.1, (soft ? "Mou : aucun recul attendu, " : "sans Mou : recul attendu, ") + push);
				zombie[0].discard();
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			});
		}
		LOGGER.info("[mcextended-test] Mou (aucun recul) OK");
	}

	private void testTooltip(ClientGameTestContext context) {
		String tooltip = context.computeOnClient(mc -> {
			ItemStack stack = reinforced(Items.DIAMOND_SWORD, ReinforceGrade.LEGENDAIRE, ReinforceEffect.MASSACREUR, ReinforceEffect.EMOUSSE);
			return stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList().toString();
		});
		String[] expected = context.computeOnClient(mc -> new String[] {
				Component.translatable(ReinforceGrade.LEGENDAIRE.translationKey()).getString(),
				Component.translatable("mcextended.reinforce.header").getString(),
				Component.translatable(ReinforceEffect.MASSACREUR.translationKey()).getString(),
				Component.translatable(ReinforceEffect.EMOUSSE.translationKey()).getString()});
		for (String text : expected) {
			check(tooltip.contains(text), "l'infobulle doit contenir « " + text + " » : " + tooltip);
		}
		String unique = context.computeOnClient(mc -> reinforced(Items.DIAMOND_SWORD, ReinforceGrade.UNIQUE)
				.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).get(1).getString());
		check(unique.contains(context.computeOnClient(mc -> Component.translatable(ReinforceGrade.UNIQUE.translationKey()).getString())),
				"le grade Unique doit être sous le nom : " + unique);
		LOGGER.info("[mcextended-test] Infobulle OK : {}", tooltip);
	}

	/** ~10 000 tirages sur une hache en netherite (arme et outil) : les pourcentages doivent suivre la conception. */
	private static void testRollStats(MinecraftServer mc) {
		RandomSource random = RandomSource.create(20261206L);
		ItemStack axe = new ItemStack(Items.NETHERITE_AXE);
		Map<ReinforceGrade, Integer> grades = new EnumMap<>(ReinforceGrade.class);
		int[] counts = new int[6];
		Map<EffectRarity, Integer> maluses = new EnumMap<>(EffectRarity.class);
		Map<EffectRarity, Integer> commonBonuses = new EnumMap<>(EffectRarity.class);
		int effects = 0;
		int malusCount = 0;
		int commonTotal = 0;
		for (int i = 0; i < ROLLS; i++) {
			Reinforcement roll = ReinforceRoll.roll(random, axe);
			grades.merge(roll.grade(), 1, Integer::sum);
			List<ReinforceEffect> list = roll.effects();
			check(new HashSet<>(list).size() == list.size(), "le même effet deux fois : " + roll);
			counts[list.size()]++;
			for (ReinforceEffect effect : list) {
				check(effect.category != EffectCategory.ARMOR && effect.category != EffectCategory.RANGED, "effet incompatible sur une hache : " + effect);
				if (roll.grade() == ReinforceGrade.RATE) {
					check(effect.isMalus(), "Raté ne doit donner que des malus : " + roll);
					continue;
				}
				effects++;
				if (effect.isMalus()) {
					malusCount++;
					maluses.merge(effect.rarity, 1, Integer::sum);
				} else if (roll.grade() == ReinforceGrade.COMMUN) {
					commonTotal++;
					commonBonuses.merge(effect.rarity, 1, Integer::sum);
				}
			}
		}
		StringBuilder log = new StringBuilder("Grades :");
		for (ReinforceGrade grade : ReinforceGrade.values()) {
			double measured = pct(grades.getOrDefault(grade, 0), ROLLS);
			log.append(' ').append(grade.getSerializedName()).append(' ').append(fmt(measured)).append(" %");
			double wanted = grade.weight / 10.0;
			check(Math.abs(measured - wanted) <= tol(wanted, ROLLS), "grade " + grade + " : " + fmt(measured) + " % au lieu de " + wanted + " %");
		}
		log.append(" | Nombre d'effets :");
		int[] countWanted = {30, 30, 20, 13, 7};
		for (int n = 1; n <= 5; n++) {
			double measured = pct(counts[n], ROLLS);
			log.append(' ').append(n).append(" → ").append(fmt(measured)).append(" %");
			check(Math.abs(measured - countWanted[n - 1]) <= tol(countWanted[n - 1], ROLLS), n + " effets : " + fmt(measured) + " % au lieu de " + countWanted[n - 1] + " %");
		}
		double malusPct = pct(malusCount, effects);
		log.append(" | Malus (hors Raté) ").append(fmt(malusPct)).append(" %");
		check(Math.abs(malusPct - 25) <= tol(25, effects), "malus : " + fmt(malusPct) + " % au lieu de 25 %");
		int[] malusWanted = {60, 30, 10};
		EffectRarity[] malusRarities = {EffectRarity.MALUS_LIGHT, EffectRarity.MALUS_MEDIUM, EffectRarity.MALUS_SEVERE};
		log.append(" : léger/moyen/grave");
		for (int i = 0; i < 3; i++) {
			double measured = pct(maluses.getOrDefault(malusRarities[i], 0), malusCount);
			log.append(' ').append(fmt(measured)).append(" %");
			check(Math.abs(measured - malusWanted[i]) <= tol(malusWanted[i], malusCount), malusRarities[i] + " : " + fmt(measured) + " % au lieu de " + malusWanted[i] + " %");
		}
		int[] commonWanted = {70, 25, 4, 1};
		EffectRarity[] bonusRarities = {EffectRarity.COMMON, EffectRarity.RARE, EffectRarity.EPIC, EffectRarity.LEGENDARY};
		log.append(" | Bonus du grade Commun : commun/rare/épique/légendaire");
		for (int i = 0; i < 4; i++) {
			double measured = pct(commonBonuses.getOrDefault(bonusRarities[i], 0), commonTotal);
			log.append(' ').append(fmt(measured)).append(" %");
			check(Math.abs(measured - commonWanted[i]) <= tol(commonWanted[i], commonTotal), "bonus " + bonusRarities[i] + " (Commun) : " + fmt(measured) + " % au lieu de " + commonWanted[i] + " %");
		}
		// Seulement les effets compatibles : un casque n'a pas d'effet d'arme, un arc seulement ceux de tous les objets (pour l'instant).
		for (ReinforceEffect effect : ReinforceEffect.compatible(new ItemStack(Items.DIAMOND_HELMET))) {
			check(effect.category == EffectCategory.ALL || effect.category == EffectCategory.ARMOR, "effet incompatible sur un casque : " + effect);
		}
		for (ReinforceEffect effect : ReinforceEffect.compatible(new ItemStack(Items.BOW))) {
			check(effect.category == EffectCategory.ALL || effect.category == EffectCategory.RANGED, "effet incompatible sur un arc : " + effect);
		}
		LOGGER.info("[mcextended-test] Tirage sur {} essais : {}", ROLLS, log);
	}

	// ==================================================================
	// Les 7 secrets
	// ==================================================================

	private void testSecrets(ClientGameTestContext context, TestServerContext server) {
		testSecretLimit(context, server);
		testImmortal(context, server);
		testAngelBrake(context);
		testDisintegrator(server);
		testCrown(context, server);
		testSoulCollector(context, server);
		testMomentum(context, server);
		testJetpack(context, server);
		testSecretTooltip(context, server);
	}

	/** Une fois par monde ; la commande ne compte pas ; la séquence spéciale se joue jusqu'au bout. */
	private void testSecretLimit(ClientGameTestContext context, TestServerContext server) {
		context.waitTicks(30);
		server.runOnServer(mc -> {
			ReinforceSecrets.resetTaken(mc);
			ItemStack first = new ItemStack(Items.DIAMOND_CHESTPLATE);
			Reinforcement unique = Reinforcement.of(ReinforceGrade.UNIQUE, List.of());
			check(ReinforceSecrets.grantIfFree(mc, first, unique).has(ReinforceSecret.IMMORTEL), "le 1er plastron doit recevoir Immortel");
			check(ReinforceSecrets.isTaken(mc, ReinforceSecret.IMMORTEL), "Immortel doit être noté comme pris dans le monde");
			Reinforcement second = ReinforceSecrets.grantIfFree(mc, new ItemStack(Items.IRON_CHESTPLATE), unique);
			check(second.secret().isEmpty() && second.grade() == ReinforceGrade.UNIQUE, "Immortel déjà pris : unique normal attendu, trouvé " + second);
			check(ReinforceSecrets.grantIfFree(mc, new ItemStack(Items.ELYTRA), unique).has(ReinforceSecret.AILE_ANGE), "les élytres ont leur propre secret");
			check(ReinforceSecrets.grantIfFree(mc, new ItemStack(Items.BOW), unique).secret().isEmpty(), "l'arc n'a pas de secret");
			RandomSource random = RandomSource.create(1);
			for (int i = 0; i < 200; i++) {
				check(ReinforceSecrets.rollSecret(mc, random, new ItemStack(Items.DIAMOND_SWORD), Reinforcement.of(ReinforceGrade.LEGENDAIRE, List.of()))
						.secret().isEmpty(), "pas de secret sans le grade Unique");
			}
			ReinforceSecrets.resetTaken(mc);
			int secrets = 0;
			for (int i = 0; i < 1000; i++) {
				if (ReinforceSecrets.rollSecret(mc, random, new ItemStack(Items.DIAMOND_SWORD), unique).secret().isPresent()) {
					secrets++;
				}
			}
			check(secrets == 1, "un seul Collecteur d'âmes par monde, trouvé " + secrets);
			ReinforceSecrets.resetTaken(mc);
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
		});
		server.runCommand("execute as @p run renforcement secret immortel");
		server.runOnServer(mc -> check(player(mc).getMainHandItem().get(ReinforceContent.REINFORCEMENT) == null,
				"un secret de plastron ne va pas sur une épée"));
		server.runCommand("execute as @p run renforcement secret collecteur");
		server.runOnServer(mc -> {
			Reinforcement r = player(mc).getMainHandItem().get(ReinforceContent.REINFORCEMENT);
			check(r != null && r.grade() == ReinforceGrade.UNIQUE && r.has(ReinforceSecret.COLLECTEUR), "/renforcement secret collecteur : " + r);
			check(!ReinforceSecrets.isTaken(mc, ReinforceSecret.COLLECTEUR), "la commande ne doit pas compter dans la limite du monde");
			check(ReinforceFeedback.running() == 1, "la séquence spéciale doit démarrer");
		});
		context.waitTicks(70);
		server.runOnServer(mc -> {
			check(ReinforceFeedback.running() == 0, "la séquence du secret doit se jouer jusqu'au bout");
			player(mc).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Secrets : une fois par monde, commande et séquence OK");
	}

	/** Immortel : coup normal = vie ; coup mortel = −1 niveau et survie ; sans niveau = mort. */
	private void testImmortal(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			player.setItemSlot(EquipmentSlot.CHEST, secretItem(Items.DIAMOND_CHESTPLATE, ReinforceSecret.IMMORTEL));
			player.setHealth(player.getMaxHealth());
			player.setExperienceLevels(5);
			player.invulnerableTime = 0;
			player.hurtServer(level, level.damageSources().magic(), 4.0F);
			check(player.experienceLevel == 5 && Math.abs(player.getHealth() - (player.getMaxHealth() - 4)) < 1e-3,
					"un coup normal touche la vie : niveau " + player.experienceLevel + ", vie " + player.getHealth());
			player.invulnerableTime = 0;
			player.hurtServer(level, level.damageSources().magic(), 30.0F);
			check(player.isAlive() && player.experienceLevel == 4 && Math.abs(player.getHealth() - (player.getMaxHealth() - 4)) < 1e-3,
					"coup mortel : −1 niveau, vie inchangée ; trouvé niveau " + player.experienceLevel + ", vie " + player.getHealth());
			check(player.getItemBySlot(EquipmentSlot.CHEST).get(ReinforceContent.REINFORCEMENT).secretProgress() == 1,
					"la progression compte les morts évitées");
			player.setExperienceLevels(0);
			player.invulnerableTime = 0;
			player.hurtServer(level, level.damageSources().magic(), 30.0F);
			check(player.isDeadOrDying(), "sans niveau, le coup mortel doit tuer");
			player.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(
					net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
		});
		context.waitTicks(30);
		server.runCommand("kill @e[type=item]");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.isAlive(), "le joueur doit être réapparu");
			player.getInventory().clearContent();
		});
		context.waitTicks(10);
		LOGGER.info("[mcextended-test] Immortel OK");
	}

	/** Désintégrateur : l'obsidienne se casse d'un coup (même à la vraie casse), pas la bedrock. */
	private void testDisintegrator(TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			BlockPos pos = player.blockPosition().relative(Direction.SOUTH, 2);
			level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
			float normal = level.getBlockState(pos).getDestroyProgress(player, level, pos);
			check(normal < 0.1F, "sans le secret, l'obsidienne est longue à casser : " + normal);
			player.setItemInHand(InteractionHand.MAIN_HAND, secretItem(Items.WOODEN_PICKAXE, ReinforceSecret.DESINTEGRATEUR));
			float fast = level.getBlockState(pos).getDestroyProgress(player, level, pos);
			check(fast >= 1.0F, "Désintégrateur : l'obsidienne doit casser d'un coup, trouvé " + fast);
			float bedrock = Blocks.BEDROCK.defaultBlockState().getDestroyProgress(player, level, pos);
			check(bedrock <= 0.0F, "la bedrock ne doit pas casser : " + bedrock);
			check(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "l'obsidienne doit être cassée");
			check(player.getMainHandItem().get(ReinforceContent.REINFORCEMENT).secretProgress() == 1, "1 bloc cassé doit compter");
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Désintégrateur OK");
	}

	/** Couronne : un zombie ne vise pas le porteur, puis le vise après un coup. */
	private void testCrown(ClientGameTestContext context, TestServerContext server) {
		Zombie[] zombie = new Zombie[1];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setItemSlot(EquipmentSlot.HEAD, secretItem(Items.IRON_HELMET, ReinforceSecret.COURONNE));
			zombie[0] = spawnZombie(player, Direction.EAST, 3, false);
		});
		context.waitTicks(40);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(zombie[0].getTarget() != player, "le zombie ne doit pas viser le porteur de la Couronne tout seul");
			zombie[0].setTarget(player);
			check(zombie[0].getTarget() == null, "Couronne : le zombie ne doit pas pouvoir viser le joueur");
			player.attack(zombie[0]);
			zombie[0].setTarget(player);
			check(zombie[0].getTarget() == player, "après un coup, le zombie doit de nouveau viser le joueur");
			zombie[0].discard();
			player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Couronne des ténèbres OK");
	}

	/** Collecteur d'âmes : 3 kills = 3 tirs de 5 dégâts, un petit délai entre deux tirs. */
	private void testSoulCollector(ClientGameTestContext context, TestServerContext server) {
		Zombie[] zombies = new Zombie[4];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setItemInHand(InteractionHand.MAIN_HAND, secretItem(Items.DIAMOND_SWORD, ReinforceSecret.COLLECTEUR));
			for (int i = 0; i < 3; i++) {
				zombies[i] = spawnZombie(player, Direction.WEST, 2 + i, true);
			}
			zombies[3] = spawnZombie(player, Direction.EAST, 5, true);
		});
		context.waitTicks(25);
		float[] before = new float[1];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			for (int i = 0; i < 3; i++) {
				zombies[i].hurtServer(level, level.damageSources().playerAttack(player), 1000.0F);
			}
			Reinforcement r = player.getMainHandItem().get(ReinforceContent.REINFORCEMENT);
			check(r.souls() == 3 && r.secretProgress() == 3, "3 monstres tués = 3 âmes : " + r);
			player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, zombies[3].position().add(0, 1.0, 0));
			before[0] = zombies[3].getHealth();
			player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
			player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
			check(player.getMainHandItem().get(ReinforceContent.REINFORCEMENT).souls() == 2, "deux clics trop rapprochés = un seul tir");
		});
		for (int shot = 0; shot < 3; shot++) {
			context.waitTicks(SecretPowers.SHOT_COOLDOWN + 2);
			server.runOnServer(mc -> {
				ServerPlayer player = player(mc);
				player.gameMode.useItem(player, (ServerLevel) player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
			});
		}
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			float lost = before[0] - zombies[3].getHealth();
			check(Math.abs(lost - 3 * SecretPowers.SHOT_DAMAGE) < 1e-3, "3 tirs de 5 dégâts attendus (rien sans âme), trouvé " + lost);
			check(player.getMainHandItem().get(ReinforceContent.REINFORCEMENT).souls() == 0, "les 3 âmes doivent être tirées");
			zombies[3].discard();
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		LOGGER.info("[mcextended-test] Collecteur d'âmes OK");
	}

	/** Élan : +75 % après 5 s de sprint (vraies touches), marche d'un bloc montée, un coup retire la moitié. */
	private void testMomentum(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setItemSlot(EquipmentSlot.LEGS, secretItem(Items.IRON_LEGGINGS, ReinforceSecret.ELAN));
			player.getFoodData().setFoodLevel(20);
		});
		context.runOnClient(mc -> mc.player.setYRot(0));
		context.waitTicks(5);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(110);
		double[] startY = new double[1];
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(player.isSprinting(), "le joueur doit sprinter");
			double bonus = SecretPowers.elanAmount(player);
			check(Math.abs(bonus - SecretPowers.ELAN_MAX) < 1e-6, "Élan : +75 % après 5 s de sprint, trouvé " + bonus);
			check(player.getAttribute(Attributes.STEP_HEIGHT).hasModifier(SecretPowers.ELAN_STEP_MODIFIER), "plein élan : marches d'un bloc");
			// Une marche d'un bloc devant le joueur (il court vers le sud).
			ServerLevel level = (ServerLevel) player.level();
			BlockPos front = player.blockPosition().relative(Direction.SOUTH, 4);
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = 0; dz < 16; dz++) {
					level.setBlockAndUpdate(front.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
				}
			}
			startY[0] = player.getY();
		});
		context.waitTicks(12);
		double climbed = context.computeOnClient(mc -> mc.player.getY()) - startY[0];
		check(climbed > 0.9, "plein élan : la marche d'un bloc doit être montée sans sauter, monté de " + fmt(climbed));
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			ServerLevel level = (ServerLevel) player.level();
			player.invulnerableTime = 0;
			player.hurtServer(level, level.damageSources().magic(), 1.0F);
		});
		context.waitTicks(1);
		server.runOnServer(mc -> {
			double now = SecretPowers.elanAmount(player(mc));
			check(now > 0.3 && now < 0.45, "un coup doit retirer la moitié de l'élan, trouvé " + now);
		});
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		context.waitTicks(10);
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			check(SecretPowers.elanAmount(player) == 0, "plus de bonus sans sprint");
			check(!player.getAttribute(Attributes.STEP_HEIGHT).hasModifier(SecretPowers.ELAN_STEP_MODIFIER), "plus de marches d'un bloc");
			player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
			player.setHealth(player.getMaxHealth());
		});
		LOGGER.info("[mcextended-test] Élan OK (+75 %, marche montée de {} bloc)", fmt(climbed));
	}

	/** Propulseur : maintenir saut fait monter bien plus haut qu'un saut. */
	private void testJetpack(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(mc -> player(mc).setItemSlot(EquipmentSlot.FEET, secretItem(Items.IRON_BOOTS, ReinforceSecret.PROPULSEUR)));
		context.waitTicks(10);
		double startY = context.computeOnClient(mc -> mc.player.getY());
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(30);
		double height = context.computeOnClient(mc -> mc.player.getY()) - startY;
		boolean bar = context.computeOnClient(mc -> SecretPowersClient.showsJetpackBar());
		context.getInput().releaseKey(options -> options.keyJump);
		check(bar, "la barre rouge du vol doit remplacer la barre d'XP pendant le vol");
		check(height > 3.0, "Propulseur : le joueur doit monter de plus de 3 blocs, trouvé " + fmt(height));
		context.waitTicks(80);
		check(!context.computeOnClient(mc -> SecretPowersClient.showsJetpackBar()), "au sol, la barre d'XP normale doit revenir");
		server.runOnServer(mc -> {
			ServerPlayer player = player(mc);
			player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			player.setHealth(player.getMaxHealth());
		});
		LOGGER.info("[mcextended-test] Propulseur OK (monté de {} blocs en 1,5 s)", fmt(height));
	}

	/** L'infobulle : nom corrompu, quelques lettres dévoilées à mi-chemin, puis tout révélé par la commande. */
	private void testSecretTooltip(ClientGameTestContext context, TestServerContext server) {
		int[] hidden = context.computeOnClient(mc -> {
			ItemStack stack = secretItem(Items.DIAMOND_CHESTPLATE, ReinforceSecret.IMMORTEL);
			int start = obfuscated(secretTooltipLine(mc, stack));
			Reinforcement r = stack.get(ReinforceContent.REINFORCEMENT);
			stack.set(ReinforceContent.REINFORCEMENT, r.withSecretProgress(ReinforceSecret.IMMORTEL.goal / 2));
			return new int[] {start, obfuscated(secretTooltipLine(mc, stack))};
		});
		String name = context.computeOnClient(mc -> Component.translatable(ReinforceSecret.IMMORTEL.translationKey()).getString());
		check(hidden[0] == name.replace(" ", "").length(), "au départ, seulement le nom corrompu (pas plus large que lui) : " + hidden[0]);
		check(hidden[0] - hidden[1] == name.length() / 2, "à mi-chemin, la moitié du nom doit être dévoilée : " + hidden[0] + " → " + hidden[1]);
		server.runOnServer(mc -> player(mc).setItemInHand(InteractionHand.MAIN_HAND, secretItem(Items.DIAMOND_CHESTPLATE, ReinforceSecret.IMMORTEL)));
		server.runCommand("execute as @p run renforcement reveler");
		context.waitTicks(5);
		Component line = context.computeOnClient(mc -> secretTooltipLine(mc, mc.player.getMainHandItem()));
		check(obfuscated(line) == 0 && line.getString().contains(name), "après /renforcement reveler, le nom doit être lisible : " + line.getString());
		List<String> tooltip = context.computeOnClient(mc -> mc.player.getMainHandItem().getTooltipLines(Item.TooltipContext.of(mc.level), mc.player,
				TooltipFlag.NORMAL).stream().map(Component::getString).toList());
		String description = context.computeOnClient(mc -> Component.translatable(ReinforceSecret.IMMORTEL.translationKey() + ".desc").getString());
		String joined = String.join(" ", tooltip.subList(3, tooltip.size())).replaceAll("\\s+", " ");
		check(joined.contains(description), "la description doit suivre le nom : " + tooltip);
		check(tooltip.get(3).strip().length() <= 30 && description.startsWith(tooltip.get(3).strip()),
				"la description doit être coupée en lignes courtes : " + tooltip.get(3));
		server.runOnServer(mc -> player(mc).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		LOGGER.info("[mcextended-test] Infobulle du secret OK : {}", line.getString());
	}

	/** Aile d'ange : reculer freine doucement, jamais sous une vitesse de plané lente. */
	private void testAngelBrake(ClientGameTestContext context) {
		double[] speeds = context.computeOnClient(mc -> {
			mc.player.setDeltaMovement(2.0, 0, 0);
			for (int i = 0; i < 5; i++) {
				SecretPowers.angelBrake(mc.player);
			}
			double after5 = mc.player.getDeltaMovement().length();
			for (int i = 0; i < 100; i++) {
				SecretPowers.angelBrake(mc.player);
			}
			double end = mc.player.getDeltaMovement().length();
			mc.player.setDeltaMovement(0, 0, 0);
			return new double[] {after5, end};
		});
		check(speeds[0] < 1.5 && speeds[0] > 1.2, "5 ticks de freinage doivent ralentir doucement : " + speeds[0]);
		check(Math.abs(speeds[1] - SecretPowers.BRAKE_MIN_SPEED) < 1e-3, "le freinage s'arrête à une vitesse de plané lente : " + speeds[1]);
		LOGGER.info("[mcextended-test] Aile d'ange (freinage) OK");
	}

	/** La ligne du secret dans l'infobulle (juste sous la ligne du grade). */
	private static Component secretTooltipLine(net.minecraft.client.Minecraft mc, ItemStack stack) {
		return stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL).get(2);
	}

	/** Nombre de caractères (hors espaces) écrits en texte corrompu. */
	private static int obfuscated(Component line) {
		int[] count = new int[1];
		line.visit((style, text) -> {
			if (style.isObfuscated()) {
				count[0] += (int) text.chars().filter(c -> c != ' ').count();
			}
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return count[0];
	}

	private static ItemStack secretItem(Item item, ReinforceSecret secret) {
		ItemStack stack = new ItemStack(item);
		ReinforceContent.apply(stack, Reinforcement.of(ReinforceGrade.UNIQUE, List.of()).withSecret(secret));
		return stack;
	}

	private static Zombie spawnZombie(ServerPlayer player, Direction direction, int distance, boolean noAi) {
		ServerLevel level = (ServerLevel) player.level();
		BlockPos pos = player.blockPosition().relative(direction, distance);
		Zombie zombie = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
		zombie.snapTo(pos.getX() + 0.5, player.getY(), pos.getZ() + 0.5, 0, 0);
		zombie.setNoAi(noAi);
		zombie.setPersistenceRequired();
		level.addFreshEntity(zombie);
		return zombie;
	}

	// ------------------------------------------------------------------

	private static ItemStack reinforced(Item item, ReinforceGrade grade, ReinforceEffect... effects) {
		ItemStack stack = new ItemStack(item);
		ReinforceContent.apply(stack, Reinforcement.of(grade, List.of(effects)));
		return stack;
	}

	private static BlockPos anvilPos(ServerPlayer player) {
		return player.blockPosition().relative(Direction.NORTH, 2);
	}

	private static ServerPlayer player(MinecraftServer mc) {
		return mc.getPlayerList().getPlayers().getFirst();
	}

	private static double pct(int part, int total) {
		return total == 0 ? 0 : part * 100.0 / total;
	}

	/** Écart permis (en points de pour cent) : 4 écarts-types du hasard, plus 0,5 point de marge. */
	private static double tol(double wantedPct, int total) {
		double p = wantedPct / 100.0;
		return 4 * Math.sqrt(p * (1 - p) / total) * 100 + 0.5;
	}

	private static String fmt(double value) {
		return String.format(java.util.Locale.ROOT, "%.2f", value);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
