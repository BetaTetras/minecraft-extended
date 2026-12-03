package com.mcextended.cooking;

import com.mcextended.drink.Drink;
import com.mcextended.drink.DrinkContent;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * La marmite : un chaudron d'eau dans lequel on a mis au moins un aliment. Elle cuit si une source de chaleur
 * est juste en dessous (feu de camp allumé, feu, bloc de magma, lave), puis se sert au bol.
 * {@code level} = bols restants (3 au départ), {@code quality} = niveau de la soupe une fois cuite.
 */
public class SoupCauldronBlock extends LayeredCauldronBlock implements EntityBlock {
	public static final MapCodec<LayeredCauldronBlock> CODEC = Block.<LayeredCauldronBlock>simpleCodec(SoupCauldronBlock::new);
	public static final BooleanProperty COOKED = BooleanProperty.create("cooked");
	public static final IntegerProperty QUALITY = IntegerProperty.create("quality", 0, Soup.Quality.values().length - 1);

	public SoupCauldronBlock(Properties properties) {
		super(Biome.Precipitation.NONE, CauldronInteraction.EMPTY, properties);
		registerDefaultState(stateDefinition.any().setValue(LEVEL, 3).setValue(COOKED, false).setValue(QUALITY, 0));
	}

	@Override
	public MapCodec<LayeredCauldronBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(COOKED, QUALITY);
	}

	/** Une source de chaleur juste sous le chaudron. */
	public static boolean isHeated(Level level, BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		if (below.is(BlockTags.CAMPFIRES)) {
			return below.getValue(CampfireBlock.LIT);
		}
		return below.is(BlockTags.FIRE) || below.is(Blocks.MAGMA_BLOCK) || below.getFluidState().is(FluidTags.LAVA);
	}

	/** Premier ingrédient dans un chaudron d'eau plein : il devient une marmite. */
	public static InteractionResult startSoup(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		level.setBlockAndUpdate(pos, CookingContent.SOUP_CAULDRON.defaultBlockState());
		if (level.getBlockEntity(pos) instanceof SoupCauldronBlockEntity entity) {
			addIngredient(level, pos, player, hand, stack, entity);
		}
		return InteractionResult.SUCCESS;
	}

	private static void addIngredient(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack stack, SoupCauldronBlockEntity entity) {
		entity.add(stack);
		consumeIngredient(player, hand, stack);
		level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4F, 1.2F);
		level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
	}

	/** Retire un ingrédient de la main du joueur et lui rend son récipient (fiole, bol, seau). */
	public static void consumeIngredient(Player player, InteractionHand hand, ItemStack stack) {
		if (player.hasInfiniteMaterials()) {
			return;
		}
		UseRemainder remainder = stack.get(DataComponents.USE_REMAINDER);
		stack.shrink(1);
		if (remainder != null) {
			ItemStack back = remainder.convertInto().copy();
			if (stack.isEmpty()) {
				player.setItemInHand(hand, back);
			} else if (!player.getInventory().add(back)) {
				player.drop(back, false);
			}
		}
	}

	/** Sert un bol ou une bouteille : un tiers de la marmite en moins. */
	private static void serve(Level level, BlockPos pos, BlockState state, Player player, InteractionHand hand, ItemStack container, ItemStack filled) {
		player.setItemInHand(hand, ItemUtils.createFilledResult(container, player, filled));
		int left = state.getValue(LEVEL) - 1;
		level.setBlockAndUpdate(pos, left == 0 ? Blocks.CAULDRON.defaultBlockState() : state.setValue(LEVEL, left));
		level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 0.8F);
		level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof SoupCauldronBlockEntity entity)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		boolean cooked = state.getValue(COOKED);
		if (stack.is(Items.BOWL)) {
			if (!cooked || entity.result() == null) {
				message(player, "mcextended.soup_cauldron.not_cooked");
				return InteractionResult.FAIL;
			}
			if (!level.isClientSide()) {
				serve(level, pos, state, player, hand, stack, Soup.bowl(entity.result(), level.getRandom()));
			}
			return InteractionResult.SUCCESS;
		}
		// Une bouteille au lieu d'un bol : boisson chaude, si les ingrédients en forment une.
		if (stack.is(Items.GLASS_BOTTLE)) {
			if (!cooked) {
				message(player, "mcextended.soup_cauldron.not_cooked");
				return InteractionResult.FAIL;
			}
			if (!level.isClientSide()) {
				Drink drink = Drink.match(Drink.Maker.CAULDRON, entity.ingredients());
				if (drink == null) {
					message(player, "mcextended.drink.cauldron.not_drink");
					return InteractionResult.FAIL;
				}
				serve(level, pos, state, player, hand, stack, new ItemStack(DrinkContent.item(drink)));
			}
			return InteractionResult.SUCCESS;
		}
		if (Soup.isIngredient(stack)) {
			if (cooked) {
				message(player, "mcextended.soup_cauldron.already_cooked");
				return InteractionResult.FAIL;
			}
			if (entity.isFull()) {
				message(player, "mcextended.soup_cauldron.full");
				return InteractionResult.FAIL;
			}
			if (!level.isClientSide()) {
				addIngredient(level, pos, player, hand, stack, entity);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	private static void message(Player player, String key) {
		if (!player.level().isClientSide()) {
			player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), true);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!isHeated(level, pos)) {
			return;
		}
		double surface = pos.getY() + getContentHeight(state);
		if (state.getValue(COOKED)) {
			if (random.nextInt(3) == 0) {
				double x = pos.getX() + 0.25 + random.nextDouble() * 0.5;
				double z = pos.getZ() + 0.25 + random.nextDouble() * 0.5;
				level.addParticle(ParticleTypes.WHITE_SMOKE, x, surface + 0.05, z, 0.0, 0.03, 0.0);
			}
		} else {
			boil(level, pos, surface, random);
		}
	}

	/**
	 * Un chaudron d'eau plein et chauffé, prêt à recevoir des ingrédients : l'eau bout.
	 * Appelé pour le chaudron d'eau vanilla (voir {@code BlockMixin}).
	 */
	public static void animateWaterCauldron(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (isReadyToBoil(state, level, pos)) {
			boil(level, pos, pos.getY() + 15.0 / 16.0, random);
		}
	}

	/** Chaudron d'eau plein avec une source de chaleur dessous : prêt à recevoir des ingrédients. */
	public static boolean isReadyToBoil(BlockState state, Level level, BlockPos pos) {
		return state.is(Blocks.WATER_CAULDRON) && state.getValue(LEVEL) == MAX_FILL_LEVEL && isHeated(level, pos);
	}

	/** Bulles qui éclatent à la surface, un peu de vapeur et le bruit des bulles. */
	private static void boil(Level level, BlockPos pos, double surface, RandomSource random) {
		int bubbles = 2 + random.nextInt(3);
		for (int i = 0; i < bubbles; i++) {
			double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
			double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
			level.addParticle(ParticleTypes.BUBBLE_POP, x, surface + 0.02, z, 0.0, 0.04, 0.0);
		}
		if (random.nextInt(2) == 0) {
			double x = pos.getX() + 0.3 + random.nextDouble() * 0.4;
			double z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
			level.addParticle(ParticleTypes.WHITE_SMOKE, x, surface + 0.05, z, 0.0, 0.04, 0.0);
		}
		if (random.nextInt(4) == 0) {
			level.playLocalSound(pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.5F, 0.9F + random.nextFloat() * 0.2F, false);
		}
	}

	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		return new ItemStack(Items.CAULDRON);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SoupCauldronBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide() || type != CookingContent.SOUP_CAULDRON_ENTITY) {
			return null;
		}
		return (BlockEntityTicker<T>) (BlockEntityTicker<SoupCauldronBlockEntity>) SoupCauldronBlockEntity::serverTick;
	}
}
