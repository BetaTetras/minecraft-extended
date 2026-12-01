package com.mcextended.boss;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteEvolution;
import com.mcextended.event.EventSpawns;
import com.mcextended.ruby.RubyContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
 *   <li><b>Ponte</b> : 3 œufs qui éclosent en 3 s, chacun libère un bébé Dévoreur.</li>
 * </ul>
 * S'il est blessé, il va parfois manger un minerai du nid pour se soigner. Sous 30 % de vie : rage.
 */
public class DevourerEntity extends Monster {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("devoreur"));

	/** Même gabarit de base que le poisson d'argent : avec la taille ×5, la boîte de collision fait 2 × 1,5 blocs. */
	public static final EntityType<DevourerEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.of(DevourerEntity::new, MobCategory.MONSTER)
					.sized(0.4F, 0.3F)
					.eyeHeight(0.13F)
					.fireImmune()
					.clientTrackingRange(10)
					.build(KEY));

	public static final String TAG = "mcextended.devourer";
	private static final EntityDataAccessor<Boolean> DATA_DORMANT = SynchedEntityData.defineId(DevourerEntity.class, EntityDataSerializers.BOOLEAN);
	private static final Identifier RAGE_MODIFIER = MinecraftExtended.id("devourer_rage");

	// --- Réglages du combat (20 ticks = 1 seconde) ---
	/** Un joueur qui approche à moins de 15 blocs le réveille. */
	public static final double WAKE_RANGE = 15.0;
	/** Distance à laquelle on voit sa barre de vie. */
	private static final double BAR_RANGE = 48.0;
	private static final double TARGET_RANGE = 32.0;
	/** Rayon autour du nid où il cherche des minerais à manger. */
	public static final int HOME_RADIUS = 16;
	/** Sa tête est loin devant le centre de son corps : il mord à cette distance. */
	private static final double BITE_RANGE = 4.5;
	private static final int POISON_TICKS = 20 * 8;
	private static final int RETREAT_TICKS = 70;
	private static final int DIG_TICKS = 20;
	private static final int HIDDEN_TICKS = 50;
	/** Le sol tremble pendant 1,75 s avant qu'il surgisse. */
	private static final int WARN_TICKS = 35;
	public static final double ERUPT_RADIUS = 3.0;
	private static final float ERUPT_DAMAGE = 20.0F;
	public static final int EGGS = 3;
	private static final int MAX_BABIES = 9;
	private static final float RAGE_THRESHOLD = 0.3F;

	public enum Attack { CHARGE, BURROW, BROOD }

	public enum Phase { IDLE, CHARGE, RETREAT, DIG, HIDDEN, WARN, BROOD, REGEN }

	private final ServerBossEvent bossEvent = new ServerBossEvent(bossName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20);
	private @Nullable BlockPos home;
	private Phase phase = Phase.IDLE;
	private int phaseTicks;
	private int cooldown = 40;
	private @Nullable Attack lastAttack;
	private @Nullable BlockPos strikePos;
	private @Nullable BlockPos meal;
	private @Nullable BlockPos retreatTo;

	public DevourerEntity(EntityType<? extends Monster> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		addTag(TAG);
		setCustomName(bossName());
		xpReward = 0;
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
		phaseTicks++;
		LivingEntity target = getTarget();
		switch (phase) {
			case IDLE -> idle(level, target);
			case CHARGE -> charge(level, target);
			case RETREAT -> retreat();
			case DIG -> dig(level);
			case HIDDEN -> hidden(level, target);
			case WARN -> warn(level);
			case BROOD -> brood(level);
			case REGEN -> regen(level);
		}
	}

	private void idle(ServerLevel level, @Nullable LivingEntity target) {
		if (target != null) {
			getLookControl().setLookAt(target, 30.0F, 30.0F);
			if (tickCount % 10 == 0) {
				if (distanceToSqr(target) > 10 * 10) {
					getNavigation().moveTo(target, 0.9);
				} else {
					getNavigation().stop();
				}
			}
		}
		if (--cooldown > 0) {
			return;
		}
		// Blessé : il va parfois manger un minerai (toujours, s'il n'a personne à combattre).
		if (getHealth() < getMaxHealth() && random.nextFloat() < (target == null ? 1.0F : 0.35F) && startRegen(level)) {
			return;
		}
		if (target == null) {
			cooldown = 40;
			return;
		}
		Attack attack;
		do {
			attack = Attack.values()[random.nextInt(Attack.values().length)];
		} while (attack == lastAttack);
		startAttack(level, attack);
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

	private void dig(ServerLevel level) {
		BlockState ground = level.getBlockState(blockPosition().below());
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.DEEPSLATE.defaultBlockState() : ground),
				getX(), getY() + 0.3, getZ(), 20, 1.5, 0.3, 1.5, 0.2);
		if (phaseTicks >= DIG_TICKS) {
			setBurrowed(true);
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 0.4F);
			setPhase(Phase.HIDDEN);
		}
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
		setBurrowed(false);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), at.x, at.y + 0.5, at.z, 150, 1.5, 0.8, 1.5, 0.35);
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
		endAttack();
		return hit;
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

	// --- Attaque 3 : la ponte ---

	private void brood(ServerLevel level) {
		if (phaseTicks == 10) {
			layEggs(level);
		}
		if (phaseTicks >= 30) {
			endAttack();
		}
	}

	/** Pond jusqu'à 3 œufs autour de lui (moins s'il y a déjà trop de bébés). Renvoie le nombre d'œufs pondus. */
	public int layEggs(ServerLevel level) {
		int babies = level.getEntitiesOfClass(BabyDevourerEntity.class, getBoundingBox().inflate(32.0)).size();
		int laid = 0;
		for (int i = 0; i < EGGS && babies + laid < MAX_BABIES; i++) {
			BlockPos pos = EventSpawns.findStandingPos(level, blockPosition(), 3, 6, random, 12);
			if (pos != null && level.getBlockState(pos).isAir()) {
				level.setBlockAndUpdate(pos, DevourerContent.EGG.defaultBlockState());
				level.sendParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 5, 0.2, 0.2, 0.2, 0.02);
				laid++;
			}
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.TURTLE_LAY_EGG, SoundSource.HOSTILE, 3.0F, 0.5F);
		return laid;
	}

	// --- Régénération : il mange un minerai du nid ---

	/** Cherche un minerai près du nid et part le manger. Renvoie faux s'il n'y en a plus. */
	public boolean startRegen(ServerLevel level) {
		BlockPos ore = findOre(level);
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
			getNavigation().moveTo(meal.getX() + 0.5, meal.getY(), meal.getZ() + 0.5, 1.2);
		}
		if (position().distanceToSqr(Vec3.atCenterOf(meal)) < 4.5 * 4.5) {
			eat(level, meal);
		} else if (phaseTicks > 100) {
			// Il n'arrive pas à l'atteindre : il plonge dans la roche et ressort à côté.
			burrowTo(level, meal);
			eat(level, meal);
		}
	}

	private void eat(ServerLevel level, BlockPos ore) {
		BlockState state = level.getBlockState(ore);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ() + 0.5, 40, 0.5, 0.5, 0.5, 0.15);
		level.destroyBlock(ore, false);
		heal(getMaxHealth() * (isEnraged() ? 0.08F : 0.05F));
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 3.0F, 0.3F);
		tell(level, Component.translatable("mcextended.boss.devoreur.devours").withStyle(ChatFormatting.DARK_RED), true);
		meal = null;
		endAttack();
	}

	private void burrowTo(ServerLevel level, BlockPos target) {
		BlockPos landing = EventSpawns.findStandingPos(level, target, 0, 2, random, 8);
		if (landing == null) {
			return;
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), getX(), getY() + 0.5, getZ(), 60, 1.0, 0.5, 1.0, 0.2);
		teleportTo(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), getX(), getY() + 0.5, getZ(), 60, 1.0, 0.5, 1.0, 0.2);
	}

	/** Le minerai le plus proche de lui, autour de son nid. */
	public @Nullable BlockPos findOre(ServerLevel level) {
		BlockPos center = home != null ? home : blockPosition();
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-HOME_RADIUS, -HOME_RADIUS / 2, -HOME_RADIUS), center.offset(HOME_RADIUS, HOME_RADIUS / 2, HOME_RADIUS))) {
			double dist = pos.distToCenterSqr(position());
			if (dist < bestDist && isEdibleOre(level.getBlockState(pos))) {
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

	private void updateBar(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			boolean show = !isDormant() && isAlive() && player.distanceToSqr(this) < BAR_RANGE * BAR_RANGE;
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
		super.remove(reason);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Dormant", isDormant());
		output.storeNullable("Home", BlockPos.CODEC, home);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setDormant(input.getBooleanOr("Dormant", false));
		home = input.read("Home", BlockPos.CODEC).orElse(null);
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
	// Comme un poisson d'argent : corps aligné sur la tête, sons
	// ------------------------------------------------------------------

	@Override
	public void tick() {
		this.yBodyRot = this.getYRot();
		super.tick();
	}

	@Override
	public void setYBodyRot(float rot) {
		this.setYRot(rot);
		super.setYBodyRot(rot);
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
