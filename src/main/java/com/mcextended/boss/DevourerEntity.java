package com.mcextended.boss;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteEvolution;
import com.mcextended.event.EventSpawns;
import com.mcextended.ruby.RubyContent;
import net.minecraft.ChatFormatting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Le Dévoreur des Profondeurs : un mille-pattes cuirassé géant qui dort dans son nid.
 *
 * <p>Tout le combat est porté par l'entité elle-même : un {@code /summon mcextended:devoreur} donne le vrai
 * boss (réveillé directement), celui du nid est endormi jusqu'à ce qu'un joueur approche à 15 blocs ou
 * mine un minerai du nid.
 *
 * <p>Entre deux attaques il fait une pause ({@link #cooldown}). Il choisit au hasard parmi :
 * <ul>
 *   <li><b>Charge</b> : il fonce, mord (Poison II 8 s), puis s'éloigne quelques secondes ;</li>
 *   <li><b>Enfouissement</b> : il disparaît sous terre, le sol tremble là où tu étais, puis il surgit ;</li>
 *   <li><b>Ponte</b> : 3 œufs qui éclosent en 7 s, chacun libère un bébé Dévoreur. Au plus 2 pontes : ensuite il
 *   attend que tous ses bébés (et ses œufs) soient morts ou cassés avant de pouvoir pondre à nouveau.</li>
 * </ul>
 * S'il est blessé, il va parfois manger un minerai du nid pour se soigner (au plus un toutes les 20 s).
 * Sous 30 % de vie : rage.
 *
 * <p>Son corps : la position de l'entité est sa <b>tête</b>. Les 8 segments suivent le chemin de la tête
 * comme les wagons d'un train ({@link #joint}), et chacun porte une boîte de collision
 * ({@link DevourerPartEntity}) : on peut le frapper sur toute sa longueur.
 */
public class DevourerEntity extends Monster {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("devoreur"));

	/** La boîte de la tête : avec la taille ×5, elle fait 2 × 1,5 blocs. Le reste du corps est couvert par les segments. */
	public static final EntityType<DevourerEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.of(DevourerEntity::new, MobCategory.MONSTER)
					.sized(0.4F, 0.3F)
					.eyeHeight(0.13F)
					.fireImmune()
					.clientTrackingRange(10)
					.build(KEY));

	public static final String TAG = "mcextended.devourer";
	private static final EntityDataAccessor<Boolean> DATA_DORMANT = SynchedEntityData.defineId(DevourerEntity.class, EntityDataSerializers.BOOLEAN);
	/** De combien il est enfoncé dans le sol : 0 = dehors, 1 = complètement sous terre. */
	private static final EntityDataAccessor<Float> DATA_SINK = SynchedEntityData.defineId(DevourerEntity.class, EntityDataSerializers.FLOAT);
	private static final Identifier RAGE_MODIFIER = MinecraftExtended.id("devourer_rage");

	// --- Réglages du combat (20 ticks = 1 seconde) ---
	/** Un joueur qui approche à moins de 15 blocs le réveille. */
	public static final double WAKE_RANGE = 15.0;
	/** Distance à laquelle on voit sa barre de vie. */
	private static final double BAR_RANGE = 48.0;
	private static final double TARGET_RANGE = 32.0;
	/** Rayon autour du nid où il cherche des minerais à manger. */
	public static final int HOME_RADIUS = 24;
	/** Distance de morsure, depuis sa tête. */
	private static final double BITE_RANGE = 3.3;
	private static final int POISON_TICKS = 20 * 8;
	private static final int RETREAT_TICKS = 70;
	/** Il s'enfonce dans le sol en 1 s, et en ressort en 0,75 s. */
	private static final int DIG_TICKS = 20;
	private static final int EMERGE_TICKS = 15;
	/** De combien de blocs il descend pour être complètement sous terre. */
	public static final float SINK_DEPTH = 2.3F;
	private static final int HIDDEN_TICKS = 50;
	/** Le sol tremble pendant 1,75 s avant qu'il surgisse. */
	private static final int WARN_TICKS = 35;
	public static final double ERUPT_RADIUS = 3.0;
	private static final float ERUPT_DAMAGE = 20.0F;
	public static final int EGGS = 3;
	private static final int MAX_BABIES = 9;
	/** Au plus 2 pontes, puis il attend que tous ses bébés et œufs aient disparu. */
	public static final int MAX_BROODS = 2;
	private static final float RAGE_THRESHOLD = 0.3F;
	/** 20 s minimum entre deux minerais mangés. */
	public static final int REGEN_COOLDOWN = 20 * 20;
	/** S'il n'arrive pas à atteindre son minerai en 7 s, il abandonne. */
	private static final int REGEN_GIVE_UP = 140;
	/** Il tourne autour du joueur à cette distance entre deux attaques. */
	private static final double ORBIT_RADIUS = 9.0;
	/** Vitesse maximale de rotation (degrés par tick) : il tourne en douceur au lieu de pivoter d'un coup. */
	private static final float TURN = 9.0F;
	private static final float CHARGE_TURN = 13.0F;

	/** Nombre de segments du corps (derrière la tête), comme le modèle. */
	public static final int SEGMENTS = 8;
	/** Écart entre deux segments, en « pixels » du modèle (×{@link #modelUnit()} pour l'avoir en blocs). */
	private static final float SEGMENT_STEP = 5.0F;

	public enum Attack { CHARGE, BURROW, BROOD }

	public enum Phase { IDLE, CHARGE, RETREAT, DIG, HIDDEN, WARN, EMERGE, BROOD, REGEN }

	private final ServerBossEvent bossEvent = new ServerBossEvent(bossName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
	private @Nullable BlockPos home;
	private Phase phase = Phase.IDLE;
	private int phaseTicks;
	private int cooldown = 40;
	private @Nullable Attack lastAttack;
	private @Nullable BlockPos strikePos;
	private @Nullable BlockPos meal;
	private @Nullable BlockPos retreatTo;
	private int regenCooldown;
	private int orbitDir = 1;
	/** Pontes faites depuis que sa descendance a disparu pour la dernière fois. */
	private int broods;
	/** Ses œufs pas encore éclos (ceux qui ont été cassés sont oubliés au prochain comptage). */
	private final List<BlockPos> eggs = new ArrayList<>();
	/** Vrai s'il est né dans un nid (un nid n'a qu'un seul Dévoreur). */
	private boolean fromNest;

	/** Les points du corps : 0 = la tête (sa position), 1 à 8 = les segments. Calculés des deux côtés (serveur et client). */
	private final Vec3[] joints = new Vec3[SEGMENTS + 1];
	private final Vec3[] jointsO = new Vec3[SEGMENTS + 1];
	private boolean jointsReady;
	private float sinkO;
	private final List<DevourerPartEntity> parts = new ArrayList<>();

	public DevourerEntity(EntityType<? extends Monster> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		addTag(TAG);
		setCustomName(bossName());
		xpReward = 0;
		this.moveControl = new SmoothMoveControl(this);
	}

	public static Component bossName() {
		return Component.translatable("mcextended.boss.devoreur").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
	}

	/** Les statistiques du boss (la vie de départ est pleine : elle prend la valeur de MAX_HEALTH). */
	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 600.0)
				.add(Attributes.ATTACK_DAMAGE, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.32)
				.add(Attributes.ARMOR, 12.0)
				.add(Attributes.ARMOR_TOUGHNESS, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 64.0)
				.add(Attributes.SCALE, 5.0)
				.add(Attributes.STEP_HEIGHT, 1.5);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_DORMANT, false);
		builder.define(DATA_SINK, 0.0F);
	}

	@Override
	protected void registerGoals() {
		// Pas d'IA de poisson d'argent : tout le combat est géré dans customServerAiStep.
		this.goalSelector.addGoal(0, new FloatGoal(this));
	}

	// ------------------------------------------------------------------
	// Sommeil et réveil
	// ------------------------------------------------------------------

	/** Endormi (enroulé, immobile) : il attend dans son nid. */
	public boolean isDormant() {
		return entityData.get(DATA_DORMANT);
	}

	public void setDormant(boolean dormant) {
		entityData.set(DATA_DORMANT, dormant);
	}

	public @Nullable BlockPos home() {
		return home;
	}

	public void setHome(BlockPos home) {
		this.home = home.immutable();
	}

	/** Le Dévoreur du nid (sert à éviter qu'un même nid en ait deux). */
	public void markFromNest() {
		this.fromNest = true;
	}

	/** Il se réveille : rugissement, et il cible le joueur qui l'a dérangé. */
	public void wakeUp(ServerLevel level, @Nullable Player player) {
		if (!isDormant()) {
			return;
		}
		setDormant(false);
		phase = Phase.IDLE;
		cooldown = 40;
		if (player != null && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player)) {
			setTarget(player);
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), getX(), getY() + 1.0, getZ(), 150, 2.0, 1.0, 2.0, 0.3);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4.0F, 0.5F);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.0F, 0.4F);
		tell(level, Component.translatable("mcextended.boss.devoreur.wake").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
	}

	// ------------------------------------------------------------------
	// Cerveau
	// ------------------------------------------------------------------

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (tickCount % 40 == 1 && isDuplicate(level)) {
			// Un autre Dévoreur garde déjà ce nid : on n'en garde qu'un.
			discard();
			return;
		}
		bossEvent.setProgress(getHealth() / getMaxHealth());
		if (tickCount % 10 == 0) {
			updateBar(level);
		}
		if (isDormant()) {
			getNavigation().stop();
			if (tickCount % 10 == 0) {
				Player player = level.getNearestPlayer(getX(), getY(), getZ(), WAKE_RANGE, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
				if (player != null) {
					wakeUp(level, player);
				}
			}
			return;
		}
		if (home == null) {
			home = blockPosition();
		}
		if (tickCount % 10 == 0) {
			updateTarget(level);
		}
		updateRage(level);
		if (regenCooldown > 0) {
			regenCooldown--;
		}
		phaseTicks++;
		LivingEntity target = getTarget();
		switch (phase) {
			case IDLE -> idle(level, target);
			case CHARGE -> charge(level, target);
			case RETREAT -> retreat();
			case DIG -> dig(level);
			case HIDDEN -> hidden(level, target);
			case WARN -> warn(level);
			case EMERGE -> emerge(level);
			case BROOD -> brood(level);
			case REGEN -> regen(level);
		}
	}

	private void idle(ServerLevel level, @Nullable LivingEntity target) {
		if (target != null) {
			getLookControl().setLookAt(target, 30.0F, 30.0F);
			circle(level, target);
		}
		if (--cooldown > 0) {
			return;
		}
		// Blessé : il va parfois manger un minerai (toujours, s'il n'a personne à combattre).
		if (getHealth() < getMaxHealth() && regenCooldown <= 0 && random.nextFloat() < (target == null ? 1.0F : 0.35F) && startRegen(level)) {
			return;
		}
		if (target == null) {
			cooldown = 40;
			return;
		}
		List<Attack> choices = availableAttacks(level, lastAttack);
		startAttack(level, choices.get(random.nextInt(choices.size())));
	}

	/** Les attaques possibles : pas deux fois la même de suite, et pas de ponte s'il n'a pas le droit de pondre. */
	public List<Attack> availableAttacks(ServerLevel level, @Nullable Attack last) {
		List<Attack> choices = new ArrayList<>(List.of(Attack.values()));
		choices.remove(last);
		if (!canBrood(level)) {
			choices.remove(Attack.BROOD);
		}
		return choices;
	}

	/**
	 * Entre deux attaques, il ne reste pas planté : il tourne autour du joueur à ~9 blocs, en changeant de
	 * sens de temps en temps. Trop loin, il se rapproche.
	 */
	private void circle(ServerLevel level, LivingEntity target) {
		if (random.nextInt(140) == 0) {
			orbitDir = -orbitDir;
		}
		if (tickCount % 10 != 0 && !getNavigation().isDone()) {
			return;
		}
		double dist = distanceTo(target);
		if (dist > ORBIT_RADIUS * 2.0) {
			getNavigation().moveTo(target, 1.0);
			return;
		}
		// Un point un peu plus loin sur le cercle autour du joueur.
		double angle = Math.atan2(getZ() - target.getZ(), getX() - target.getX()) + orbitDir * 0.7;
		BlockPos aim = BlockPos.containing(target.getX() + Math.cos(angle) * ORBIT_RADIUS, target.getY(), target.getZ() + Math.sin(angle) * ORBIT_RADIUS);
		BlockPos ground = EventSpawns.findGround(level, aim, 4);
		if (ground == null || !getNavigation().moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0.9)) {
			// Un mur de ce côté : il repart dans l'autre sens.
			orbitDir = -orbitDir;
		}
	}

	/** Lance une attaque (utilisé aussi par les tests pour en forcer une). */
	public void startAttack(ServerLevel level, Attack attack) {
		lastAttack = attack;
		getNavigation().stop();
		switch (attack) {
			case CHARGE -> {
				setPhase(Phase.CHARGE);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 0.5F);
			}
			case BURROW -> {
				setPhase(Phase.DIG);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 0.6F);
			}
			case BROOD -> {
				setPhase(Phase.BROOD);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.HOSTILE, 3.0F, 0.4F);
			}
		}
	}

	private void setPhase(Phase phase) {
		this.phase = phase;
		this.phaseTicks = 0;
	}

	private void endAttack() {
		setPhase(Phase.IDLE);
		getNavigation().stop();
		cooldown = (isEnraged() ? 25 : 50) + random.nextInt(20);
		setSink(0.0F);
	}

	// --- Attaque 1 : la charge ---

	private void charge(ServerLevel level, @Nullable LivingEntity target) {
		if (target == null || phaseTicks > 160) {
			endAttack();
			return;
		}
		getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (phaseTicks % 5 == 1) {
			getNavigation().moveTo(target, 1.8);
		}
		if (canBite(target)) {
			bite(level, target);
		}
	}

	private boolean canBite(LivingEntity target) {
		return distanceToSqr(target) < BITE_RANGE * BITE_RANGE && Math.abs(target.getY() - getY()) < 3.0;
	}

	/** Il mord (Poison II 8 s), puis s'éloigne quelques secondes. */
	private void bite(ServerLevel level, LivingEntity target) {
		swing(InteractionHand.MAIN_HAND);
		if (doHurtTarget(level, target)) {
			target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, 1), this);
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 2.0F, 0.5F);
		Vec3 away = position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
		away = away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
		retreatTo = EventSpawns.findGround(level, BlockPos.containing(position().add(away.scale(12.0))), 6);
		setPhase(Phase.RETREAT);
	}

	private void retreat() {
		if (phaseTicks > (isEnraged() ? RETREAT_TICKS / 2 : RETREAT_TICKS)) {
			endAttack();
			return;
		}
		if (retreatTo != null && phaseTicks % 10 == 1) {
			getNavigation().moveTo(retreatTo.getX() + 0.5, retreatTo.getY(), retreatTo.getZ() + 0.5, 1.3);
		}
	}

	// --- Attaque 2 : l'enfouissement ---

	/** Il s'enfonce dans le sol, petit à petit, dans un nuage de cailloux. */
	private void dig(ServerLevel level) {
		setSink(Math.min(1.0F, phaseTicks / (float) DIG_TICKS));
		groundDust(level, 6);
		if (phaseTicks % 4 == 0) {
			BlockState ground = groundBelow(level, blockPosition());
			level.playSound(null, getX(), getY(), getZ(), ground.getSoundType().getBreakSound(), SoundSource.HOSTILE, 2.0F, 0.6F);
		}
		if (phaseTicks >= DIG_TICKS) {
			setBurrowed(true);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 0.4F);
			setPhase(Phase.HIDDEN);
		}
	}

	/** Des débris du sol tout le long de son corps (pendant qu'il s'enfonce ou qu'il ressort). */
	private void groundDust(ServerLevel level, int perJoint) {
		for (int k = 0; k <= SEGMENTS; k += 2) {
			Vec3 at = joint(k);
			BlockState ground = groundBelow(level, BlockPos.containing(at));
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, perJoint, 0.8, 0.2, 0.8, 0.15);
		}
	}

	private static BlockState groundBelow(ServerLevel level, BlockPos pos) {
		BlockState ground = level.getBlockState(pos.below());
		return ground.isAir() ? Blocks.DEEPSLATE.defaultBlockState() : ground;
	}

	private void hidden(ServerLevel level, @Nullable LivingEntity target) {
		if (phaseTicks < (isEnraged() ? HIDDEN_TICKS / 2 : HIDDEN_TICKS)) {
			return;
		}
		if (target == null) {
			setBurrowed(false);
			endAttack();
			return;
		}
		markStrike(target.blockPosition());
	}

	/** Le sol se met à trembler à cet endroit fixe : il surgira ici. */
	public void markStrike(BlockPos pos) {
		strikePos = pos.immutable();
		setPhase(Phase.WARN);
	}

	private void warn(ServerLevel level) {
		if (strikePos == null) {
			setBurrowed(false);
			endAttack();
			return;
		}
		if (phaseTicks % 2 == 0) {
			BlockState ground = level.getBlockState(strikePos.below());
			BlockState shown = ground.isAir() ? Blocks.DEEPSLATE.defaultBlockState() : ground;
			for (int i = 0; i < 12; i++) {
				double angle = random.nextDouble() * Math.PI * 2.0;
				double dist = Math.sqrt(random.nextDouble()) * ERUPT_RADIUS;
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shown), strikePos.getX() + 0.5 + Math.cos(angle) * dist,
						strikePos.getY() + 0.1, strikePos.getZ() + 0.5 + Math.sin(angle) * dist, 2, 0.1, 0.05, 0.1, 0.15);
			}
		}
		if (phaseTicks % 6 == 0) {
			level.playSound(null, strikePos.getX(), strikePos.getY(), strikePos.getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 1.5F, 1.3F);
		}
		if (phaseTicks >= WARN_TICKS) {
			erupt(level);
		}
	}

	/** Il surgit : gros dégâts et projection pour ceux qui sont restés dans la zone. Renvoie le nombre de joueurs touchés. */
	public int erupt(ServerLevel level) {
		BlockPos pos = strikePos != null ? strikePos : blockPosition();
		BlockPos landing = EventSpawns.findGround(level, pos, 4);
		Vec3 center = Vec3.atBottomCenterOf(pos);
		Vec3 at = Vec3.atBottomCenterOf(landing != null ? landing : pos);
		teleportTo(at.x, at.y, at.z);
		resetJoints();
		setSink(1.0F);
		setBurrowed(false);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundBelow(level, BlockPos.containing(at))), at.x, at.y + 0.5, at.z, 150, 1.5, 0.8, 1.5, 0.35);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 3.0F, 1.0F);
		int hit = 0;
		float damage = isEnraged() ? ERUPT_DAMAGE * 1.3F : ERUPT_DAMAGE;
		for (ServerPlayer player : level.players()) {
			double dx = player.getX() - center.x;
			double dz = player.getZ() - center.z;
			if (!EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player) || dx * dx + dz * dz > ERUPT_RADIUS * ERUPT_RADIUS
					|| Math.abs(player.getY() - center.y) > 3.0) {
				continue;
			}
			player.hurtServer(level, damageSources().mobAttack(this), damage);
			Vec3 push = new Vec3(dx, 0.0, dz);
			push = push.lengthSqr() < 0.01 ? Vec3.ZERO : push.normalize().scale(0.8);
			player.setDeltaMovement(push.x, 1.1, push.z);
			player.hurtMarked = true;
			hit++;
		}
		strikePos = null;
		setPhase(Phase.EMERGE);
		return hit;
	}

	/** Il sort du sol en montant, en moins d'une seconde. */
	private void emerge(ServerLevel level) {
		setSink(Math.max(0.0F, 1.0F - phaseTicks / (float) EMERGE_TICKS));
		groundDust(level, 4);
		if (phaseTicks >= EMERGE_TICKS) {
			endAttack();
		}
	}

	/** Sous terre : invisible et intouchable. */
	private void setBurrowed(boolean burrowed) {
		setInvisible(burrowed);
		setInvulnerable(burrowed);
		getNavigation().stop();
	}

	public boolean isBurrowed() {
		return phase == Phase.HIDDEN || phase == Phase.WARN;
	}

	/** 0 = dehors, 1 = complètement sous terre (pour l'animation). */
	public float sink() {
		return entityData.get(DATA_SINK);
	}

	public float sink(float partialTick) {
		return Mth.lerp(partialTick, sinkO, sink());
	}

	private void setSink(float sink) {
		if (sink() != sink) {
			entityData.set(DATA_SINK, sink);
		}
	}

	// --- Attaque 3 : la ponte ---

	private void brood(ServerLevel level) {
		if (phaseTicks == 10 && canBrood(level)) {
			layEggs(level);
		}
		if (phaseTicks >= 30) {
			endAttack();
		}
	}

	/** Pond 3 œufs autour de lui (moins seulement s'il y a déjà trop de bébés). Renvoie le nombre d'œufs pondus. */
	public int layEggs(ServerLevel level) {
		int babies = level.getEntitiesOfClass(BabyDevourerEntity.class, getBoundingBox().inflate(32.0)).size();
		int wanted = Math.max(0, Math.min(EGGS, MAX_BABIES - babies));
		int laid = 0;
		for (BlockPos pos : eggSpots(level, wanted)) {
			level.setBlockAndUpdate(pos, DevourerContent.EGG.defaultBlockState());
			level.sendParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 5, 0.2, 0.2, 0.2, 0.02);
			eggs.add(pos.immutable());
			laid++;
		}
		if (laid > 0) {
			broods++;
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.TURTLE_LAY_EGG, SoundSource.HOSTILE, 3.0F, 0.5F);
		return laid;
	}

	/**
	 * Des places pour les œufs : toutes les cases libres posées sur un sol solide entre 2 et 7 blocs de lui,
	 * mélangées, puis on en garde {@code count} qui ne se touchent pas. Comme on regarde toutes les cases
	 * (et pas quelques tirages au hasard), on en trouve toujours assez dès qu'il y a la place.
	 */
	private List<BlockPos> eggSpots(ServerLevel level, int count) {
		List<BlockPos> candidates = new ArrayList<>();
		BlockPos center = blockPosition();
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				int dist2 = dx * dx + dz * dz;
				if (dist2 < 4 || dist2 > 49) {
					continue;
				}
				BlockPos ground = EventSpawns.findGround(level, center.offset(dx, 0, dz), 3);
				if (ground != null && !candidates.contains(ground) && level.getBlockState(ground).isAir()
						&& level.getBlockState(ground.below()).isFaceSturdy(level, ground.below(), Direction.UP)) {
					candidates.add(ground);
				}
			}
		}
		Collections.shuffle(candidates, new java.util.Random(random.nextLong()));
		List<BlockPos> chosen = new ArrayList<>();
		for (BlockPos pos : candidates) {
			if (chosen.size() >= count) {
				break;
			}
			if (chosen.stream().noneMatch(other -> other.distManhattan(pos) < 3)) {
				chosen.add(pos);
			}
		}
		// Très peu de place : on accepte des œufs côte à côte plutôt que d'en pondre moins.
		for (BlockPos pos : candidates) {
			if (chosen.size() >= count) {
				break;
			}
			if (!chosen.contains(pos)) {
				chosen.add(pos);
			}
		}
		return chosen;
	}

	/**
	 * Peut-il pondre ? Oui tant qu'il a fait moins de 2 pontes. Ensuite il doit attendre que tous ses bébés
	 * soient morts et tous ses œufs éclos ou cassés : alors le compteur repart de zéro.
	 */
	public boolean canBrood(ServerLevel level) {
		if (broods >= MAX_BROODS && offspring(level) == 0) {
			broods = 0;
		}
		return broods < MAX_BROODS;
	}

	/** Le nombre de ses œufs encore en place et de ses bébés encore vivants. */
	public int offspring(ServerLevel level) {
		eggs.removeIf(pos -> level.isLoaded(pos) && !level.getBlockState(pos).is(DevourerContent.EGG));
		UUID me = getUUID();
		int babies = level.getEntitiesOfClass(BabyDevourerEntity.class, getBoundingBox().inflate(96.0),
				baby -> baby.isAlive() && me.equals(baby.owner())).size();
		return eggs.size() + babies;
	}

	/** Un de ses œufs éclot : il l'oublie, et le bébé comptera comme le sien. Renvoie faux si ce n'est pas son œuf. */
	public boolean claimEgg(BlockPos pos) {
		return eggs.remove(pos);
	}

	/** Le nombre de pontes faites depuis la dernière remise à zéro. */
	public int broods() {
		return broods;
	}

	// --- Régénération : il mange un minerai du nid ---

	/** Cherche un minerai près du nid et part le manger. Renvoie faux s'il n'y en a plus, ou s'il a mangé il y a moins de 20 s. */
	public boolean startRegen(ServerLevel level) {
		if (regenCooldown > 0) {
			return false;
		}
		BlockPos ore = findOre(level, true);
		if (ore == null) {
			return false;
		}
		meal = ore;
		setPhase(Phase.REGEN);
		return true;
	}

	private void regen(ServerLevel level) {
		if (meal == null || !isEdibleOre(level.getBlockState(meal))) {
			endAttack();
			return;
		}
		if (phaseTicks % 10 == 1) {
			getNavigation().moveTo(meal.getX() + 0.5, meal.getY(), meal.getZ() + 0.5, 1.1);
		}
		if (position().add(0.0, 0.8, 0.0).distanceToSqr(Vec3.atCenterOf(meal)) < 3.2 * 3.2) {
			eat(level, meal);
		} else if (phaseTicks > REGEN_GIVE_UP) {
			// Il n'arrive pas à l'atteindre : il abandonne (et ne réessaie pas tout de suite).
			meal = null;
			regenCooldown = REGEN_COOLDOWN / 4;
			endAttack();
		}
	}

	/** Le temps (en ticks) avant qu'il puisse remanger un minerai. */
	public int regenCooldown() {
		return regenCooldown;
	}

	private void eat(ServerLevel level, BlockPos ore) {
		if (isBurrowed() || isInvisible()) {
			// Jamais de soin sous terre.
			return;
		}
		BlockState state = level.getBlockState(ore);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ() + 0.5, 40, 0.5, 0.5, 0.5, 0.15);
		level.destroyBlock(ore, false);
		heal(getMaxHealth() * (isEnraged() ? 0.08F : 0.05F));
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 3.0F, 0.3F);
		tell(level, Component.translatable("mcextended.boss.devoreur.devours").withStyle(ChatFormatting.DARK_RED), true);
		meal = null;
		regenCooldown = REGEN_COOLDOWN;
		endAttack();
	}

	/** Le minerai le plus proche de lui, autour de son nid. */
	public @Nullable BlockPos findOre(ServerLevel level) {
		return findOre(level, false);
	}

	/** Avec {@code reachable} : seulement les minerais à hauteur de sa tête (au sol ou en bas des parois), qu'il peut atteindre à pied. */
	public @Nullable BlockPos findOre(ServerLevel level, boolean reachable) {
		BlockPos center = home != null ? home : blockPosition();
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-HOME_RADIUS, -HOME_RADIUS / 2, -HOME_RADIUS), center.offset(HOME_RADIUS, HOME_RADIUS / 2, HOME_RADIUS))) {
			double dist = pos.distToCenterSqr(position());
			boolean low = pos.getY() >= getY() - 2 && pos.getY() <= getY() + 3;
			if (dist < bestDist && (low || !reachable) && isEdibleOre(level.getBlockState(pos))) {
				bestDist = dist;
				best = pos.immutable();
			}
		}
		return best;
	}

	public static boolean isEdibleOre(BlockState state) {
		return EliteEvolution.oreValue(state) > 0 || state.is(RubyContent.DEEPSLATE_RUBY_ORE);
	}

	// ------------------------------------------------------------------
	// Cible, rage, barre de boss
	// ------------------------------------------------------------------

	private void updateTarget(ServerLevel level) {
		LivingEntity target = getTarget();
		boolean valid = target != null && target.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(target)
				&& target.level() == level && distanceToSqr(target) < BAR_RANGE * BAR_RANGE;
		if (!valid) {
			setTarget(level.getNearestPlayer(getX(), getY(), getZ(), TARGET_RANGE, EntitySelector.NO_CREATIVE_OR_SPECTATOR));
		}
	}

	public boolean isEnraged() {
		return getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(RAGE_MODIFIER);
	}

	private void updateRage(ServerLevel level) {
		if (!isEnraged() && getHealth() < getMaxHealth() * RAGE_THRESHOLD) {
			getAttribute(Attributes.MOVEMENT_SPEED).addOrReplacePermanentModifier(
					new AttributeModifier(RAGE_MODIFIER, 0.30, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.0F, 0.8F);
			tell(level, Component.translatable("mcextended.boss.devoreur.rage").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
			cooldown = Math.min(cooldown, 20);
		}
	}

	/**
	 * La barre de vie : visible des joueurs vivants à moins de 48 blocs. Un joueur mort, déconnecté, parti dans
	 * une autre dimension ou réapparu (le jeu crée alors un nouvel objet joueur) est retiré de la barre.
	 */
	private void updateBar(ServerLevel level) {
		for (ServerPlayer player : new ArrayList<>(bossEvent.getPlayers())) {
			if (player.isRemoved() || player.hasDisconnected() || !player.isAlive() || player.level() != level) {
				bossEvent.removePlayer(player);
			}
		}
		for (ServerPlayer player : level.players()) {
			boolean show = !isDormant() && isAlive() && player.isAlive() && player.distanceToSqr(this) < BAR_RANGE * BAR_RANGE;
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

	/** Le joueur ne voit plus l'entité (trop loin, mort, déconnecté, autre dimension) : on lui retire la barre. */
	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bossEvent.removePlayer(player);
	}

	/**
	 * Appelé pour TOUTE disparition de l'entité, y compris quand son tronçon est déchargé (le jeu ne passe alors
	 * pas par {@link #remove}). Sans ça, la barre restait affichée chez le joueur, et une deuxième apparaissait
	 * quand le Dévoreur était rechargé (entité rechargée = nouvelle barre).
	 */
	@Override
	public void onRemoval(RemovalReason reason) {
		bossEvent.removeAllPlayers();
		super.onRemoval(reason);
	}

	/** Un autre Dévoreur du même nid existe déjà (des deux, c'est toujours le même qui reste). */
	private boolean isDuplicate(ServerLevel level) {
		if (!fromNest || home == null) {
			return false;
		}
		BlockPos nest = home;
		UUID me = getUUID();
		return !level.getEntitiesOfClass(DevourerEntity.class, new AABB(nest).inflate(HOME_RADIUS * 2.0),
				other -> other != this && other.isAlive() && other.fromNest && nest.equals(other.home) && other.getUUID().compareTo(me) < 0).isEmpty();
	}

	public Phase phase() {
		return phase;
	}

	/** Pour les tests : retarde sa prochaine attaque. */
	public void setCooldown(int ticks) {
		cooldown = ticks;
	}

	private void tell(ServerLevel level, Component message, boolean actionBar) {
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(this) < BAR_RANGE * BAR_RANGE) {
				player.displayClientMessage(message, actionBar);
			}
		}
	}

	// ------------------------------------------------------------------
	// Dégâts, mort, sauvegarde
	// ------------------------------------------------------------------

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isInvulnerableTo(level, source)) {
			return false;
		}
		Entity attacker = source.getEntity();
		if (isDormant()) {
			wakeUp(level, attacker instanceof Player player ? player : null);
		}
		if (getTarget() == null && attacker instanceof Player player && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player)) {
			setTarget(player);
		}
		return super.hurtServer(level, source, amount);
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !isRemoved() && !dead;
		super.die(source);
		if (first && level() instanceof ServerLevel level) {
			bossEvent.removeAllPlayers();
			ServerPlayer killer = source.getEntity() instanceof ServerPlayer player ? player : null;
			if (killer == null && level.getNearestPlayer(this, 64.0) instanceof ServerPlayer nearest) {
				killer = nearest;
			}
			DevourerRewards.give(level, this, killer);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		bossEvent.removeAllPlayers();
		for (DevourerPartEntity part : parts) {
			part.discard();
		}
		parts.clear();
		super.remove(reason);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Dormant", isDormant());
		output.storeNullable("Home", BlockPos.CODEC, home);
		output.putBoolean("Nest", fromNest);
		output.putInt("Broods", broods);
		output.store("Eggs", BlockPos.CODEC.listOf(), List.copyOf(eggs));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setDormant(input.getBooleanOr("Dormant", false));
		entityData.set(DATA_SINK, 0.0F);
		home = input.read("Home", BlockPos.CODEC).orElse(null);
		fromNest = input.getBooleanOr("Nest", false);
		broods = input.getIntOr("Broods", 0);
		eggs.clear();
		eggs.addAll(input.read("Eggs", BlockPos.CODEC.listOf()).orElse(List.of()));
		// S'il a été sauvegardé sous terre, il ressort.
		setInvisible(false);
		setInvulnerable(false);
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
		return !isDormant() && !isBurrowed() && super.isPushable();
	}

	// ------------------------------------------------------------------
	// Le corps : segments qui suivent la tête, boîtes de collision, rotation douce
	// ------------------------------------------------------------------

	@Override
	public void tick() {
		super.tick();
		updateJoints();
		if (!level().isClientSide()) {
			updateParts();
		}
	}

	@Override
	public void baseTick() {
		sinkO = sink();
		super.baseTick();
	}

	/** Le corps est toujours aligné sur la tête (sa rotation est déjà adoucie par {@link SmoothMoveControl}). */
	@Override
	protected void tickHeadTurn(float yBodyRotTarget) {
		this.yBodyRot = this.getYRot();
	}

	/** Taille d'un « pixel » du modèle, en blocs (le modèle est dessiné à moitié, puis agrandi ×5). */
	public float modelUnit() {
		return getScale() * 0.5F / 16.0F;
	}

	/** Le point n° {@code k} du corps : 0 = la tête, 1 à 8 = les segments. */
	public Vec3 joint(int k) {
		return jointsReady ? joints[k] : straightJoint(k);
	}

	/** Le même point, entre deux ticks (pour un affichage fluide). */
	public Vec3 joint(int k, float partialTick) {
		if (!jointsReady) {
			return straightJoint(k);
		}
		return jointsO[k].lerp(joints[k], partialTick);
	}

	/** Le corps bien droit derrière la tête. */
	private Vec3 straightJoint(int k) {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		double step = SEGMENT_STEP * modelUnit() * k;
		return position().add(Mth.sin(yaw) * step, 0.0, -Mth.cos(yaw) * step);
	}

	/** Endormi : la même spirale que le modèle ({@code DevourerModel.coil}). */
	private Vec3 coiledJoint(int k) {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		float angle = k * 0.62F;
		float radius = 9.0F - k * 0.4F;
		// x du modèle = vers la gauche de la bête, -z du modèle = vers l'avant.
		double mx = Mth.cos(angle) * radius * modelUnit();
		double mz = Mth.sin(angle) * radius * modelUnit();
		double leftX = Mth.cos(yaw);
		double leftZ = Mth.sin(yaw);
		double fwdX = -Mth.sin(yaw);
		double fwdZ = Mth.cos(yaw);
		return position().add(mx * leftX - mz * fwdX, 0.0, mx * leftZ - mz * fwdZ);
	}

	/** Remet le corps bien droit (après une téléportation, pour ne pas l'étirer à travers la salle). */
	public void resetJoints() {
		for (int k = 0; k <= SEGMENTS; k++) {
			joints[k] = straightJoint(k);
			jointsO[k] = joints[k];
		}
		jointsReady = true;
	}

	/**
	 * Chaque segment suit celui de devant comme un wagon : il se place à distance fixe, dans la direction où
	 * il se trouve déjà. Le corps épouse donc le chemin pris par la tête.
	 */
	private void updateJoints() {
		if (!jointsReady || joints[0].distanceToSqr(position()) > 16.0) {
			resetJoints();
		}
		for (int k = 0; k <= SEGMENTS; k++) {
			jointsO[k] = joints[k];
		}
		if (isDormant()) {
			for (int k = 0; k <= SEGMENTS; k++) {
				joints[k] = coiledJoint(k);
			}
			return;
		}
		joints[0] = position();
		double step = SEGMENT_STEP * modelUnit();
		for (int k = 1; k <= SEGMENTS; k++) {
			Vec3 front = joints[k - 1];
			Vec3 offset = joints[k].subtract(front);
			Vec3 flat = new Vec3(offset.x, 0.0, offset.z);
			if (flat.lengthSqr() < 1.0E-4) {
				flat = straightJoint(1).subtract(position());
			}
			flat = flat.normalize().scale(step);
			// En hauteur, il suit doucement le segment de devant (marches, pentes).
			double y = Mth.lerp(0.35, joints[k].y, front.y);
			joints[k] = new Vec3(front.x + flat.x, y, front.z + flat.z);
		}
	}

	/** Crée (ou recrée) les boîtes de collision des segments. */
	private void updateParts() {
		if (!isAlive() || tickCount < 2) {
			return;
		}
		parts.removeIf(Entity::isRemoved);
		if (parts.size() == SEGMENTS) {
			return;
		}
		for (DevourerPartEntity part : parts) {
			part.discard();
		}
		parts.clear();
		for (int k = 1; k <= SEGMENTS; k++) {
			DevourerPartEntity part = new DevourerPartEntity(this, k);
			parts.add(part);
			level().addFreshEntity(part);
		}
	}

	/** Les boîtes de collision des segments (côté serveur). */
	public List<DevourerPartEntity> parts() {
		return parts;
	}

	/**
	 * Comme le déplacement normal des monstres, mais il tourne de quelques degrés par tick au lieu de
	 * pivoter d'un coup, et ralentit quand il doit faire demi-tour : ses virages sont des courbes.
	 */
	private static class SmoothMoveControl extends MoveControl {
		private final DevourerEntity devourer;

		SmoothMoveControl(DevourerEntity devourer) {
			super(devourer);
			this.devourer = devourer;
		}

		@Override
		public void tick() {
			if (operation != Operation.MOVE_TO) {
				super.tick();
				return;
			}
			operation = Operation.WAIT;
			double dx = wantedX - mob.getX();
			double dz = wantedZ - mob.getZ();
			double dy = wantedY - mob.getY();
			if (dx * dx + dy * dy + dz * dz < 2.5E-7) {
				mob.setZza(0.0F);
				return;
			}
			float wanted = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
			float turn = devourer.phase() == Phase.CHARGE ? CHARGE_TURN : TURN;
			if (devourer.isEnraged()) {
				turn *= 1.3F;
			}
			mob.setYRot(rotlerp(mob.getYRot(), wanted, turn));
			float off = Math.abs(Mth.wrapDegrees(wanted - mob.getYRot()));
			// Face à sa cible : pleine vitesse. De côté ou derrière : il ralentit pour tourner sur place.
			float factor = off > 100.0F ? 0.2F : Math.max(0.3F, Mth.cos(off * Mth.DEG_TO_RAD));
			mob.setSpeed((float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)) * factor);
			if (dy > mob.maxUpStep() && dx * dx + dz * dz < Math.max(1.0F, mob.getBbWidth())) {
				mob.getJumpControl().jump();
			}
		}
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return isDormant() ? null : SoundEvents.SILVERFISH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SILVERFISH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SILVERFISH_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		this.playSound(SoundEvents.SILVERFISH_STEP, 0.6F, 0.5F);
	}

	@Override
	public float getVoicePitch() {
		return 0.4F;
	}

	/** Pour la barre de vie : la zone où il est visible des joueurs. */
	public AABB barArea() {
		return getBoundingBox().inflate(BAR_RANGE);
	}
}
