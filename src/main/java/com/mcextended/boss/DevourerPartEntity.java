package com.mcextended.boss;

import com.mcextended.MinecraftExtended;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Un morceau du corps du Dévoreur (un segment) : une boîte de collision invisible qui suit son segment et
 * renvoie tous les coups au Dévoreur. Grâce à eux, on peut le toucher sur toute la longueur de son corps.
 *
 * <p>Ils ne sont jamais sauvegardés : le Dévoreur les recrée tout seul quand il est chargé.
 */
public class DevourerPartEntity extends Entity {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("devoreur_segment"));

	/** Une boîte de 1,6 × 1,5 bloc par segment (les segments sont espacés de 0,8 bloc : le corps est couvert sans trou). */
	public static final EntityType<DevourerPartEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<DevourerPartEntity>of(DevourerPartEntity::new, MobCategory.MISC)
					.sized(1.6F, 1.5F)
					.fireImmune()
					.noSummon()
					.noLootTable()
					.clientTrackingRange(10)
					// Le client place lui-même les segments à partir du Dévoreur : pas besoin d'envoyer leur position.
					.updateInterval(Integer.MAX_VALUE)
					.build(KEY));

	private static final EntityDataAccessor<Integer> DATA_PARENT = SynchedEntityData.defineId(DevourerPartEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_INDEX = SynchedEntityData.defineId(DevourerPartEntity.class, EntityDataSerializers.INT);

	public DevourerPartEntity(EntityType<? extends DevourerPartEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		setNoGravity(true);
	}

	public DevourerPartEntity(DevourerEntity parent, int index) {
		this(TYPE, parent.level());
		entityData.set(DATA_PARENT, parent.getId());
		entityData.set(DATA_INDEX, index);
		follow(parent);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_PARENT, -1);
		builder.define(DATA_INDEX, 0);
	}

	/** Le numéro du segment (1 = juste derrière la tête). */
	public int index() {
		return entityData.get(DATA_INDEX);
	}

	public @Nullable DevourerEntity parent() {
		return level().getEntity(entityData.get(DATA_PARENT)) instanceof DevourerEntity devourer ? devourer : null;
	}

	@Override
	public void tick() {
		DevourerEntity parent = parent();
		if (parent == null || parent.isRemoved()) {
			if (!level().isClientSide() && tickCount > 5) {
				discard();
			}
			return;
		}
		follow(parent);
	}

	/** Se place sur son segment. */
	private void follow(DevourerEntity parent) {
		Vec3 joint = parent.joint(index());
		setOldPos();
		setPos(joint.x, joint.y, joint.z);
	}

	/** Un coup sur un segment est un coup sur le Dévoreur. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		DevourerEntity parent = parent();
		return parent != null && parent.hurtServer(level, source, amount);
	}

	/** On peut viser un segment (épée, flèche…), sauf quand le Dévoreur est sous terre. */
	@Override
	public boolean isPickable() {
		DevourerEntity parent = parent();
		return parent != null && parent.isAlive() && !parent.isInvisible();
	}

	@Override
	public boolean is(Entity entity) {
		return this == entity || parent() == entity;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
