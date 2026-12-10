package com.mcextended.kraken;

import com.mcextended.MinecraftExtended;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Le Calamar géant de l'End. On ne voit jamais son corps : il reste caché dans le vide sous une petite île,
 * et seuls ses tentacules ({@link KrakenTentacleEntity}) en sortent pour attaquer. Les coups portés aux
 * tentacules lui font perdre sa vie.
 *
 * <p>Il dort tant que personne ne monte sur l'île. Sous la moitié de sa vie, deux tentacules de plus
 * sortent du vide et deux attaques partent en même temps, plus vite. Si tout le monde quitte l'île (ou meurt),
 * il replonge et retrouve toute sa vie.
 */
public class KrakenEntity extends Monster {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("calamar_geant"));

	/** Une petite boîte invisible, cachée sous l'île : on ne le touche qu'à travers ses tentacules. */
	public static final EntityType<KrakenEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.of(KrakenEntity::new, MobCategory.MONSTER)
					.sized(1.0F, 1.0F)
					.fireImmune()
					.clientTrackingRange(10)
					.build(KEY));

	public static final String TAG = "mcextended.kraken";

	private static final EntityDataAccessor<Boolean> DATA_AWAKE = SynchedEntityData.defineId(KrakenEntity.class, EntityDataSerializers.BOOLEAN);

	// --- Réglages (20 ticks = 1 seconde) ---
	public static final float MAX_HEALTH = 500.0F;
	/** Rayon de la plateforme par défaut (île de l'auteur : 21 blocs de diamètre). */
	public static final double DEFAULT_RADIUS = 10.0;
	/** Les tentacules sortent du vide un peu au-delà du bord (l'île est plus large sous la plateforme). */
	public static final double PIVOT_MARGIN = 2.3;
	/** Le calamar se cache à cette profondeur sous l'île. */
	public static final double DEPTH = 12.0;
	public static final int TENTACLES = 4;
	public static final int TENTACLES_PHASE_2 = 6;
	public static final float PHASE_2 = 0.5F;
	/** Il se réveille quand un joueur pose le pied sur la plateforme (à 1 bloc du bord ou plus près du centre). */
	private static final double WAKE_MARGIN = 1.0;
	/** Au-delà du bord (plus cette marge), un joueur n'est plus dans le combat. */
	private static final double ARENA_MARGIN = 9.0;
	private static final int ATTACK_COOLDOWN = 45;
	private static final int ATTACK_COOLDOWN_2 = 32;
	/** Phase 2 : les élans sont 30 % plus courts. */
	private static final float SPEED_2 = 0.7F;
	private static final int RESET_TICKS = 100;
	private static final double BAR_RANGE = 48.0;

	private final ServerBossEvent bossEvent = new ServerBossEvent(bossName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
	private @Nullable BlockPos home;
	private double radius = DEFAULT_RADIUS;
	private final List<KrakenTentacleEntity> tentacles = new ArrayList<>();
	private int cooldown;
	private int emptyTicks;
	private boolean phase2;
	/** Les crevasses de la phase 2 (réparées s'il se rendort). */
	private final KrakenCracks cracks = new KrakenCracks();
	private KrakenTentacleEntity.@Nullable Attack lastAttack;
	/** Pour les tests : il n'attaque plus tout seul (les attaques sont lancées à la main). */
	public boolean autoAttacks = true;

	public KrakenEntity(EntityType<? extends Monster> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setNoGravity(true);
		this.noPhysics = true;
		setInvisible(true);
		addTag(TAG);
		setCustomName(bossName());
		xpReward = 0;
	}

	public static Component bossName() {
		return Component.translatable("mcextended.boss.calamar_geant").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.ATTACK_DAMAGE, 8.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 48.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_AWAKE, false);
	}

	/** Pour les tests. */
	public boolean isCracked() {
		return cracks.isCracked();
	}

	public boolean isAwake() {
		return entityData.get(DATA_AWAKE);
	}

	/** Le bloc du sol de la plateforme, au centre, et le rayon de la plateforme. */
	public void setHome(BlockPos top, double radius) {
		this.radius = radius;
		this.home = top.immutable();
		Vec3 hidden = hiddenPos();
		snapTo(hidden.x, hidden.y, hidden.z, 0.0F, 0.0F);
	}

	public @Nullable BlockPos home() {
		return home;
	}

	/** Rayon de la plateforme. */
	public double radius() {
		return radius;
	}

	/** Distance du centre à laquelle les tentacules sortent du vide. */
	public double pivotRadius() {
		return radius + PIVOT_MARGIN;
	}

	/** Le centre de l'île, à la hauteur des pieds d'un joueur qui s'y tient. */
	public Vec3 center() {
		return home == null ? position().add(0.0, DEPTH, 0.0) : Vec3.atBottomCenterOf(home.above());
	}

	public double surfaceY() {
		return center().y;
	}

	private Vec3 hiddenPos() {
		return center().subtract(0.0, DEPTH, 0.0);
	}

	// ------------------------------------------------------------------
	// Tick
	// ------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(Vec3.ZERO);
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (home == null) {
			// Invoqué sans île (commande) : l'île est le bloc juste au-dessus de sa cachette.
			setHome(BlockPos.containing(position().add(0.0, DEPTH - 1.0, 0.0)), radius);
		}
		Vec3 hidden = hiddenPos();
		if (position().distanceToSqr(hidden) > 0.01) {
			setPos(hidden.x, hidden.y, hidden.z);
		}
		tentacles.removeIf(KrakenTentacleEntity::isRemoved);
		if (!isAlive()) {
			return;
		}
		if (!isAwake()) {
			if (cracks.isCracked()) {
				// Il s'est rendormi (ou le monde a été rechargé) : l'île se referme.
				cracks.restore(level);
			}
			if (tickCount % 20 == 0) {
				Vec3 c = center();
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y - 3.0, c.z, 8, 4.0, 1.5, 4.0, 0.02);
			}
			for (Player player : fighters()) {
				if (horizontal(player.position(), center()) < radius - WAKE_MARGIN && Math.abs(player.getY() - surfaceY()) < 3.0) {
					wake(level);
					break;
				}
			}
		} else {
			tickFight(level);
		}
		bossEvent.setProgress(getHealth() / getMaxHealth());
		updateBar(level);
	}

	private void wake(ServerLevel level) {
		entityData.set(DATA_AWAKE, true);
		emptyTicks = 0;
		cooldown = 60;
		phase2 = false;
		lastAttack = null;
		Vec3 c = center();
		level.playSound(null, c.x, c.y, c.z, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.0F, 0.5F);
		float start = random.nextFloat() * 360.0F;
		for (int i = 0; i < TENTACLES; i++) {
			addTentacle(level, start + i * (360.0F / TENTACLES), i * 8);
		}
	}

	private void sleep() {
		entityData.set(DATA_AWAKE, false);
		for (KrakenTentacleEntity tentacle : tentacles) {
			tentacle.release();
			tentacle.discard();
		}
		tentacles.clear();
		setHealth(getMaxHealth());
		phase2 = false;
		bossEvent.removeAllPlayers();
	}

	private void addTentacle(ServerLevel level, float angle, int delay) {
		Vec3 c = center();
		Vec3 out = KrakenTentacleEntity.direction(angle);
		Vec3 pivot = new Vec3(c.x + out.x * pivotRadius(), c.y + 0.2, c.z + out.z * pivotRadius());
		// Le tentacule regarde vers le centre : la direction opposée à « out ».
		KrakenTentacleEntity tentacle = new KrakenTentacleEntity(this, pivot, angle + 180.0F);
		level.addFreshEntity(tentacle);
		tentacles.add(tentacle);
		pendingRise.add(new int[] {tentacle.getId(), delay});
	}

	/** Tentacules qui attendent pour sortir du vide (id, ticks restants). */
	private final List<int[]> pendingRise = new ArrayList<>();

	private void tickFight(ServerLevel level) {
		List<Player> fighters = fighters();
		if (fighters.isEmpty()) {
			if (++emptyTicks > RESET_TICKS) {
				sleep();
			}
			return;
		}
		emptyTicks = 0;
		cracks.tick(level, home, radius, random);
		// Les tentacules qui doivent ressortir.
		for (var it = pendingRise.iterator(); it.hasNext();) {
			int[] entry = it.next();
			if (--entry[1] <= 0) {
				it.remove();
				if (level.getEntity(entry[0]) instanceof KrakenTentacleEntity tentacle && !tentacle.isRemoved()) {
					tentacle.rise(speed());
				}
			}
		}
		if (!phase2 && getHealth() <= getMaxHealth() * PHASE_2) {
			phase2 = true;
			Vec3 c = center();
			level.playSound(null, c.x, c.y, c.z, SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 2.5F, 0.4F);
			float start = random.nextFloat() * 360.0F;
			for (int i = TENTACLES; i < TENTACLES_PHASE_2; i++) {
				addTentacle(level, start + i * 137.0F, 10);
			}
			// L'île se fissure : des crevasses s'ouvrent jusqu'au vide.
			cracks.start(random);
		}
		if (!autoAttacks || --cooldown > 0) {
			return;
		}
		int attacks = phase2 ? 2 : 1;
		boolean started = false;
		for (int i = 0; i < attacks; i++) {
			started |= startAttack(fighters);
		}
		cooldown = started ? (phase2 ? ATTACK_COOLDOWN_2 : ATTACK_COOLDOWN) : 10;
	}

	private float speed() {
		return phase2 ? SPEED_2 : 1.0F;
	}

	private boolean startAttack(List<Player> fighters) {
		List<KrakenTentacleEntity> idle = new ArrayList<>();
		boolean grabbing = false;
		for (KrakenTentacleEntity tentacle : tentacles) {
			if (tentacle.mode() == KrakenTentacleEntity.Mode.IDLE) {
				idle.add(tentacle);
			} else if (tentacle.attack() == KrakenTentacleEntity.Attack.GRAB) {
				grabbing = true;
			}
		}
		if (idle.isEmpty()) {
			return false;
		}
		Player target = fighters.get(random.nextInt(fighters.size()));
		KrakenTentacleEntity.Attack attack;
		do {
			float roll = random.nextFloat();
			attack = roll < 0.4F ? KrakenTentacleEntity.Attack.SLAM : roll < 0.75F ? KrakenTentacleEntity.Attack.SWEEP : KrakenTentacleEntity.Attack.GRAB;
			if (attack == KrakenTentacleEntity.Attack.GRAB && grabbing) {
				attack = KrakenTentacleEntity.Attack.SLAM;
			}
		} while (attack == lastAttack && random.nextFloat() < 0.7F);
		lastAttack = attack;
		// Le Fouet et l'Agrippe partent du tentacule le plus proche du joueur ; le Balayage d'un tentacule au hasard.
		KrakenTentacleEntity chosen = idle.get(random.nextInt(idle.size()));
		if (attack != KrakenTentacleEntity.Attack.SWEEP) {
			double best = Double.MAX_VALUE;
			for (KrakenTentacleEntity tentacle : idle) {
				double d = horizontal(tentacle.pivot(), target.position());
				if (d < best) {
					best = d;
					chosen = tentacle;
				}
			}
		}
		chosen.startAttack(attack, target, speed());
		return true;
	}

	/** Un tentacule rentré dans le vide ressort à un autre endroit autour de l'île. */
	void moveTentacle(KrakenTentacleEntity tentacle) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		tentacle.discard();
		tentacles.remove(tentacle);
		if (!isAwake() || !isAlive()) {
			return;
		}
		// Un angle loin des autres tentacules.
		float best = 0.0F;
		double bestGap = -1.0;
		for (int i = 0; i < 12; i++) {
			float angle = random.nextFloat() * 360.0F;
			double gap = 360.0;
			for (KrakenTentacleEntity other : tentacles) {
				Vec3 rel = other.pivot().subtract(center());
				float otherAngle = (float) (Mth.atan2(rel.z, rel.x) * Mth.RAD_TO_DEG) - 90.0F;
				gap = Math.min(gap, Math.abs(Mth.wrapDegrees(angle - otherAngle)));
			}
			if (gap > bestGap) {
				bestGap = gap;
				best = angle;
			}
		}
		addTentacle(level, best, 15 + random.nextInt(20));
	}

	/** Les joueurs dans le combat : sur l'île ou tout près, vivants, pas spectateurs. */
	public List<Player> fighters() {
		List<Player> list = new ArrayList<>();
		Vec3 c = center();
		for (Player player : level().players()) {
			if (player.isAlive() && !player.isSpectator() && horizontal(player.position(), c) < radius + ARENA_MARGIN
					&& player.getY() > c.y - DEPTH && player.getY() < c.y + 16.0) {
				list.add(player);
			}
		}
		return list;
	}

	private static double horizontal(Vec3 a, Vec3 b) {
		double dx = a.x - b.x;
		double dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	public List<KrakenTentacleEntity> tentacles() {
		return tentacles;
	}

	// ------------------------------------------------------------------
	// Barre de boss, dégâts, mort
	// ------------------------------------------------------------------

	private void updateBar(ServerLevel level) {
		for (ServerPlayer player : new ArrayList<>(bossEvent.getPlayers())) {
			if (player.isRemoved() || player.hasDisconnected() || !player.isAlive() || player.level() != level) {
				bossEvent.removePlayer(player);
			}
		}
		Vec3 c = center();
		for (ServerPlayer player : level.players()) {
			boolean show = isAwake() && player.isAlive() && player.distanceToSqr(c) < BAR_RANGE * BAR_RANGE;
			if (show && !bossEvent.getPlayers().contains(player)) {
				bossEvent.addPlayer(player);
			} else if (!show && bossEvent.getPlayers().contains(player)) {
				bossEvent.removePlayer(player);
			}
		}
	}

	/** Endormi, il ne craint rien ; il ne tombe jamais dans le vide. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypes.GENERIC_KILL)) {
			return super.hurtServer(level, source, amount);
		}
		if (!isAwake() || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)) {
			return false;
		}
		return super.hurtServer(level, source, amount);
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity entity) {
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !isRemoved() && !dead;
		super.die(source);
		if (first && level() instanceof ServerLevel level) {
			bossEvent.removeAllPlayers();
			for (KrakenTentacleEntity tentacle : tentacles) {
				tentacle.die();
			}
			pendingRise.clear();
			KrakenWorldData.get(level.getServer()).setDefeated();
			cracks.forget();
			Vec3 c = center();
			ServerPlayer killer = source.getEntity() instanceof ServerPlayer player ? player : null;
			KrakenRewards.give(level, c, killer);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.ELDER_GUARDIAN_DEATH, SoundSource.HOSTILE, 3.0F, 0.5F);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y - 2.0, c.z, 300, 5.0, 2.0, 5.0, 0.1);
			if (killer != null) {
				level.playSound(null, killer.getX(), killer.getY(), killer.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
			}
		}
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossEvent.removePlayer(player);
	}

	@Override
	public void remove(RemovalReason reason) {
		bossEvent.removeAllPlayers();
		for (KrakenTentacleEntity tentacle : tentacles) {
			// Après sa mort, ses tentacules finissent seuls leur agonie.
			if (tentacle.mode() != KrakenTentacleEntity.Mode.DYING) {
				tentacle.release();
				tentacle.discard();
			}
		}
		tentacles.clear();
		super.remove(reason);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("Home", BlockPos.CODEC, home);
		output.putDouble("Radius", radius);
		cracks.save(output);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		home = input.read("Home", BlockPos.CODEC).orElse(null);
		radius = input.getDoubleOr("Radius", DEFAULT_RADIUS);
		cracks.load(input);
		// Rechargé : il dort de nouveau, avec toute sa vie.
		entityData.set(DATA_AWAKE, false);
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
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ELDER_GUARDIAN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ELDER_GUARDIAN_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 2.0F;
	}
}
