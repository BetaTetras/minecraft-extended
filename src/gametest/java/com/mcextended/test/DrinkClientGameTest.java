package com.mcextended.test;

import com.mcextended.client.DrinkClient;
import com.mcextended.cooking.Soup;
import com.mcextended.cooking.SoupCauldronBlock;
import com.mcextended.drink.Drink;
import com.mcextended.drink.DrinkContent;
import com.mcextended.drink.DrinkEffects;
import com.mcextended.drink.Drunkenness;
import com.mcextended.drink.Fermentation;
import com.mcextended.drink.FermentingBarrelBlock;
import com.mcextended.drink.Fizz;
import com.mcextended.drink.PressBlockEntity;
import com.mcextended.drink.SmoothieFruit;
import com.mcextended.meteor.MeteorContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test des boissons : fermentation, ivresse, pressoir, smoothie libre, boisson chaude de la marmite. */
public class DrinkClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("gamemode survival @a");
			server.runCommand("difficulty peaceful");
			context.waitTicks(10);
			BlockPos[] at = new BlockPos[3];
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				BlockPos base = player.blockPosition().offset(2, 3, 0);
				at[0] = base;
				at[1] = base.offset(0, 0, 2);
				at[2] = base.offset(0, 0, 4);
				level.setBlockAndUpdate(at[0], DrinkContent.BARREL.defaultBlockState());
				level.setBlockAndUpdate(at[1], DrinkContent.PRESS.defaultBlockState());
				level.setBlockAndUpdate(at[2].below(), Blocks.MAGMA_BLOCK.defaultBlockState());
				level.setBlockAndUpdate(at[2], Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
				for (String recipe : List.of("fermenting_barrel", "press")) {
					check(level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, com.mcextended.MinecraftExtended.id(recipe))).isPresent(), "recette absente : " + recipe);
				}
				testBarrel(player, level, at[0]);
				testPress(player, level, at[1]);
				testEffects(player, level);
				// Café dans la marmite : 3 fèves de cacao.
				for (int i = 0; i < 3; i++) {
					use(player, level, at[2], new ItemStack(Items.COCOA_BEANS));
				}
				check(use(player, level, at[2], new ItemStack(Items.GLASS_BOTTLE)).is(Items.GLASS_BOTTLE), "pas de café avant la cuisson");

				// Ivresse : vodka +2, puis hydromel +1.
				drink(player, DrinkContent.alcohol(Drink.WHEAT_VODKA, Fermentation.YOUNG));
				check(Drunkenness.level(player) == 2, "la vodka doit donner 2 niveaux d'ivresse");
				check(deviation(player, level) > 0.01, "ivre, les tirs doivent dévier");
			});
			context.waitTicks(30);
			check(context.computeOnClient(mc -> DrinkClient.drunkenness()) == 2, "le client doit connaître le niveau d'ivresse");
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				check(!player.hasEffect(MobEffects.NAUSEA), "pas de nausée au niveau 2");
				drink(player, DrinkContent.alcohol(Drink.MEAD, Fermentation.YOUNG));
			});
			context.waitTicks(30);
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				check(Drunkenness.level(player) == 3 && player.hasEffect(MobEffects.NAUSEA) && player.hasEffect(MobEffects.SLOWNESS), "niveau 3 : Nausée et Lenteur");
				// L'eau retire un niveau, une autre potion non.
				ItemStack water = new ItemStack(Items.POTION);
				water.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
				drink(player, water);
				check(Drunkenness.level(player) == 2, "l'eau doit retirer un niveau d'ivresse");
				forward(player.level(), Drunkenness.SOBER_TICKS);
			});
			context.waitTicks(5);
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				check(Drunkenness.level(player) == 1, "l'ivresse doit baisser d'un niveau par minute, niveau " + Drunkenness.level(player));
				// Le lait au chocolat retire l'ivresse et les effets négatifs, mais garde les bons.
				Drunkenness.add(player, 3);
				player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
				player.addEffect(new MobEffectInstance(MobEffects.SPEED, 200));
				drink(player, new ItemStack(DrinkContent.item(Drink.CHOCOLATE_MILK)));
				check(Drunkenness.level(player) == 0 && !player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.SPEED), "effet du lait au chocolat");
			});
			context.waitTicks(Soup.COOK_TICKS);
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = player.level();
				check(level.getBlockState(at[2]).getValue(SoupCauldronBlock.COOKED), "la marmite doit être cuite");
				ItemStack coffee = use(player, level, at[2], new ItemStack(Items.GLASS_BOTTLE));
				check(coffee.is(DrinkContent.item(Drink.COFFEE)), "la bouteille doit se remplir de café, obtenu " + coffee);
				check(use(player, level, at[2], new ItemStack(Items.BOWL)).is(com.mcextended.cooking.CookingContent.soupItem(Soup.Quality.CLEAR_BROTH)), "le bol doit toujours servir une soupe");
				Drunkenness.add(player, 3);
				drink(player, coffee);
				check(Drunkenness.level(player) == 1 && player.hasEffect(MobEffects.HASTE), "le café doit retirer 2 niveaux et donner Hâte");
				LOGGER.info("[mcextended-test] BOISSONS : TOUT EST PASSÉ");
			});
		}
	}

	private static void testBarrel(ServerPlayer player, ServerLevel level, BlockPos pos) {
		use(player, level, pos, new ItemStack(Items.APPLE));
		check(use(player, level, pos, new ItemStack(Items.WATER_BUCKET)).is(Items.WATER_BUCKET), "1 pomme ne suffit pas : le seau doit rester plein");
		for (int i = 0; i < 3; i++) {
			use(player, level, pos, new ItemStack(Items.APPLE));
		}
		check(use(player, level, pos, new ItemStack(Items.WATER_BUCKET)).is(Items.BUCKET), "le seau d'eau doit fermer le tonneau");
		check(level.getBlockState(pos).getValue(FermentingBarrelBlock.SEALED), "le tonneau doit être fermé");
		check(use(player, level, pos, new ItemStack(Items.GLASS_BOTTLE)).is(Items.GLASS_BOTTLE), "rien à boire avant 1 jour");
		long day = Fermentation.DAY;
		forward(level, day);
		checkQuality(use(player, level, pos, new ItemStack(Items.GLASS_BOTTLE)), Fermentation.YOUNG);
		forward(level, 2 * day);
		checkQuality(use(player, level, pos, new ItemStack(Items.GLASS_BOTTLE)), Fermentation.GOOD);
		forward(level, 4 * day);
		ItemStack aged = use(player, level, pos, new ItemStack(Items.GLASS_BOTTLE));
		checkQuality(aged, Fermentation.AGED);
		check(!level.getBlockState(pos).getValue(FermentingBarrelBlock.SEALED), "après 3 bouteilles, le tonneau doit être vide");
		MobEffectInstance young = Drink.CIDER.effects(Fermentation.YOUNG).getFirst();
		MobEffectInstance old = Drink.CIDER.effects(Fermentation.AGED).getFirst();
		check(old.getDuration() > young.getDuration() && old.getAmplifier() > young.getAmplifier(), "un cidre vieilli doit être plus long et plus fort");
		// Un breuvage secret, dans le désordre.
		List<ItemStack> secret = List.of(new ItemStack(Items.GLOW_BERRIES), new ItemStack(MeteorContent.ASTERITE_FRAGMENT), new ItemStack(Items.GLOW_BERRIES), new ItemStack(Items.HONEY_BOTTLE));
		check(Drink.match(Drink.Maker.BARREL, secret) == Drink.STAR_SAP, "la sève d'étoile doit être reconnue");
	}

	private static void testPress(ServerPlayer player, ServerLevel level, BlockPos pos) {
		use(player, level, pos, new ItemStack(Items.APPLE));
		use(player, level, pos, new ItemStack(Items.APPLE));
		ItemStack juice = use(player, level, pos, new ItemStack(Items.GLASS_BOTTLE));
		check(juice.is(DrinkContent.item(Drink.APPLE_JUICE)), "2 pommes doivent donner un jus de pomme");
		player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200));
		check(drink(player, juice).is(Items.GLASS_BOTTLE) && !player.hasEffect(MobEffects.HUNGER), "le jus de pomme doit retirer Faim et rendre la bouteille");
		// L'eau gazeuse n'accepte que de l'eau.
		ItemStack potion = new ItemStack(Items.POTION);
		potion.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HEALING));
		check(!Drink.isIngredient(Drink.Maker.PRESS, potion), "une potion de soin ne va pas dans le pressoir");
		// Smoothie libre.
		for (Item fruit : List.of(Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.SWEET_BERRIES)) {
			use(player, level, pos, new ItemStack(fruit));
		}
		ItemStack smoothie = use(player, level, pos, new ItemStack(Items.GLASS_BOTTLE));
		check(smoothie.is(DrinkContent.item(Drink.SMOOTHIE)), "des fruits mélangés doivent donner un smoothie");
		check(smoothie.get(DrinkContent.FRUITS).equals(List.of(SmoothieFruit.SWEET_BERRIES, SmoothieFruit.SWEET_BERRIES, SmoothieFruit.GLOW_BERRIES)), "le smoothie doit garder ses fruits");
		drink(player, smoothie);
		check(player.hasEffect(MobEffects.NIGHT_VISION) && player.getEffect(MobEffects.SPEED).getDuration() == 60 * 20, "les effets des fruits doivent se combiner");
		check(((PressBlockEntity) level.getBlockEntity(pos)).ingredients().isEmpty(), "le pressoir doit être vide après usage");
		player.removeAllEffects();
	}

	private static void testEffects(ServerPlayer player, ServerLevel level) {
		check(player.canFreeze(), "sans boisson, le joueur peut geler");
		drink(player, new ItemStack(DrinkContent.item(Drink.HOT_CHOCOLATE)));
		check(!player.canFreeze(), "le chocolat chaud doit empêcher de geler");
		drink(player, new ItemStack(DrinkContent.item(Drink.END_SODA)));
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		player.setXRot(-90);
		Vec3 before = player.position();
		check(player.hasEffect(DrinkEffects.FIZZY) && Fizz.jump(player) && player.position().distanceTo(before) > 1, "l'eau gazeuse de l'End doit téléporter");
		check(!Fizz.jump(player), "un saut par seconde");
		player.teleportTo(before.x, before.y, before.z);
		player.removeAllEffects();
		check(deviation(player, level) < 0.001, "sobre, les tirs doivent rester droits");
	}

	/** Écart moyen de 20 boules de neige tirées tout droit. */
	private static double deviation(ServerPlayer player, ServerLevel level) {
		double total = 0;
		for (int i = 0; i < 20; i++) {
			Snowball ball = new Snowball(level, player, new ItemStack(Items.SNOWBALL));
			ball.shoot(1, 0, 0, 1, 0);
			total += ball.getDeltaMovement().distanceTo(new Vec3(1, 0, 0));
		}
		return total / 20;
	}

	private static void checkQuality(ItemStack stack, Fermentation quality) {
		check(stack.is(DrinkContent.item(Drink.CIDER)) && stack.get(DrinkContent.QUALITY) == quality, "cidre attendu : " + quality + ", obtenu : " + stack.getComponentsPatch());
	}

	/** Avance le temps du monde. */
	private static void forward(ServerLevel level, long ticks) {
		((ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + ticks);
	}

	private static ItemStack drink(ServerPlayer player, ItemStack stack) {
		check(stack.has(DataComponents.CONSUMABLE), "doit se boire : " + stack);
		return stack.finishUsingItem(player.level(), player);
	}

	/** Clic droit avec cet objet, comme le ferait le joueur ; renvoie ce qu'il a ensuite en main. */
	private static ItemStack use(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
		if (UseBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS) {
			level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
		}
		return player.getMainHandItem();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
