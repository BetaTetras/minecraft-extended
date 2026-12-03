package com.mcextended.test;

import com.mcextended.cooking.CookingContent;
import com.mcextended.cooking.SecretSoup;
import com.mcextended.cooking.Soup;
import com.mcextended.cooking.SoupCauldronBlock;
import com.mcextended.cooking.SoupCauldronBlockEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Test de la marmite : ingrédients, chaleur, cuisson, calcul de la soupe, service au bol, mauvais ingrédients. */
public class CookingClientGameTest implements FabricClientGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger("mcextended-test");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("gamemode survival @a");
			context.waitTicks(10);
			BlockPos[] pots = new BlockPos[4];
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = (ServerLevel) player.level();
				BlockPos base = player.blockPosition().offset(2, 3, 0);
				pots[0] = base; // sur un feu de camp
				pots[1] = base.offset(0, 0, 3); // sans chaleur
				pots[2] = base.offset(0, 0, -3); // sur du magma, un mauvais ingrédient
				pots[3] = base.offset(-3, 0, 0); // recette secrète : soupe de mami
				level.setBlockAndUpdate(pots[0].below(), Blocks.CAMPFIRE.defaultBlockState());
				level.setBlockAndUpdate(pots[1].below(), Blocks.STONE.defaultBlockState());
				level.setBlockAndUpdate(pots[2].below(), Blocks.MAGMA_BLOCK.defaultBlockState());
				level.setBlockAndUpdate(pots[3].below(), Blocks.MAGMA_BLOCK.defaultBlockState());
				BlockState water = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
				for (BlockPos pot : pots) {
					level.setBlockAndUpdate(pot, water);
				}

				// Un chaudron à moitié plein refuse les aliments.
				BlockPos half = base.offset(3, 0, 0);
				level.setBlockAndUpdate(half, water.setValue(LayeredCauldronBlock.LEVEL, 2));
				use(player, level, half, new ItemStack(Items.CARROT, 2));
				check(level.getBlockState(half).is(Blocks.WATER_CAULDRON), "un chaudron pas plein ne doit pas devenir une marmite");

				// Marmite 1 : 5 ingrédients différents (viande crue et pomme de terre comptent comme cuites).
				ItemStack carrots = new ItemStack(Items.CARROT, 2);
				use(player, level, pots[0], carrots);
				check(level.getBlockState(pots[0]).is(CookingContent.SOUP_CAULDRON), "le premier aliment doit changer le chaudron en marmite");
				check(carrots.getCount() == 1, "l'aliment doit être consommé");
				use(player, level, pots[0], new ItemStack(Items.POTATO));
				use(player, level, pots[0], new ItemStack(Items.BEEF));
				use(player, level, pots[0], new ItemStack(Items.BREAD));
				use(player, level, pots[0], new ItemStack(Items.MUSHROOM_STEW));
				check(player.getMainHandItem().is(Items.BOWL), "la soupe de champignons doit rendre son bol");
				ItemStack sixth = new ItemStack(Items.APPLE);
				use(player, level, pots[0], sixth);
				check(sixth.getCount() == 1 && entity(level, pots[0]).ingredients().size() == 5, "pas plus de 5 ingrédients");
				ItemStack early = new ItemStack(Items.BOWL);
				use(player, level, pots[0], early);
				check(early.is(Items.BOWL) && early.getCount() == 1, "pas de soupe avant la cuisson");

				// Marmite 2 : un ingrédient, pas de chaleur. Marmite 3 : 2 mauvais ingrédients et une carotte.
				use(player, level, pots[1], new ItemStack(Items.CARROT));
				use(player, level, pots[2], new ItemStack(Items.CARROT));
				use(player, level, pots[2], new ItemStack(Items.ROTTEN_FLESH));
				// Soupe de mami, dans le désordre : bœuf, pomme de terre, carotte, bœuf, pomme de terre.
				for (var item : java.util.List.of(Items.BEEF, Items.POTATO, Items.CARROT, Items.BEEF, Items.POTATO)) {
					use(player, level, pots[3], new ItemStack(item));
				}
				// Les ingrédients qui ne nourrissent pas sont acceptés : sucre, œuf, potion (qui rend sa fiole).
				ItemStack sugar = new ItemStack(Items.SUGAR);
				use(player, level, pots[2], sugar);
				check(sugar.isEmpty(), "le sucre doit être accepté");
				use(player, level, pots[2], new ItemStack(Items.EGG));
				use(player, level, pots[2], new ItemStack(Items.POTION));
				check(player.getMainHandItem().is(Items.GLASS_BOTTLE), "une potion doit rendre sa fiole");
				check(entity(level, pots[2]).ingredients().size() == 5, "carotte, chair, sucre, œuf et potion doivent être dans la marmite");
			});
			context.waitTicks(Soup.COOK_TICKS + 20);
			server.runOnServer(mc -> {
				ServerPlayer player = mc.getPlayerList().getPlayers().getFirst();
				ServerLevel level = (ServerLevel) player.level();
				check(level.getBlockState(pots[0]).getValue(SoupCauldronBlock.COOKED), "la soupe sur le feu de camp doit être cuite après 30 s");
				check(!level.getBlockState(pots[1]).getValue(SoupCauldronBlock.COOKED), "sans chaleur, la soupe ne doit pas cuire");
				check(entity(level, pots[1]).cookTime() == 0, "sans chaleur, la cuisson ne doit pas avancer");

				// 3 + 5 + 8 + 5 + 6 = 27 de nourriture, ×1,5 (5 ingrédients différents), ÷3 = 13,5 → 14 par bol.
				Soup.Result result = entity(level, pots[0]).result();
				check(result.nutrition() == 14, "nourriture attendue 14, obtenue " + result.nutrition());
				check(result.quality() == Soup.Quality.HEARTY_STEW, "14 de nourriture doit donner une potée copieuse");
				check(level.getBlockState(pots[0]).getValue(SoupCauldronBlock.QUALITY) == Soup.Quality.HEARTY_STEW.ordinal(), "la texture de la marmite doit suivre le niveau");
				for (int i = 3; i >= 1; i--) {
					ItemStack bowl = new ItemStack(Items.BOWL);
					use(player, level, pots[0], bowl);
					ItemStack soup = player.getMainHandItem();
					check(soup.is(CookingContent.soupItem(Soup.Quality.HEARTY_STEW)), "le bol doit se remplir de potée copieuse");
					FoodProperties food = soup.get(DataComponents.FOOD);
					check(food != null && food.nutrition() == 14, "le bol doit donner 14 de nourriture");
					check(soup.has(DataComponents.USE_REMAINDER), "manger la soupe doit rendre le bol");
					BlockState after = level.getBlockState(pots[0]);
					check(i > 1 ? after.getValue(LayeredCauldronBlock.LEVEL) == i - 1 : after.is(Blocks.CAULDRON), "chaque bol doit vider un tiers de la marmite");
				}

				// Un mauvais ingrédient : ragoût suspect à effet négatif.
				check(level.getBlockState(pots[2]).getValue(SoupCauldronBlock.COOKED), "le magma doit chauffer la marmite");
				use(player, level, pots[2], new ItemStack(Items.BOWL));
				ItemStack spoiled = player.getMainHandItem();
				check(spoiled.is(Items.SUSPICIOUS_STEW), "une soupe avec un mauvais ingrédient doit être un ragoût suspect");
				SuspiciousStewEffects effects = spoiled.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
				check(effects != null && effects.effects().size() == 1
						&& !effects.effects().getFirst().effect().value().isBeneficial(), "le ragoût suspect doit avoir un effet négatif");
				// Recette secrète : 3 + 5 + 5 + 8 + 8 = 29, ×1,3 (3 ingrédients différents), ÷3 = 12,6 → 13, et Régénération.
				check(entity(level, pots[3]).result().secret() == SecretSoup.GRANDMA, "la soupe de mami doit être reconnue");
				use(player, level, pots[3], new ItemStack(Items.BOWL));
				ItemStack grandma = player.getMainHandItem();
				check(grandma.is(CookingContent.secretSoupItem(SecretSoup.GRANDMA)), "le bol doit être une soupe de mami");
				check(grandma.get(DataComponents.FOOD).nutrition() == 13, "la soupe de mami doit donner 13 de nourriture, obtenu " + grandma.get(DataComponents.FOOD).nutrition());
				check(grandma.get(DataComponents.CONSUMABLE).onConsumeEffects().getFirst() instanceof ApplyStatusEffectsConsumeEffect apply
						&& apply.effects().getFirst().getEffect().equals(MobEffects.REGENERATION), "la soupe de mami doit donner Régénération");
				LOGGER.info("[mcextended-test] MARMITE : TOUT EST PASSÉ");
			});
		}
	}

	private static SoupCauldronBlockEntity entity(ServerLevel level, BlockPos pos) {
		return (SoupCauldronBlockEntity) level.getBlockEntity(pos);
	}

	/** Clic droit avec cet objet sur le chaudron, comme le ferait le joueur. */
	private static void use(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
		if (UseBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, hit) == net.minecraft.world.InteractionResult.PASS) {
			level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError("[mcextended-test] ÉCHEC : " + message);
		}
	}
}
