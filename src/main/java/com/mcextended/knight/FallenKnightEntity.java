package com.mcextended.knight;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteManager;
import com.mcextended.elite.NemesisManager;
import com.mcextended.enchant.ChargedStrike;
import com.mcextended.enchant.Parry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Le Chevalier déchu : un fantôme de chevalier qui attend à genoux au centre de son arc en ruine.
 *
 * <p>Le combat commence quand un joueur entre dans l'arène : il se relève, un mur spectral ferme l'arène
 * (impossible d'en sortir ou de monter au-dessus) et il enchaîne des combos, chacun annoncé par un geste
 * lisible (lame levée, lueur, son) avant de frapper. Trois phases :
 * <ol>
 *   <li>100 % → 66 % : coup lourd et double taille ;</li>
 *   <li>66 % → 34 % : une partie du sol s'effondre, triple taille et ruée ; à mi-vie, 3 épées spectrales
 *   tournent autour de lui et attaquent aussi ;</li>
 *   <li>sous 34 % : les lanternes s'éteignent (obscurité), son aura se fissure, il devient enragé
 *   (+40 % de vitesse) mais prend +50 % de dégâts.</li>
 * </ol>
 * Si tous les joueurs de l'arène meurent ou partent, il retourne à genoux et retrouve toute sa vie (l'arène
 * reste abîmée). Tant qu'il est à genoux, il ne peut pas être blessé.
 */
public class FallenKnightEntity extends Monster {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("chevalier_dechu"));

	/** Corps de joueur ; la taille ×1,2 vient de l'attribut SCALE. */
	public static final EntityType<FallenKnightEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.of(FallenKnightEntity::new, MobCategory.MONSTER)
					.sized(0.6F, 1.95F)
					.eyeHeight(1.62F)
					.fireImmune()
					.clientTrackingRange(10)
					.build(KEY));

	public static final String TAG = "mcextended.fallen_knight";

	public enum State { KNEEL, RISE, FIGHT, WINDUP, STRIKE, RECOVER, STAGGER }

	public enum Combo { NONE, HEAVY, TRIPLE, DASH }

	private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(FallenKnightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_COMBO = SynchedEntityData.defineId(FallenKnightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(FallenKnightEntity.class, EntityDataSerializers.INT);
	private static final Identifier RAGE_MODIFIER = MinecraftExtended.id("fallen_knight_rage");

	// --- Réglages (20 ticks = 1 seconde) ---
	public static final float MAX_HEALTH = 400.0F;
	public static final float HEAVY_DAMAGE = 14.0F;
	public static final float[] TRIPLE_DAMAGE = {8.0F, 9.0F, 10.0F};
	public static final float DASH_DAMAGE = 11.0F;
	/** Dégâts d'une épée spectrale qui frappe. */
	public static final float SWORD_DAMAGE = 5.0F;
	public static final float PHASE_2 = 2.0F / 3.0F;
	public static final float SWORDS_AT = 0.5F;
	public static final float PHASE_3 = 0.34F;
	/** Phase 3 : vitesse +40 %, dégâts reçus +50 %. */
	public static final double RAGE_SPEED = 0.4;
	public static final float RAGE_DAMAGE_TAKEN = 1.5F;
	public static final int SWORDS = 3;
	/** Le mur monte à 5 blocs au-dessus du sol de l'arène. */
	public static final int WALL_HEIGHT = 5;
	/** Arène par défaut (sans arc, avec /summon) : 23 × 19 blocs autour de lui, comme l'arc. */
	private static final int DEFAULT_HALF_X = 11;
	private static final int DEFAULT_HALF_Z = 9;
	private static final double REACH = 3.8;
	private static final int RISE_TICKS = 30;
	private static final int STAGGER_TICKS = 40;
	private static final int HEAVY_WINDUP = 20;
	private static final int TRIPLE_WINDUP = 13;
	private static final int DASH_WINDUP = 16;
	/** Il fonce sur le joueur qui garde ses distances (dès la phase 1, de plus près ensuite). */
	private static final double DASH_DISTANCE_1 = 7.0;
	private static final double DASH_DISTANCE_2 = 5.5;
	private static final double CHASE_SPEED = 1.25;
	/** La garde : il pare un coup venu de face, puis riposte. */
	public static final int GUARD_TICKS = 12;
	private static final int GUARD_COOLDOWN = 70;
	private static final float[] GUARD_CHANCE = {0.3F, 0.25F, 0.15F};
	private static final double GUARD_ANGLE = 70.0;
	private static final byte EVENT_GUARD = 60;
	private static final int TRIPLE_INTERVAL = 9;
	private static final int DASH_TICKS = 10;
	private static final double DASH_SPEED = 1.0;
	private static final double BAR_RANGE = 40.0;
	private static final int DARKNESS_TICKS = 100;

	private final ServerBossEvent bossEvent = new ServerBossEvent(bossName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private @Nullable BlockPos home;
	private @Nullable BlockPos arenaMin;
	private @Nullable BlockPos arenaMax;
	private @Nullable BlockPos facing;
	/** L'arène a déjà été abîmée (sol effondré, lanternes éteintes) : ça ne revient pas. */
	private boolean collapsed;
	private boolean darkened;
	private final Set<UUID> engaged = new HashSet<>();
	private int stateTicks;
	private int cooldown = 30;
	private int strikes;
	private @Nullable Vec3 dashDir;
	private boolean dashHit;
	private final List<KnightSword> swords = new ArrayList<>();
	private int swordCooldown = 60;
	private @Nullable Combo lastCombo;
	/** Ticks de garde restants (il pare tout ce qui vient de face) et délai avant de pouvoir se remettre en garde. */
	private int guardTicks;
	private int guardCooldown = 40;
	/** Côté client : le tick où il a levé sa garde (pour l'animation). */
	private int clientGuardStart = -100;

	public FallenKnightEntity(EntityType<? extends Monster> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		addTag(TAG);
		setCustomName(bossName());
		xpReward = 0;
		setItemSlot(EquipmentSlot.MAINHAND, SpectralBlades.bladeStack());
		setDropChance(EquipmentSlot.MAINHAND, 0.0F);
	}

	public static Component bossName() {
		return Component.translatable("mcextended.boss.chevalier_dechu").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.ATTACK_DAMAGE, 8.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.SCALE, 1.2)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, State.KNEEL.ordinal());
		builder.define(DATA_COMBO, Combo.NONE.ordinal());
		builder.define(DATA_PHASE, 1);
	}

	@Override
	protected void registerGoals() {
		// Tout le combat est géré dans customServerAiStep.
		this.goalSelector.addGoal(0, new FloatGoal(this));
	}

	// ------------------------------------------------------------------
	// État visible des deux côtés (pour l'animation)
	// ------------------------------------------------------------------

	public State state() {
		return State.values()[entityData.get(DATA_STATE)];
	}

	public Combo combo() {
		return Combo.values()[entityData.get(DATA_COMBO)];
	}

	public int phase() {
		return entityData.get(DATA_PHASE);
	}

	/** En combat (debout) : sert à la musique et à la barre de boss. */
	public boolean isFighting() {
		return isAlive() && state() != State.KNEEL;
	}

	/** Ticks passés dans l'état actuel, côté client compris (pour l'animation). */
	private int clientStateStart;

	public float stateProgress(float partialTick, int length) {
		return Mth.clamp((tickCount - clientStateStart + partialTick) / length, 0.0F, 1.0F);
	}

	/** Durée de la préparation du combo en cours (le geste lisible avant le coup). */
	public int windupTicks() {
		int base = switch (combo()) {
			case HEAVY -> HEAVY_WINDUP;
			case TRIPLE -> TRIPLE_WINDUP;
			case DASH -> DASH_WINDUP;
			case NONE -> 20;
		};
		// Enragé : un peu plus vif, mais le geste reste lisible.
		return phase() >= 3 ? Math.round(base * 0.8F) : base;
	}

	public static int riseTicks() {
		return RISE_TICKS;
	}

	public static int staggerTicks() {
		return STAGGER_TICKS;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_STATE.equals(accessor) || DATA_COMBO.equals(accessor)) {
			clientStateStart = tickCount;
		}
	}

	private void setState(State state) {
		entityData.set(DATA_STATE, state.ordinal());
		stateTicks = 0;
		clientStateStart = tickCount;
	}

	private void setCombo(Combo combo) {
		entityData.set(DATA_COMBO, combo.ordinal());
	}

	// ------------------------------------------------------------------
	// L'arène
	// ------------------------------------------------------------------

	/** Place le chevalier dans son arc : à genoux sur {@code home}, arène entre {@code min} et {@code max}. */
	public void setArena(BlockPos home, BlockPos min, BlockPos max, @Nullable BlockPos facing) {
		this.home = home.immutable();
		this.arenaMin = min.immutable();
		this.arenaMax = max.immutable();
		this.facing = facing == null ? null : facing.immutable();
	}

	private void ensureArena() {
		if (home == null) {
			home = blockPosition();
		}
		if (arenaMin == null || arenaMax == null) {
			arenaMin = home.offset(-DEFAULT_HALF_X, 0, -DEFAULT_HALF_Z);
			arenaMax = home.offset(DEFAULT_HALF_X, 0, DEFAULT_HALF_Z);
		}
	}

	public @Nullable BlockPos home() {
		return home;
	}

	public BlockPos arenaMin() {
		ensureArena();
		return arenaMin;
	}

	public BlockPos arenaMax() {
		ensureArena();
		return arenaMax;
	}

	/** La hauteur où l'on marche dans l'arène. */
	private int floorY() {
		return arenaMin().getY();
	}

	/** Vrai si la position est dans l'arène (entre les murets, du fond des trous jusqu'au plafond du mur). */
	public boolean inArena(Vec3 pos) {
		BlockPos min = arenaMin();
		BlockPos max = arenaMax();
		return pos.x >= min.getX() && pos.x < max.getX() + 1 && pos.z >= min.getZ() && pos.z < max.getZ() + 1
				&& pos.y >= floorY() - 4 && pos.y < floorY() + WALL_HEIGHT + 3;
	}

	public boolean isEngaged(Player player) {
		return engaged.contains(player.getUUID());
	}

	public Set<UUID> engaged() {
		return engaged;
	}

	private static boolean canFight(Player player) {
		return player.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player);
	}

	private List<ServerPlayer> engagedPlayers(ServerLevel level) {
		List<ServerPlayer> players = new ArrayList<>();
		for (UUID id : engaged) {
			if (level.getPlayerByUUID(id) instanceof ServerPlayer player) {
				players.add(player);
			}
		}
		return players;
	}

	// ------------------------------------------------------------------
	// Chaque tick (même étourdi) : arène, mur, barre, épées
	// ------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level) {
			if (isAlive()) {
				serverTick(level);
			}
		} else {
			clientTick();
		}
	}

	private void clientTick() {
		// Une brume d'âme s'échappe du fantôme ; enragé, des éclats bleus jaillissent de son aura fissurée.
		if (random.nextInt(phase() >= 3 ? 2 : 5) == 0) {
			level().addParticle(phase() >= 3 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL,
					getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0.0, 0.02, 0.0);
		}
	}

	private void serverTick(ServerLevel level) {
		if (tickCount % 20 == 1 && purify(level)) {
			return;
		}
		ensureArena();
		if (guardTicks > 0) {
			guardTicks--;
		}
		if (guardCooldown > 0) {
			guardCooldown--;
		}
		updateEngaged(level);
		if (isFighting()) {
			enforceWall(level);
			keepInside();
			if (tickCount % 3 == 0) {
				wallParticles(level);
			}
			if (phase() >= 3 && tickCount % 40 == 0) {
				for (ServerPlayer player : engagedPlayers(level)) {
					player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS, 0, false, false), this);
				}
			}
			// Parade réussie : l'étourdissement casse le combo en cours.
			if (Parry.isStunned(this) && (state() == State.WINDUP || state() == State.STRIKE)) {
				setCombo(Combo.NONE);
				setState(State.RECOVER);
			}
		}
		tickSwords(level);
		bossEvent.setProgress(getHealth() / getMaxHealth());
		updateBar(level);
	}

	/**
	 * Un seul chevalier par arène, et jamais élite ni ennemi juré. Dans un monde d'une ancienne version, il a pu
	 * le devenir en tuant le joueur (deuxième barre violette) et invoquer des copies de lui-même : on nettoie,
	 * et il rend le butin qu'il avait ramassé.
	 *
	 * @return {@code true} s'il a été retiré (copie en trop)
	 */
	private boolean purify(ServerLevel level) {
		if (EliteManager.isElite(this) || NemesisManager.isNemesis(this) || !NemesisManager.getHoard(this).isEmpty()) {
			for (ItemStack stack : EliteManager.strip(this)) {
				spawnAtLocation(level, stack.copy());
			}
			setCustomName(bossName());
			setCustomNameVisible(false);
			setItemSlot(EquipmentSlot.MAINHAND, SpectralBlades.bladeStack());
			setDropChance(EquipmentSlot.MAINHAND, 0.0F);
			setHealth(getMaxHealth());
		}
		if (getTags().contains(EliteManager.TAG_MINION) || isDuplicate(level)) {
			bossEvent.removeAllPlayers();
			discard();
			return true;
		}
		return false;
	}

	/** Un autre chevalier garde déjà la même arène (celui à l'UUID le plus petit reste). */
	private boolean isDuplicate(ServerLevel level) {
		if (home == null) {
			return false;
		}
		BlockPos mine = home;
		UUID me = getUUID();
		return !level.getEntitiesOfClass(FallenKnightEntity.class, getBoundingBox().inflate(64.0),
				other -> other != this && other.isAlive() && mine.equals(other.home) && other.getUUID().compareTo(me) < 0).isEmpty();
	}

	private void updateEngaged(ServerLevel level) {
		engaged.removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer player) || player.hasDisconnected() || !canFight(player));
		for (ServerPlayer player : level.players()) {
			if (canFight(player) && inArena(player.position())) {
				engaged.add(player.getUUID());
			}
		}
		if (state() == State.KNEEL) {
			if (!engaged.isEmpty()) {
				startFight(level);
			}
		} else if (engaged.isEmpty()) {
			resetFight(level);
		}
	}

	private void startFight(ServerLevel level) {
		setState(State.RISE);
		setCombo(Combo.NONE);
		cooldown = 20;
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 2.0F, 0.5F);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 3.0F, 0.6F);
		level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 40, 0.6, 1.0, 0.6, 0.05);
		wallParticles(level);
	}

	/** Plus personne à combattre : il retourne s'agenouiller, avec toute sa vie. L'arène reste abîmée. */
	public void resetFight(ServerLevel level) {
		engaged.clear();
		setHealth(getMaxHealth());
		setPhase(1);
		setCombo(Combo.NONE);
		setState(State.KNEEL);
		removeSwords();
		setTarget(null);
		getNavigation().stop();
		guardTicks = 0;
		guardCooldown = 40;
		if (home != null) {
			level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 30, 0.4, 0.8, 0.4, 0.02);
			snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, kneelYaw(), 0.0F);
			setDeltaMovement(Vec3.ZERO);
		}
	}

	private float kneelYaw() {
		if (facing == null || home == null) {
			return getYRot();
		}
		return (float) (Mth.atan2(facing.getZ() - home.getZ(), facing.getX() - home.getX()) * Mth.RAD_TO_DEG) - 90.0F;
	}

	/** Le mur spectral : un joueur engagé qui sort de l'arène (ou monte trop haut) est renvoyé dedans. */
	private void enforceWall(ServerLevel level) {
		BlockPos min = arenaMin();
		BlockPos max = arenaMax();
		double ceiling = floorY() + WALL_HEIGHT - 0.5;
		for (ServerPlayer player : engagedPlayers(level)) {
			Vec3 pos = player.position();
			double x = Mth.clamp(pos.x, min.getX() + 0.35, max.getX() + 0.65);
			double z = Mth.clamp(pos.z, min.getZ() + 0.35, max.getZ() + 0.65);
			double y = pos.y;
			boolean tooHigh = pos.y > ceiling;
			if (tooHigh) {
				y = floorY();
			}
			if (player.level() != level) {
				continue;
			}
			if (x != pos.x || z != pos.z || tooHigh || pos.y < floorY() - 6) {
				if (pos.y < floorY() - 6) {
					y = floorY();
				}
				player.connection.teleport(x, y, z, player.getYRot(), player.getXRot());
				player.setDeltaMovement(Vec3.ZERO);
				player.hurtMarked = true;
				level.sendParticles(new DustParticleOptions(0x8FD8FF, 1.5F), x, y + 1.0, z, 25, 0.4, 0.8, 0.4, 0.0);
				level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 0.5F);
			}
		}
	}

	/** Le chevalier non plus ne sort pas de son arène. */
	private void keepInside() {
		BlockPos min = arenaMin();
		BlockPos max = arenaMax();
		double x = Mth.clamp(getX(), min.getX() + 0.5, max.getX() + 0.5);
		double z = Mth.clamp(getZ(), min.getZ() + 0.5, max.getZ() + 0.5);
		if (x != getX() || z != getZ() || getY() > floorY() + WALL_HEIGHT || getY() < floorY() - 6) {
			double y = getY() > floorY() + WALL_HEIGHT || getY() < floorY() - 6 ? floorY() : getY();
			snapTo(x, y, z, getYRot(), getXRot());
			setDeltaMovement(Vec3.ZERO);
		}
	}

	/** Le mur se voit : des points de lumière bleue sur les 4 côtés de l'arène. */
	private void wallParticles(ServerLevel level) {
		BlockPos min = arenaMin();
		BlockPos max = arenaMax();
		double x0 = min.getX();
		double x1 = max.getX() + 1;
		double z0 = min.getZ();
		double z1 = max.getZ() + 1;
		DustParticleOptions dust = new DustParticleOptions(0x8FD8FF, 1.2F);
		for (int i = 0; i < 24; i++) {
			double y = floorY() + random.nextDouble() * WALL_HEIGHT;
			double t = random.nextDouble();
			switch (i % 4) {
				case 0 -> level.sendParticles(dust, Mth.lerp(t, x0, x1), y, z0, 1, 0, 0, 0, 0);
				case 1 -> level.sendParticles(dust, Mth.lerp(t, x0, x1), y, z1, 1, 0, 0, 0, 0);
				case 2 -> level.sendParticles(dust, x0, y, Mth.lerp(t, z0, z1), 1, 0, 0, 0, 0);
				default -> level.sendParticles(dust, x1, y, Mth.lerp(t, z0, z1), 1, 0, 0, 0, 0);
			}
		}
	}

	private void updateBar(ServerLevel level) {
		for (ServerPlayer player : new ArrayList<>(bossEvent.getPlayers())) {
			if (player.isRemoved() || player.hasDisconnected() || !player.isAlive() || player.level() != level) {
				bossEvent.removePlayer(player);
			}
		}
		for (ServerPlayer player : level.players()) {
			boolean show = isFighting() && player.isAlive() && (engaged.contains(player.getUUID()) || player.distanceToSqr(this) < BAR_RANGE * BAR_RANGE);
			if (show && !bossEvent.getPlayers().contains(player)) {
				bossEvent.addPlayer(player);
			} else if (!show && bossEvent.getPlayers().contains(player)) {
				bossEvent.removePlayer(player);
			}
		}
	}

	public ServerBossEvent bossEvent() {
		return bossEvent;
	}

	// ------------------------------------------------------------------
	// Le combat (arrêté tant qu'il est étourdi par une Parade)
	// ------------------------------------------------------------------

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		stateTicks++;
		ServerPlayer target = nearestEngaged(level);
		switch (state()) {
			case KNEEL -> {
				getNavigation().stop();
				if (home != null && distanceToSqr(Vec3.atBottomCenterOf(home)) > 1.0) {
					snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, kneelYaw(), 0.0F);
				}
				setYRot(kneelYaw());
				setYBodyRot(kneelYaw());
				setYHeadRot(kneelYaw());
			}
			case RISE -> {
				getNavigation().stop();
				if (target != null) {
					getLookControl().setLookAt(target, 10.0F, 30.0F);
				}
				if (stateTicks >= RISE_TICKS) {
					setState(State.FIGHT);
				}
			}
			case FIGHT -> fight(level, target);
			case WINDUP -> windup(level, target);
			case STRIKE -> strike(level, target);
			case RECOVER -> {
				getNavigation().stop();
				if (stateTicks >= (phase() >= 3 ? 10 : 16)) {
					setCombo(Combo.NONE);
					setState(State.FIGHT);
				}
			}
			case STAGGER -> stagger(level);
		}
	}

	private @Nullable ServerPlayer nearestEngaged(ServerLevel level) {
		ServerPlayer best = null;
		double bestDistance = Double.MAX_VALUE;
		for (ServerPlayer player : engagedPlayers(level)) {
			double distance = player.distanceToSqr(this);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = player;
			}
		}
		setTarget(best);
		return best;
	}

	private void fight(ServerLevel level, @Nullable ServerPlayer target) {
		if (target == null) {
			getNavigation().stop();
			return;
		}
		getLookControl().setLookAt(target, 30.0F, 30.0F);
		double distance = horizontalDistance(target);
		if (distance > REACH - 1.0) {
			getNavigation().moveTo(target, CHASE_SPEED);
		} else {
			getNavigation().stop();
		}
		if (--cooldown > 0) {
			return;
		}
		Combo next;
		if (distance > (phase() >= 2 ? DASH_DISTANCE_2 : DASH_DISTANCE_1)) {
			next = Combo.DASH;
		} else if (distance > REACH + 0.5) {
			return;
		} else {
			next = random.nextBoolean() ? Combo.HEAVY : Combo.TRIPLE;
			if (next == lastCombo && random.nextBoolean()) {
				next = next == Combo.HEAVY ? Combo.TRIPLE : Combo.HEAVY;
			}
		}
		startCombo(level, next);
	}

	/** Commence un combo : le geste lisible (lame levée, lueur, son) avant de frapper. */
	public void startCombo(ServerLevel level, Combo combo) {
		lastCombo = combo;
		setCombo(combo);
		setState(State.WINDUP);
		getNavigation().stop();
		strikes = 0;
		SoundEvent sound = switch (combo) {
			case HEAVY -> SoundEvents.WARDEN_SONIC_CHARGE;
			case TRIPLE -> SoundEvents.ILLUSIONER_PREPARE_MIRROR;
			default -> SoundEvents.EVOKER_PREPARE_ATTACK;
		};
		level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, 2.0F, combo == Combo.HEAVY ? 1.6F : 0.8F);
	}

	private void windup(ServerLevel level, @Nullable ServerPlayer target) {
		getNavigation().stop();
		if (target != null && combo() != Combo.DASH || target != null && stateTicks < windupTicks() - 4) {
			// Il se tourne vers sa cible pendant le geste (la ruée se verrouille juste avant de partir).
			getLookControl().setLookAt(target, 30.0F, 30.0F);
			faceTowards(target, 25.0F);
		}
		// La lame s'illumine : flammes d'âme le long de l'épée levée.
		float bodyYaw = getYRot() * Mth.DEG_TO_RAD;
		Vec3 blade = position().add(-Mth.sin(bodyYaw) * 0.5, getBbHeight() * (combo() == Combo.HEAVY ? 1.25 : 0.8), Mth.cos(bodyYaw) * 0.5);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, blade.x, blade.y, blade.z, 3, 0.15, 0.3, 0.15, 0.01);
		if (stateTicks >= windupTicks()) {
			setState(State.STRIKE);
			if (combo() == Combo.DASH && target != null) {
				Vec3 to = target.position().subtract(position());
				dashDir = new Vec3(to.x, 0.0, to.z).normalize();
				dashHit = false;
			}
		}
	}

	private void strike(ServerLevel level, @Nullable ServerPlayer target) {
		switch (combo()) {
			case HEAVY -> {
				if (stateTicks == 1) {
					swing(InteractionHand.MAIN_HAND);
					hitInFront(level, HEAVY_DAMAGE, REACH + 0.3, true);
					float yaw = getYHeadRot() * Mth.DEG_TO_RAD;
					level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() - Mth.sin(yaw) * 2.0, getY() + 1.0, getZ() + Mth.cos(yaw) * 2.0, 3, 0.6, 0.2, 0.6, 0.0);
					level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 2.0F, 0.6F);
					endCombo(30);
				}
			}
			case TRIPLE -> {
				int count = phase() >= 2 ? 3 : 2;
				if ((stateTicks - 1) % TRIPLE_INTERVAL == 0 && strikes < count) {
					if (target != null) {
						faceTowards(target, 60.0F);
					}
					float yaw = getYRot() * Mth.DEG_TO_RAD;
					setDeltaMovement(-Mth.sin(yaw) * 0.45, getDeltaMovement().y, Mth.cos(yaw) * 0.45);
					swing(InteractionHand.MAIN_HAND);
					hitInFront(level, TRIPLE_DAMAGE[strikes], REACH, false);
					level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.5F, 0.7F + 0.15F * strikes);
					strikes++;
				}
				if (strikes >= count && stateTicks > (count - 1) * TRIPLE_INTERVAL + 4) {
					endCombo(25);
				}
			}
			case DASH -> {
				if (dashDir == null || stateTicks > DASH_TICKS) {
					endCombo(30);
					return;
				}
				setDeltaMovement(dashDir.x * DASH_SPEED, getDeltaMovement().y, dashDir.z * DASH_SPEED);
				setYRot((float) (Mth.atan2(dashDir.z, dashDir.x) * Mth.RAD_TO_DEG) - 90.0F);
				setYBodyRot(getYRot());
				level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 3, 0.3, 0.5, 0.3, 0.01);
				if (!dashHit) {
					for (ServerPlayer player : engagedPlayers(level)) {
						if (player.getBoundingBox().intersects(getBoundingBox().inflate(0.6))) {
							dashHit = true;
							swing(InteractionHand.MAIN_HAND);
							hit(level, player, DASH_DAMAGE);
							level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 2.0F, 0.8F);
							endCombo(30);
							return;
						}
					}
				}
			}
			case NONE -> endCombo(10);
		}
	}

	private void endCombo(int recover) {
		setState(State.RECOVER);
		// Courte pause entre deux combos (plus courte encore quand il est enragé).
		cooldown = recover / 3 + (phase() >= 3 ? 0 : 6) + random.nextInt(10);
	}

	/** Tourne le corps (pas seulement la tête) vers la cible, de {@code maxTurn} degrés au plus par tick. */
	private void faceTowards(Player target, float maxTurn) {
		float wanted = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
		float yaw = Mth.approachDegrees(getYRot(), wanted, maxTurn);
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	private double horizontalDistance(Player player) {
		double dx = player.getX() - getX();
		double dz = player.getZ() - getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Frappe les joueurs devant lui (cône de 120°, ou 180° pour le coup lourd). */
	private void hitInFront(ServerLevel level, float damage, double reach, boolean wide) {
		float yaw = getYHeadRot() * Mth.DEG_TO_RAD;
		Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
		for (ServerPlayer player : engagedPlayers(level)) {
			Vec3 to = new Vec3(player.getX() - getX(), 0.0, player.getZ() - getZ());
			double distance = to.length();
			if (distance > reach || Math.abs(player.getY() - getY()) > 2.5) {
				continue;
			}
			if (distance < 1.0 || to.normalize().dot(forward) >= (wide ? 0.0 : 0.5)) {
				hit(level, player, damage);
			}
		}
	}

	/** Un coup d'épée « au contact » : le bouclier le bloque, et Parade peut l'étourdir. */
	private void hit(ServerLevel level, ServerPlayer player, float damage) {
		if (player.hurtServer(level, damageSources().mobAttack(this), damage)) {
			player.knockback(0.5, getX() - player.getX(), getZ() - player.getZ());
		}
	}

	// ------------------------------------------------------------------
	// Phases
	// ------------------------------------------------------------------

	private void setPhase(int phase) {
		entityData.set(DATA_PHASE, phase);
		AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.removeModifier(RAGE_MODIFIER);
			if (phase >= 3) {
				speed.addPermanentModifier(new AttributeModifier(RAGE_MODIFIER, RAGE_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			}
		}
	}

	private void checkPhase(ServerLevel level) {
		float part = getHealth() / getMaxHealth();
		if (swords.isEmpty() && part <= SWORDS_AT && isFighting()) {
			spawnSwords(level);
		}
		int wanted = part <= PHASE_3 ? 3 : part <= PHASE_2 ? 2 : 1;
		if (wanted > phase()) {
			setPhase(wanted);
			setCombo(Combo.NONE);
			setState(State.STAGGER);
			getNavigation().stop();
			if (wanted == 2) {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0F, 0.6F);
			} else {
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3.0F, 0.6F);
			}
		}
	}

	/** Le changement de phase : il lève son épée vers le ciel, puis l'arène change. */
	private void stagger(ServerLevel level) {
		getNavigation().stop();
		level.sendParticles(phase() >= 3 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL, getX(), getY() + 1.2, getZ(), 4, 0.4, 0.8, 0.4, 0.05);
		if (stateTicks == STAGGER_TICKS / 2) {
			if (phase() == 2) {
				collapseFloor(level);
			} else if (phase() >= 3) {
				lightsOut(level);
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.2, getZ(), 80, 0.5, 1.0, 0.5, 0.2);
				for (ServerPlayer player : engagedPlayers(level)) {
					player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS, 0, false, false), this);
				}
			}
		}
		if (stateTicks >= STAGGER_TICKS) {
			cooldown = 10;
			setState(State.FIGHT);
		}
	}

	/** Phase 2 : des morceaux du sol s'effondrent (cratères de 1 à 2 blocs, loin du centre). */
	private void collapseFloor(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 0.5F);
		if (collapsed) {
			return;
		}
		collapsed = true;
		BlockPos min = arenaMin();
		BlockPos max = arenaMax();
		int floor = floorY();
		List<BlockPos> centers = new ArrayList<>();
		for (int attempt = 0; attempt < 60 && centers.size() < 5; attempt++) {
			int x = Mth.nextInt(random, min.getX() + 2, max.getX() - 2);
			int z = Mth.nextInt(random, min.getZ() + 2, max.getZ() - 2);
			BlockPos center = new BlockPos(x, floor, z);
			if (home != null && center.distSqr(home) < 16) {
				continue;
			}
			if (centers.stream().anyMatch(other -> other.distSqr(center) < 25)) {
				continue;
			}
			centers.add(center);
		}
		for (BlockPos center : centers) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (Math.abs(dx) + Math.abs(dz) > 3) {
						continue;
					}
					BlockPos column = center.offset(dx, 0, dz);
					// Pas sous un pilier ni sous l'enclume : seulement le sol à découvert.
					if (!level.getBlockState(column).isAir()) {
						continue;
					}
					int depth = Math.abs(dx) <= 1 && Math.abs(dz) <= 1 ? 2 : 1;
					for (int d = 1; d <= depth; d++) {
						BlockPos pos = column.below(d);
						BlockState state = level.getBlockState(pos);
						if (state.isAir() || state.getDestroySpeed(level, pos) < 0) {
							continue;
						}
						level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
								8, 0.3, 0.2, 0.3, 0.1);
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
			level.playSound(null, center.getX(), center.getY(), center.getZ(), SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 2.0F, 0.6F);
		}
	}

	/** Phase 3 : toutes les lanternes de l'arc s'éteignent. */
	private void lightsOut(ServerLevel level) {
		if (darkened) {
			return;
		}
		darkened = true;
		BlockPos min = arenaMin().offset(-2, 0, -2);
		BlockPos max = arenaMax().offset(2, 24, 2);
		for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
			BlockState state = level.getBlockState(pos);
			if (state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN) || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.01);
				level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.8F);
			}
		}
	}

	public boolean collapsed() {
		return collapsed;
	}

	public boolean darkened() {
		return darkened;
	}

	// ------------------------------------------------------------------
	// Les épées spectrales (à partir de la mi-vie)
	// ------------------------------------------------------------------

	private static final class KnightSword {
		final Display.ItemDisplay display;
		final int index;
		/** 0 = tourne autour de lui, 1 = vise, 2 = file, 3 = revient. */
		int mode;
		int ticks;
		@Nullable Vec3 aim;
		@Nullable Vec3 from;

		KnightSword(Display.ItemDisplay display, int index) {
			this.display = display;
			this.index = index;
		}
	}

	private void spawnSwords(ServerLevel level) {
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ALLAY_THROW, SoundSource.HOSTILE, 2.0F, 0.5F);
		for (int i = 0; i < SWORDS; i++) {
			Display.ItemDisplay display = SpectralBlades.spawn(level, orbitPos(i), 1.3F, 0x8FD8FF);
			swords.add(new KnightSword(display, i));
		}
		swordCooldown = 50;
	}

	private void removeSwords() {
		for (KnightSword sword : swords) {
			SpectralBlades.remove(sword.display);
		}
		swords.clear();
	}

	public int swordCount() {
		return swords.size();
	}

	private Vec3 orbitPos(int index) {
		double angle = tickCount * 0.06 + index * Mth.TWO_PI / SWORDS;
		double bob = Math.sin(tickCount * 0.15 + index) * 0.15;
		return position().add(Math.cos(angle) * 1.8, 2.4 + bob, Math.sin(angle) * 1.8);
	}

	private void tickSwords(ServerLevel level) {
		if (swords.isEmpty()) {
			return;
		}
		swords.removeIf(sword -> sword.display.isRemoved());
		ServerPlayer target = getTarget() instanceof ServerPlayer player && engaged.contains(player.getUUID()) ? player : null;
		boolean busy = swords.stream().anyMatch(sword -> sword.mode != 0);
		if (target != null && state() != State.STAGGER && !busy && --swordCooldown <= 0 && !swords.isEmpty()) {
			KnightSword sword = swords.get(random.nextInt(swords.size()));
			sword.mode = 1;
			sword.ticks = 0;
			sword.display.setGlowColorOverride(0xFF5A5A);
			level.playSound(null, sword.display.getX(), sword.display.getY(), sword.display.getZ(), SoundEvents.BREEZE_CHARGE, SoundSource.HOSTILE, 1.5F, 1.2F);
			swordCooldown = phase() >= 3 ? 45 + random.nextInt(25) : 60 + random.nextInt(40);
		}
		for (KnightSword sword : swords) {
			sword.ticks++;
			Vec3 orbit = orbitPos(sword.index);
			switch (sword.mode) {
				case 1 -> {
					// Elle se place au-dessus de lui, pointe vers le joueur, et rougeoie : on a le temps de la voir venir.
					float yaw = getYRot() * Mth.DEG_TO_RAD;
					Vec3 ready = position().add(-Mth.sin(yaw) * 0.8, 3.2, Mth.cos(yaw) * 0.8);
					Vec3 pos = sword.display.position().lerp(ready, 0.25);
					Vec3 aimAt = target != null ? target.getBoundingBox().getCenter() : pos.add(0, -1, 0);
					SpectralBlades.move(sword.display, pos, aimAt.subtract(pos));
					if (sword.ticks >= 18) {
						sword.mode = 2;
						sword.ticks = 0;
						sword.from = pos;
						sword.aim = aimAt;
					}
				}
				case 2 -> {
					Vec3 pos = sword.display.position();
					Vec3 to = sword.aim == null ? Vec3.ZERO : sword.aim.subtract(pos);
					double length = to.length();
					Vec3 next = length < 1.4 ? sword.aim : pos.add(to.scale(1.4 / length));
					SpectralBlades.move(sword.display, next, to.lengthSqr() < 1.0E-4 ? new Vec3(0, -1, 0) : to);
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, next.x, next.y, next.z, 1, 0.05, 0.05, 0.05, 0.0);
					boolean done = length < 1.4 || sword.ticks > 20;
					for (ServerPlayer player : engagedPlayers(level)) {
						if (player.getBoundingBox().inflate(0.4).contains(next)) {
							player.hurtServer(level, damageSources().mobProjectile(sword.display, this), SWORD_DAMAGE);
							done = true;
							break;
						}
					}
					if (done) {
						sword.mode = 3;
						sword.ticks = 0;
						sword.display.setGlowColorOverride(0x8FD8FF);
					}
				}
				case 3 -> {
					Vec3 pos = sword.display.position().lerp(orbit, 0.2);
					SpectralBlades.move(sword.display, pos, new Vec3(0, -1, 0));
					if (sword.ticks >= 15) {
						sword.mode = 0;
					}
				}
				default -> SpectralBlades.move(sword.display, orbit, new Vec3(0, -1, 0));
			}
		}
	}

	// ------------------------------------------------------------------
	// Dégâts, mort, sauvegarde
	// ------------------------------------------------------------------

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean forced = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		// À genoux, en train de se relever ou de changer de phase : intouchable (le combat se joue dans l'arène).
		if (!forced && (state() == State.KNEEL || state() == State.RISE || state() == State.STAGGER)) {
			return false;
		}
		if (!forced && tryGuard(level, source)) {
			return false;
		}
		if (phase() >= 3) {
			amount *= RAGE_DAMAGE_TAKEN;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && isAlive()) {
			checkPhase(level);
		}
		return hurt;
	}

	/**
	 * La garde : entre deux combos, il pare parfois un coup venu de face (épée en travers, étincelles, bruit de
	 * bouclier), puis riposte aussitôt. Jamais pendant ses attaques ni étourdi ; les coups dans le dos et le
	 * coup chargé au maximum passent toujours. Une fois en garde, il pare tout ce qui vient de face pendant
	 * un court instant : frapper en boucle ne sert à rien.
	 */
	private boolean tryGuard(ServerLevel level, DamageSource source) {
		if (!(source.getEntity() instanceof Player player) || source.getSourcePosition() == null) {
			return false;
		}
		if (state() != State.FIGHT && state() != State.RECOVER || Parry.isStunned(this)) {
			guardTicks = 0;
			return false;
		}
		if (!inFront(source.getSourcePosition()) || ChargedStrike.isFullyCharged(player)) {
			return false;
		}
		if (guardTicks <= 0) {
			if (guardCooldown > 0 || random.nextFloat() >= GUARD_CHANCE[Mth.clamp(phase() - 1, 0, 2)]) {
				return false;
			}
			guardTicks = GUARD_TICKS;
			guardCooldown = GUARD_COOLDOWN;
			level.broadcastEntityEvent(this, EVENT_GUARD);
			// Riposte : son prochain combo part dès que la garde retombe.
			cooldown = Math.min(cooldown, GUARD_TICKS);
		}
		if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile) {
			projectile.discard();
		}
		Vec3 spark = position().add(getLookAngle().scale(0.7)).add(0.0, getBbHeight() * 0.65, 0.0);
		level.sendParticles(ParticleTypes.ENCHANTED_HIT, spark.x, spark.y, spark.z, 12, 0.2, 0.2, 0.2, 0.3);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spark.x, spark.y, spark.z, 4, 0.1, 0.1, 0.1, 0.02);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.5F, 0.7F);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.4F, 1.8F);
		return true;
	}

	/** Le coup vient-il de face (moins de 70° de là où il regarde) ? */
	private boolean inFront(Vec3 from) {
		Vec3 to = from.subtract(position());
		if (to.horizontalDistanceSqr() < 1.0E-4) {
			return true;
		}
		float yaw = getYHeadRot() * Mth.DEG_TO_RAD;
		Vec3 look = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
		double cos = look.dot(new Vec3(to.x, 0.0, to.z).normalize());
		return cos >= Math.cos(Math.toRadians(GUARD_ANGLE));
	}

	public boolean isGuarding() {
		return guardTicks > 0;
	}

	/** Pour les tests : pas de garde pendant {@code ticks}. */
	public void setGuardCooldown(int ticks) {
		guardCooldown = ticks;
		guardTicks = 0;
	}

	/** Pour les tests : il pourra parer le prochain coup venu de face. */
	public void forceGuardChance() {
		guardCooldown = 0;
		guardTicks = GUARD_TICKS;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == EVENT_GUARD) {
			clientGuardStart = tickCount;
		} else {
			super.handleEntityEvent(id);
		}
	}

	/** Côté client : la garde levée (1 au moment de la parade, puis retombe). */
	public float guardProgress(float partialTick) {
		float t = (tickCount - clientGuardStart + partialTick) / GUARD_TICKS;
		return t < 0.0F || t > 1.0F ? 0.0F : 1.0F - t * t;
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !isRemoved() && !dead;
		super.die(source);
		if (first && level() instanceof ServerLevel level) {
			bossEvent.removeAllPlayers();
			removeSwords();
			ServerPlayer killer = source.getEntity() instanceof ServerPlayer player ? player : null;
			if (killer == null && level.getNearestPlayer(this, 48.0) instanceof ServerPlayer nearest) {
				killer = nearest;
			}
			engaged.clear();
			setState(State.KNEEL);
			KnightRewards.give(level, this, killer);
			KnightWorldData.get(level.getServer()).setKnightDefeated();
			level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 120, 0.5, 1.2, 0.5, 0.08);
		}
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossEvent.removePlayer(player);
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		bossEvent.removeAllPlayers();
		removeSwords();
		super.onRemoval(reason);
	}

	@Override
	public void remove(RemovalReason reason) {
		bossEvent.removeAllPlayers();
		removeSwords();
		super.remove(reason);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("Home", BlockPos.CODEC, home);
		output.storeNullable("ArenaMin", BlockPos.CODEC, arenaMin);
		output.storeNullable("ArenaMax", BlockPos.CODEC, arenaMax);
		output.storeNullable("Facing", BlockPos.CODEC, facing);
		output.putBoolean("Collapsed", collapsed);
		output.putBoolean("Darkened", darkened);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		home = input.read("Home", BlockPos.CODEC).orElse(null);
		arenaMin = input.read("ArenaMin", BlockPos.CODEC).orElse(null);
		arenaMax = input.read("ArenaMax", BlockPos.CODEC).orElse(null);
		facing = input.read("Facing", BlockPos.CODEC).orElse(null);
		collapsed = input.getBooleanOr("Collapsed", false);
		darkened = input.getBooleanOr("Darkened", false);
		// Rechargé : personne n'est encore dans l'arène, il attend à genoux avec toute sa vie.
		setState(State.KNEEL);
		setPhase(1);
		setHealth(getMaxHealth());
		if (hasCustomName()) {
			bossEvent.setName(getDisplayName());
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	public boolean isPushable() {
		return state() != State.KNEEL && super.isPushable();
	}

	@Override
	protected void populateDefaultEquipmentSlots(net.minecraft.util.RandomSource random, DifficultyInstance difficulty) {
		setItemSlot(EquipmentSlot.MAINHAND, SpectralBlades.bladeStack());
	}

	// --- Sons : un fantôme ne fait presque pas de bruit ---

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return isFighting() ? null : SoundEvents.SOUL_ESCAPE.value();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ARMOR_EQUIP_CHAIN.value();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ZOMBIE_VILLAGER_CURE;
	}

	@Override
	protected float getSoundVolume() {
		return 1.5F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.25F, 0.6F);
	}
}
