package com.mcextended.cage;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * La cage récupérée posée : un générateur au monstre fixé, qui puise dans sa réserve à chaque apparition.
 * ACTIVE = réserve non vide (texture normale) ; sinon la cage paraît éteinte (texture sombre et rouillée).
 */
public class RecoveredSpawnerBlock extends BaseEntityBlock {
	public static final MapCodec<RecoveredSpawnerBlock> CODEC = simpleCodec(RecoveredSpawnerBlock::new);
	public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

	public RecoveredSpawnerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(ACTIVE);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new RecoveredSpawnerBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, CageContent.BLOCK_ENTITY,
				level.isClientSide() ? RecoveredSpawnerBlockEntity::clientTick : RecoveredSpawnerBlockEntity::serverTick);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		CageData data = stack.get(CageContent.CAGE_DATA);
		if (!level.isClientSide() && data != null && level.getBlockEntity(pos) instanceof RecoveredSpawnerBlockEntity cage) {
			cage.load(data);
		}
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		AwakeningElixir elixir = AwakeningElixir.of(stack);
		if (elixir != null) {
			if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RecoveredSpawnerBlockEntity cage) {
				pour(cage, elixir, (ServerLevel) level, pos, player, hand, stack);
			}
			return InteractionResult.SUCCESS;
		}
		if (stack.getItem() instanceof SpawnEggItem) {
			// Le monstre d'une cage récupérée est fixé pour toujours.
			if (!level.isClientSide()) {
				player.displayClientMessage(Component.translatable("mcextended.recovered_spawner.locked").withStyle(ChatFormatting.RED), true);
			}
			return InteractionResult.FAIL;
		}
		return InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide() && level.getBlockEntity(pos) instanceof RecoveredSpawnerBlockEntity cage) {
			player.displayClientMessage(reserveMessage(cage.reserve()), true);
		}
		return InteractionResult.SUCCESS;
	}

	/** Verse un élixir dans la cage : recharge plafonnée, fiole vide rendue, gerbe de sa couleur. */
	private static void pour(RecoveredSpawnerBlockEntity cage, AwakeningElixir elixir, ServerLevel level, BlockPos pos, Player player,
			InteractionHand hand, ItemStack stack) {
		if (cage.reserve() >= CageContent.MAX_RESERVE) {
			player.displayClientMessage(Component.translatable("mcextended.recovered_spawner.full").withStyle(ChatFormatting.YELLOW), true);
			return;
		}
		cage.addReserve(elixir);
		player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
		level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
		ColorParticleOption particle = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, elixir.argb());
		level.sendParticles(particle, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 50, 0.4, 0.4, 0.4, 1.0);
		level.sendParticles(particle, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 25, 0.15, 0.6, 0.15, 1.0);
		player.displayClientMessage(reserveMessage(cage.reserve()), true);
	}

	public static Component reserveMessage(int reserve) {
		return Component.translatable("mcextended.recovered_spawner.reserve", reserve, CageContent.MAX_RESERVE)
				.withStyle(reserve > 0 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY);
	}

	@Override
	protected void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean dropExperience) {
		super.spawnAfterBreak(state, level, pos, tool, dropExperience);
		// Comme un générateur vanilla : de l'expérience sans Toucher de soie.
		if (dropExperience) {
			tryDropExperience(level, pos, tool, UniformInt.of(15, 43));
		}
	}
}
