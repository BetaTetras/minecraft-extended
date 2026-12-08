package com.mcextended.cage;

import com.mcextended.mixin.BaseSpawnerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Le cœur de la cage récupérée : un générateur vanilla (même portée, mêmes délais, 4 essais par vague)
 * qui ne fonctionne que tant que sa réserve n'est pas vide.
 */
public class RecoveredSpawnerBlockEntity extends BlockEntity {
	/** Sous cette part de la réserve (20 %), les particules clignotent et le monstre tourne moins vite. */
	private static final float LOW = 0.2F;
	/** La cage dont le générateur est en train de travailler (lu par le mixin du générateur). */
	private static @Nullable RecoveredSpawnerBlockEntity ticking;

	private final BaseSpawner spawner = new BaseSpawner() {
		@Override
		public void broadcastEvent(Level level, BlockPos pos, int event) {
			level.blockEvent(pos, getBlockState().getBlock(), event, 0);
		}

		@Override
		protected void setNextSpawnData(@Nullable Level level, BlockPos pos, SpawnData data) {
			super.setNextSpawnData(level, pos, data);
			if (level != null) {
				BlockState state = level.getBlockState(pos);
				level.sendBlockUpdated(pos, state, state, 4);
			}
		}
	};
	private @Nullable EntityType<?> entity;
	private int reserve;
	private int elixir;

	public RecoveredSpawnerBlockEntity(BlockPos pos, BlockState state) {
		super(CageContent.BLOCK_ENTITY, pos, state);
	}

	public BaseSpawner getSpawner() {
		return spawner;
	}

	public @Nullable EntityType<?> entityType() {
		return entity;
	}

	public int reserve() {
		return reserve;
	}

	/** Le dernier élixir versé (0 = aucun). */
	public int elixir() {
		return elixir;
	}

	/** Reprend ce que gardait l'objet (à la pose). */
	void load(CageData data) {
		entity = data.entity();
		reserve = Mth.clamp(data.reserve(), 0, CageContent.MAX_RESERVE);
		elixir = data.elixir();
		if (level != null) {
			spawner.setEntityId(entity, level, level.getRandom(), worldPosition);
		}
		changed();
	}

	void addReserve(AwakeningElixir poured) {
		reserve = Math.min(CageContent.MAX_RESERVE, reserve + poured.amount);
		elixir = poured.level;
		changed();
	}

	/** Pour les tests et les commandes : fixe la réserve directement. */
	public void setReserve(int value) {
		reserve = Mth.clamp(value, 0, CageContent.MAX_RESERVE);
		changed();
	}

	/** Une apparition a réussi : la réserve baisse ; à 0, la cage s'éteint. */
	public void spawned() {
		if (reserve <= 0) {
			return;
		}
		reserve--;
		if (reserve == 0 && level instanceof ServerLevel server) {
			server.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 1.0F);
			server.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5,
					12, 0.25, 0.25, 0.25, 0.01);
		}
		changed();
	}

	/** Enregistre, met à jour l'état (allumée ou éteinte) et prévient les joueurs proches. */
	private void changed() {
		setChanged();
		if (level == null || level.isClientSide()) {
			return;
		}
		BlockState state = getBlockState();
		boolean active = reserve > 0;
		if (state.getValue(RecoveredSpawnerBlock.ACTIVE) != active) {
			level.setBlock(worldPosition, state.setValue(RecoveredSpawnerBlock.ACTIVE, active), 3);
		} else {
			level.sendBlockUpdated(worldPosition, state, state, 3);
		}
	}

	/** Vrai si le générateur en train de travailler est une cage qui a encore de la réserve (sinon on n'ajoute rien). */
	public static @Nullable RecoveredSpawnerBlockEntity ticking() {
		return ticking;
	}

	public boolean hasReserve() {
		return reserve > 0;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, RecoveredSpawnerBlockEntity cage) {
		if (cage.reserve <= 0) {
			return;
		}
		ticking = cage;
		try {
			cage.spawner.serverTick((ServerLevel) level, pos);
		} finally {
			ticking = null;
		}
	}

	public static void clientTick(Level level, BlockPos pos, BlockState state, RecoveredSpawnerBlockEntity cage) {
		BaseSpawnerAccessor spin = (BaseSpawnerAccessor) cage.spawner;
		RandomSource random = level.getRandom();
		double x = pos.getX() + 0.5;
		double y = pos.getY();
		double z = pos.getZ() + 0.5;
		if (cage.reserve <= 0) {
			// Éteinte : plus de flammes, un peu de fumée grise, le monstre ne tourne plus.
			spin.mcextended$setOSpin(cage.spawner.getSpin());
			if (random.nextInt(10) == 0) {
				level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.6, y + 0.3 + random.nextDouble() * 0.5,
						z + (random.nextDouble() - 0.5) * 0.6, 0.0, 0.01, 0.0);
			}
			return;
		}
		double before = cage.spawner.getSpin();
		cage.spawner.clientTick(level, pos);
		float part = cage.reserve / (float) CageContent.MAX_RESERVE;
		boolean low = part < LOW;
		if (low) {
			// Presque vide : le monstre tourne deux fois et demie moins vite.
			double after = cage.spawner.getSpin();
			double step = after - before;
			if (step < 0) {
				step += 360.0;
			}
			spin.mcextended$setSpin(before + step * 0.4);
		}
		AwakeningElixir poured = AwakeningElixir.byLevel(cage.elixir);
		if (poured == null || !level.hasNearbyAlivePlayer(x, y + 0.5, z, 16.0)) {
			return;
		}
		long time = level.getGameTime();
		if (low && (time / 6) % 2 == 0) {
			return; // clignote
		}
		// Particules de la couleur du dernier élixir, qui montent en spirale : moins nombreuses quand la réserve baisse.
		if (random.nextFloat() > 0.25F + 0.75F * part) {
			return;
		}
		ColorParticleOption particle = ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, poured.argb());
		double height = (time % 40) / 40.0;
		for (int arm = 0; arm < 2; arm++) {
			double angle = time * 0.3 + arm * Math.PI;
			level.addParticle(particle, x + Math.cos(angle) * 0.62, y + 0.05 + height * 1.1, z + Math.sin(angle) * 0.62, 0.0, 0.02, 0.0);
		}
	}

	@Override
	public boolean triggerEvent(int event, int data) {
		return level != null && spawner.onEventTriggered(level, event) || super.triggerEvent(event, data);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		spawner.load(level, worldPosition, input);
		entity = input.getString("CageEntity").map(Identifier::tryParse).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional).orElse(null);
		reserve = input.getIntOr("Reserve", 0);
		elixir = input.getIntOr("Elixir", 0);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		spawner.save(output);
		if (entity != null) {
			output.putString("CageEntity", BuiltInRegistries.ENTITY_TYPE.getKey(entity).toString());
		}
		output.putInt("Reserve", reserve);
		output.putInt("Elixir", elixir);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = saveCustomOnly(registries);
		tag.remove("SpawnPotentials");
		return tag;
	}
}
