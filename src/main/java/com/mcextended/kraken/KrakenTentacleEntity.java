package com.mcextended.kraken;

import com.mcextended.MinecraftExtended;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Un tentacule du Calamar géant de l'End. Il sort du vide au bord de l'île (son « pied », {@link #pivot()}),
 * attaque, puis replonge et ressort ailleurs. Les coups qu'il reçoit sont des coups sur le calamar.
 *
 * <p>L'entité elle-même n'est que la boîte de collision : elle se déplace là où on peut frapper le tentacule
 * (debout au bord, couché sur l'île après un Fouet, près du joueur qu'il agrippe). Le dessin part toujours du pied.
 *
 * <p>Ses attaques : <b>Fouet</b> (il se dresse, brille, puis s'écrase en ligne droite sur l'île), <b>Balayage</b>
 * (il passe à ras du sol d'un côté à l'autre : il faut sauter) et <b>Agrippe</b> (il attrape le joueur et le tire
 * vers le bord ; trois coups sur le tentacule le font lâcher).
 */
public class KrakenTentacleEntity extends Entity {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("tentacule_calamar"));

	public static final EntityType<KrakenTentacleEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<KrakenTentacleEntity>of(KrakenTentacleEntity::new, MobCategory.MISC)
					.sized(STANDING_WIDTH(), STANDING_HEIGHT())
					.fireImmune()
					.noSummon()
					.noLootTable()
					.clientTrackingRange(10)
					.updateInterval(1)
					.build(KEY));

	public enum Mode { HIDDEN, RISE, IDLE, WINDUP, STRIKE, DOWN, HOLD, RETRACT, DYING }

	public enum Attack { NONE, SLAM, SWEEP, GRAB }

	// --- Réglages (20 ticks = 1 seconde) ---
	/** Longueur du tentacule (10 segments de 1,3 bloc). */
	public static final double LENGTH = 13.0;
	public static final int RISE_TICKS = 25;
	public static final int RETRACT_TICKS = 18;
	/** Agrippe : arrivé au bord, il replonge en entraînant le joueur dans le vide (même profondeur que le dessin). */
	public static final int PLUNGE_TICKS = 30;
	/** Mort du calamar : les tentacules se tordent de douleur (2,25 s), puis s'effondrent dans le vide. */
	public static final int AGONY_TICKS = 45;
	public static final int DYING_TICKS = 85;
	public static final double PLUNGE_DEPTH = 18.0;
	public static final int SLAM_WINDUP = 32;
	public static final int SLAM_STRIKE = 6;
	/** Après le Fouet, il reste couché sur l'île : c'est le bon moment pour le frapper. */
	public static final int SLAM_DOWN = 45;
	public static final int SWEEP_WINDUP = 28;
	public static final int SWEEP_STRIKE = 22;
	/** Le Balayage part de 65° d'un côté et finit à 65° de l'autre. */
	public static final float SWEEP_ANGLE = 65.0F;
	public static final int GRAB_WINDUP = 24;
	/** L'endroit visé par l'Agrippe est fixé quand il reste ce nombre de ticks d'élan : on peut encore s'écarter. */
	public static final int GRAB_LOCK = 9;
	public static final int GRAB_STRIKE = 5;
	public static final int GRAB_MAX_HOLD = 120;
	public static final int HITS_TO_RELEASE = 3;
	public static final float SLAM_DAMAGE = 12.0F;
	public static final float SWEEP_DAMAGE = 9.0F;
	public static final float GRAB_DAMAGE = 8.0F;
	/** Vitesse à laquelle il tire le joueur agrippé vers le bord (blocs par tick). */
	public static final double PULL_SPEED = 0.1;
	private static final double SLAM_HALF_WIDTH = 1.4;
	private static final double SWEEP_HALF_WIDTH = 1.1;
	/** Au-dessus de cette hauteur (pieds du joueur par rapport à l'île), le Balayage passe dessous. */
	private static final double SWEEP_JUMP = 0.85;
	public static final byte EVENT_HURT = 60;

	private static float STANDING_WIDTH() {
		return 1.5F;
	}

	private static float STANDING_HEIGHT() {
		return 7.0F;
	}

	private static final EntityDataAccessor<Integer> DATA_PARENT = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ATTACK = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_DURATION = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3fc> DATA_PIVOT = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.VECTOR3);
	/** Direction « vers le centre de l'île », en degrés (comme la rotation des entités). */
	private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.FLOAT);
	/** Décalage de la visée par rapport au centre (degrés) : direction du Fouet, début du Balayage. */
	private static final EntityDataAccessor<Float> DATA_AIM = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.FLOAT);
	/** Agrippe : l'endroit visé, puis le joueur tenu. */
	private static final EntityDataAccessor<Vector3fc> DATA_TARGET = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Integer> DATA_HELD = SynchedEntityData.defineId(KrakenTentacleEntity.class, EntityDataSerializers.INT);

	private int modeTicks;
	/** Côté client : le tick où le mode actuel a commencé (pour l'animation). */
	private int clientModeStart;
	private int clientHurtTick = -100;
	private @Nullable UUID grabTarget;
	private boolean targetLocked;
	private int grabHits;
	/** Agrippe : il replonge en emportant le joueur. */
	private boolean plunging;
	private final Set<UUID> sweepHit = new HashSet<>();
	private float speed = 1.0F;

	public KrakenTentacleEntity(EntityType<? extends KrakenTentacleEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		setNoGravity(true);
	}

	public KrakenTentacleEntity(KrakenEntity parent, Vec3 pivot, float inwardYaw) {
		this(TYPE, parent.level());
		entityData.set(DATA_PARENT, parent.getId());
		entityData.set(DATA_PIVOT, new Vector3f((float) pivot.x, (float) pivot.y, (float) pivot.z));
		entityData.set(DATA_YAW, inwardYaw);
		setPos(pivot.x, pivot.y - 1.0, pivot.z);
		setMode(Mode.HIDDEN, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_PARENT, -1);
		builder.define(DATA_MODE, Mode.HIDDEN.ordinal());
		builder.define(DATA_ATTACK, Attack.NONE.ordinal());
		builder.define(DATA_DURATION, 1);
		builder.define(DATA_PIVOT, new Vector3f());
		builder.define(DATA_YAW, 0.0F);
		builder.define(DATA_AIM, 0.0F);
		builder.define(DATA_TARGET, new Vector3f());
		builder.define(DATA_HELD, -1);
	}

	// ------------------------------------------------------------------
	// Lecture de l'état (serveur et client)
	// ------------------------------------------------------------------

	public Mode mode() {
		return Mode.values()[entityData.get(DATA_MODE)];
	}

	public Attack attack() {
		return Attack.values()[entityData.get(DATA_ATTACK)];
	}

	public Vec3 pivot() {
		Vector3fc pivot = entityData.get(DATA_PIVOT);
		return new Vec3(pivot.x(), pivot.y(), pivot.z());
	}

	public float inwardYaw() {
		return entityData.get(DATA_YAW);
	}

	public float aim() {
		return entityData.get(DATA_AIM);
	}

	public Vec3 target() {
		Vector3fc target = entityData.get(DATA_TARGET);
		return new Vec3(target.x(), target.y(), target.z());
	}

	public @Nullable Entity held() {
		int id = entityData.get(DATA_HELD);
		return id < 0 ? null : level().getEntity(id);
	}

	public @Nullable KrakenEntity parent() {
		return level().getEntity(entityData.get(DATA_PARENT)) instanceof KrakenEntity kraken ? kraken : null;
	}

	/** Avancement du mode actuel, de 0 à 1 (côté client, avec le temps partiel). */
	public float progress(float partialTick) {
		int duration = Math.max(1, entityData.get(DATA_DURATION));
		return Mth.clamp((tickCount - clientModeStart + partialTick) / duration, 0.0F, 1.0F);
	}

	/** Le tentacule vient d'être touché (flash rouge), de 1 à 0. */
	public float hurtFlash(float partialTick) {
		float t = (tickCount - clientHurtTick + partialTick) / 8.0F;
		return t < 0.0F || t > 1.0F ? 0.0F : 1.0F - t;
	}

	/** Direction horizontale (vecteur unité) pour un angle donné en degrés. */
	public static Vec3 direction(float yaw) {
		float rad = yaw * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(rad), 0.0, Mth.cos(rad));
	}

	public boolean isBusy() {
		Mode mode = mode();
		return mode != Mode.IDLE;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_MODE.equals(accessor)) {
			clientModeStart = tickCount;
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return switch (mode()) {
			case DOWN, STRIKE -> attack() == Attack.GRAB ? EntityDimensions.scalable(1.3F, 2.0F) : EntityDimensions.scalable(2.4F, 1.4F);
			case HOLD -> EntityDimensions.scalable(1.3F, 2.0F);
			default -> EntityDimensions.scalable(STANDING_WIDTH(), STANDING_HEIGHT());
		};
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_HURT) {
			clientHurtTick = tickCount;
		} else {
			super.handleEntityEvent(id);
		}
	}

	// ------------------------------------------------------------------
	// Ordres du calamar (serveur)
	// ------------------------------------------------------------------

	private void setMode(Mode mode, int duration) {
		modeTicks = 0;
		entityData.set(DATA_DURATION, Math.max(1, duration));
		entityData.set(DATA_MODE, mode.ordinal());
		refreshDimensions();
	}

	public void rise(float speed) {
		this.speed = speed;
		entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
		setMode(Mode.RISE, RISE_TICKS);
		Vec3 pivot = pivot();
		level().playSound(null, pivot.x, pivot.y, pivot.z, SoundEvents.ELDER_GUARDIAN_AMBIENT, SoundSource.HOSTILE, 1.4F, 0.6F);
	}

	public void retract() {
		plunging = false;
		release();
		// L'attaque reste connue pendant qu'il replonge : le dessin part de la pose où il était.
		setMode(Mode.RETRACT, RETRACT_TICKS);
	}

	/** Le calamar est mort : un tentacule sorti se tord puis tombe dans le vide ; un tentacule caché disparaît. */
	public void die() {
		Mode mode = mode();
		plunging = false;
		release();
		if (mode == Mode.HIDDEN || mode == Mode.RETRACT) {
			discard();
			return;
		}
		setMode(Mode.DYING, DYING_TICKS);
	}

	private void tickDying(ServerLevel level) {
		modeTicks++;
		Vec3 pivot = pivot();
		place(pivot.add(0.0, -1.0, 0.0));
		if (modeTicks < AGONY_TICKS) {
			// Il hurle et se tord.
			if (modeTicks % 9 == (getId() & 7)) {
				level.playSound(null, pivot.x, pivot.y + 6.0, pivot.z, random.nextBoolean() ? SoundEvents.GHAST_HURT : SoundEvents.ELDER_GUARDIAN_HURT,
						SoundSource.HOSTILE, 2.0F, 0.35F + random.nextFloat() * 0.2F);
			}
			if (modeTicks % 4 == 0) {
				level.sendParticles(ParticleTypes.SQUID_INK, pivot.x, pivot.y + 3.0 + random.nextDouble() * 8.0, pivot.z, 6, 0.8, 1.0, 0.8, 0.05);
			}
		} else if (modeTicks == AGONY_TICKS) {
			level.playSound(null, pivot.x, pivot.y + 4.0, pivot.z, SoundEvents.ELDER_GUARDIAN_DEATH, SoundSource.HOSTILE, 2.5F, 0.4F);
		}
		if (modeTicks >= DYING_TICKS) {
			discard();
		}
	}

	/** Agrippe : il replonge sans lâcher le joueur, qu'il emporte vers le vide. */
	private void plunge() {
		plunging = true;
		setMode(Mode.RETRACT, PLUNGE_TICKS);
		Vec3 pivot = pivot();
		level().playSound(null, pivot.x, pivot.y, pivot.z, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.0F, 0.5F);
	}

	/** Lance une attaque contre {@code target} (le tentacule doit être au repos). */
	public void startAttack(Attack attack, Player target, float speed) {
		this.speed = speed;
		Vec3 pivot = pivot();
		float toTarget = Mth.wrapDegrees(yawTo(pivot, target.position()) - inwardYaw());
		entityData.set(DATA_ATTACK, attack.ordinal());
		switch (attack) {
			case SLAM -> {
				entityData.set(DATA_AIM, Mth.clamp(toTarget, -50.0F, 50.0F));
				setMode(Mode.WINDUP, scaled(SLAM_WINDUP));
			}
			case SWEEP -> {
				// Il part du côté opposé au joueur, pour que le passage le traverse.
				entityData.set(DATA_AIM, toTarget >= 0.0F ? -SWEEP_ANGLE : SWEEP_ANGLE);
				sweepHit.clear();
				setMode(Mode.WINDUP, scaled(SWEEP_WINDUP));
			}
			case GRAB -> {
				grabTarget = target.getUUID();
				targetLocked = false;
				grabHits = 0;
				setTarget(target.position());
				entityData.set(DATA_AIM, toTarget);
				setMode(Mode.WINDUP, scaled(GRAB_WINDUP));
			}
			default -> {
			}
		}
		level().playSound(null, pivot.x, pivot.y + 4.0, pivot.z, SoundEvents.ELDER_GUARDIAN_HURT, SoundSource.HOSTILE, 1.2F, 0.5F);
	}

	private int scaled(int ticks) {
		return Math.max(4, Math.round(ticks * speed));
	}

	private void setTarget(Vec3 pos) {
		entityData.set(DATA_TARGET, new Vector3f((float) pos.x, (float) pos.y, (float) pos.z));
	}

	private static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
	}

	// ------------------------------------------------------------------
	// Tick
	// ------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		KrakenEntity parent = parent();
		if (level().isClientSide()) {
			return;
		}
		if (mode() != Mode.DYING && (parent == null || parent.isRemoved())) {
			if (tickCount > 5) {
				release();
				discard();
			}
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (mode() == Mode.DYING) {
			tickDying(level);
			return;
		}
		modeTicks++;
		int duration = entityData.get(DATA_DURATION);
		Vec3 pivot = pivot();
		switch (mode()) {
			case HIDDEN -> place(pivot.add(0.0, -1.0, 0.0));
			case RISE -> {
				place(pivot.add(0.0, -1.0, 0.0));
				if (modeTicks % 3 == 0) {
					level.sendParticles(ParticleTypes.REVERSE_PORTAL, pivot.x, pivot.y - 1.0, pivot.z, 12, 0.6, 1.0, 0.6, 0.05);
				}
				if (modeTicks >= duration) {
					setMode(Mode.IDLE, 1);
				}
			}
			case IDLE -> place(pivot.add(0.0, -1.0, 0.0));
			case WINDUP -> tickWindup(level, parent, pivot, duration);
			case STRIKE -> tickStrike(level, parent, pivot, duration);
			case DOWN -> {
				if (modeTicks >= duration) {
					retract();
				}
			}
			case HOLD -> tickHold(level, parent, pivot);
			case RETRACT -> {
				place(pivot.add(0.0, -1.0, 0.0));
				if (plunging) {
					tickPlunge(level, pivot);
				}
				if (modeTicks >= duration) {
					// Il ressort ailleurs autour de l'île.
					parent.moveTentacle(this);
					entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
					setMode(Mode.HIDDEN, 1);
				}
			}
		}
	}

	private void place(Vec3 pos) {
		setOldPos();
		setPos(pos.x, pos.y, pos.z);
	}

	private void tickWindup(ServerLevel level, KrakenEntity parent, Vec3 pivot, int duration) {
		place(pivot.add(0.0, -1.0, 0.0));
		Attack attack = attack();
		float yaw = inwardYaw() + aim();
		Vec3 dir = direction(yaw);
		double surface = parent.surfaceY();
		// Le geste qui annonce l'attaque : des particules sur la zone qui va être frappée.
		if (attack == Attack.SLAM && modeTicks % 2 == 0) {
			for (int i = 0; i < 6; i++) {
				double along = random.nextDouble() * LENGTH;
				Vec3 at = pivot.add(dir.scale(along));
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, surface + 0.1, at.z, 1, 0.5, 0.0, 0.5, 0.0);
			}
		} else if (attack == Attack.SWEEP && modeTicks % 2 == 0) {
			level.sendParticles(ParticleTypes.PORTAL, pivot.x + dir.x * 2.0, surface + 0.6, pivot.z + dir.z * 2.0, 10, 0.4, 0.3, 0.4, 0.3);
		} else if (attack == Attack.GRAB) {
			Player target = grabTarget();
			if (!targetLocked) {
				if (target != null) {
					setTarget(target.position());
					entityData.set(DATA_AIM, Mth.wrapDegrees(yawTo(pivot, target.position()) - inwardYaw()));
				}
				if (duration - modeTicks <= scaled(GRAB_LOCK)) {
					targetLocked = true;
				}
			}
			if (targetLocked && modeTicks % 2 == 0) {
				Vec3 at = target();
				for (int i = 0; i < 8; i++) {
					double a = random.nextDouble() * Mth.TWO_PI;
					level.sendParticles(ParticleTypes.WITCH, at.x + Math.cos(a) * 1.2, at.y + 0.1, at.z + Math.sin(a) * 1.2, 1, 0, 0, 0, 0);
				}
			}
		}
		if (modeTicks >= duration) {
			switch (attack) {
				case SLAM -> setMode(Mode.STRIKE, SLAM_STRIKE);
				case SWEEP -> {
					setMode(Mode.STRIKE, scaled(SWEEP_STRIKE));
					level.playSound(null, pivot.x, pivot.y, pivot.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 2.0F, 0.4F);
				}
				case GRAB -> setMode(Mode.STRIKE, GRAB_STRIKE);
				default -> retract();
			}
		}
	}

	private void tickStrike(ServerLevel level, KrakenEntity parent, Vec3 pivot, int duration) {
		Attack attack = attack();
		double surface = parent.surfaceY();
		switch (attack) {
			case SLAM -> {
				Vec3 dir = direction(inwardYaw() + aim());
				Vec3 mid = pivot.add(dir.scale(LENGTH * 0.45));
				place(new Vec3(mid.x, surface, mid.z));
				if (modeTicks >= duration) {
					slamImpact(level, parent, pivot, dir, surface);
					setMode(Mode.DOWN, scaled(SLAM_DOWN));
				}
			}
			case SWEEP -> {
				float t = Math.min(1.0F, (float) modeTicks / duration);
				float yaw = inwardYaw() + Mth.lerp(t, aim(), -aim());
				Vec3 dir = direction(yaw);
				Vec3 mid = pivot.add(dir.scale(LENGTH * 0.45));
				place(new Vec3(mid.x, surface, mid.z));
				sweepHits(level, parent, pivot, dir, yaw, surface);
				if (modeTicks >= duration) {
					retract();
				}
			}
			case GRAB -> {
				Vec3 at = target();
				place(at.add(direction(inwardYaw() + aim()).scale(-1.2)));
				if (modeTicks >= duration) {
					Player target = grabTarget();
					if (target != null && target.isAlive() && horizontalDistance(target.position(), at) < 1.7 && Math.abs(target.getY() - at.y) < 2.0) {
						target.hurtServer(level, level.damageSources().mobAttack(parent), GRAB_DAMAGE);
						target.setDeltaMovement(Vec3.ZERO);
						target.hurtMarked = true;
						entityData.set(DATA_HELD, target.getId());
						setMode(Mode.HOLD, GRAB_MAX_HOLD);
						level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SLIME_ATTACK, SoundSource.HOSTILE, 1.5F, 0.5F);
					} else {
						retract();
					}
				}
			}
			default -> retract();
		}
	}

	private void slamImpact(ServerLevel level, KrakenEntity parent, Vec3 pivot, Vec3 dir, double surface) {
		level.playSound(null, pivot.x + dir.x * 5.0, surface, pivot.z + dir.z * 5.0, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.0F, 1.4F);
		for (int i = 0; i < 12; i++) {
			Vec3 at = pivot.add(dir.scale(i));
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, surface + 0.3, at.z, 1, 0.2, 0.0, 0.2, 0.0);
		}
		for (Player player : parent.fighters()) {
			Vec3 rel = player.position().subtract(pivot);
			double along = rel.x * dir.x + rel.z * dir.z;
			double side = Math.abs(rel.x * dir.z - rel.z * dir.x);
			double above = player.getY() - surface;
			if (along >= -0.5 && along <= LENGTH && side <= SLAM_HALF_WIDTH && above > -1.0 && above < 2.5) {
				if (player.hurtServer(level, level.damageSources().mobAttack(parent), SLAM_DAMAGE)) {
					// Le recul normal viendrait du calamar caché sous l'île (vers le vide) : on le remplace.
					player.setDeltaMovement(0.0, 0.35, 0.0);
					player.hurtMarked = true;
				}
			}
		}
	}

	private void sweepHits(ServerLevel level, KrakenEntity parent, Vec3 pivot, Vec3 dir, float yaw, double surface) {
		for (Player player : parent.fighters()) {
			if (sweepHit.contains(player.getUUID())) {
				continue;
			}
			Vec3 rel = player.position().subtract(pivot);
			double along = rel.x * dir.x + rel.z * dir.z;
			double side = Math.abs(rel.x * dir.z - rel.z * dir.x);
			double above = player.getY() - surface;
			if (along >= 0.0 && along <= LENGTH + 0.5 && side <= SWEEP_HALF_WIDTH && above > -1.0 && above < SWEEP_JUMP) {
				sweepHit.add(player.getUUID());
				if (player.hurtServer(level, level.damageSources().mobAttack(parent), SWEEP_DAMAGE)) {
					// Projeté dans le sens du balayage.
					float sign = Math.signum(-aim());
					Vec3 push = direction(yaw + 90.0F * sign).scale(0.6);
					player.setDeltaMovement(push.x, 0.3, push.z);
					player.hurtMarked = true;
				}
			}
		}
	}

	private void tickHold(ServerLevel level, KrakenEntity parent, Vec3 pivot) {
		Entity held = held();
		if (!(held instanceof Player player) || !player.isAlive() || player.level() != level || modeTicks > GRAB_MAX_HOLD) {
			retract();
			return;
		}
		Vec3 toPivot = new Vec3(pivot.x - player.getX(), 0.0, pivot.z - player.getZ());
		double dist = toPivot.length();
		// Arrivé au bord : il plonge et emporte le joueur dans le vide.
		if (dist < 0.6) {
			plunge();
			return;
		}
		// Il traîne le joueur (déplacement imposé : marcher ne sert à rien). Un pilier sur le chemin le fait lâcher.
		Vec3 pull = toPivot.scale(PULL_SPEED / dist);
		if (!level.noCollision(player, player.getBoundingBox().move(pull.x, 0.0, pull.z))) {
			retract();
			return;
		}
		player.teleportTo(level, player.getX() + pull.x, player.getY(), player.getZ() + pull.z,
				Set.of(Relative.X_ROT, Relative.Y_ROT, Relative.DELTA_X, Relative.DELTA_Y, Relative.DELTA_Z), 0.0F, 0.0F, false);
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 5, false, false));
		setTarget(player.position());
		entityData.set(DATA_AIM, Mth.wrapDegrees(yawTo(pivot, player.position()) - inwardYaw()));
		place(player.position().add(toPivot.scale(1.2 / dist)));
		if (modeTicks % 10 == 0) {
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 0.8, player.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
		}
	}

	/** Le joueur descend avec le tentacule ; un bloc sur le chemin, ou la fin du plongeon, le fait lâcher. */
	private void tickPlunge(ServerLevel level, Vec3 pivot) {
		if (!(held() instanceof ServerPlayer player) || !player.isAlive() || player.level() != level) {
			plunging = false;
			release();
			return;
		}
		double step = PLUNGE_DEPTH / PLUNGE_TICKS;
		if (modeTicks >= entityData.get(DATA_DURATION) - 1 || !level.noCollision(player, player.getBoundingBox().move(0.0, -step, 0.0))) {
			plunging = false;
			release();
			player.setDeltaMovement(0.0, -0.8, 0.0);
			player.hurtMarked = true;
			return;
		}
		player.teleportTo(level, pivot.x, player.getY() - step, pivot.z,
				Set.of(Relative.X_ROT, Relative.Y_ROT, Relative.DELTA_X, Relative.DELTA_Y, Relative.DELTA_Z), 0.0F, 0.0F, false);
		player.resetFallDistance();
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 5, false, false));
		if (modeTicks % 4 == 0) {
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 0.8, player.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
		}
	}

	/** Lâche le joueur tenu (s'il y en a un). */
	public void release() {
		if (entityData.get(DATA_HELD) >= 0) {
			Entity held = held();
			if (held instanceof ServerPlayer player) {
				player.removeEffect(MobEffects.SLOWNESS);
			}
			entityData.set(DATA_HELD, -1);
		}
		grabTarget = null;
	}

	private @Nullable Player grabTarget() {
		return grabTarget == null ? null : level().getPlayerByUUID(grabTarget);
	}

	private static double horizontalDistance(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	// ------------------------------------------------------------------
	// Coups reçus
	// ------------------------------------------------------------------

	/** Un coup sur le tentacule est un coup sur le calamar ; trois coups font lâcher le joueur agrippé. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		KrakenEntity parent = parent();
		if (parent == null || !isPickable()) {
			return false;
		}
		boolean hurt = parent.hurtServer(level, source, amount);
		if (hurt || source.getEntity() instanceof Player) {
			level.broadcastEntityEvent(this, EVENT_HURT);
			if ((mode() == Mode.HOLD || plunging) && ++grabHits >= HITS_TO_RELEASE) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_HURT, SoundSource.HOSTILE, 1.5F, 0.8F);
				retract();
			}
		}
		return hurt;
	}

	@Override
	public boolean isPickable() {
		Mode mode = mode();
		return plunging || mode != Mode.HIDDEN && mode != Mode.RETRACT && mode != Mode.RISE && mode != Mode.DYING;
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
	public void remove(RemovalReason reason) {
		release();
		super.remove(reason);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
