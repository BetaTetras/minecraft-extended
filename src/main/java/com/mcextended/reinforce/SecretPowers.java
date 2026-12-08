package com.mcextended.reinforce;

import com.mcextended.MinecraftExtended;
import com.mcextended.boss.DevourerEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Les pouvoirs des 7 secrets. Les déplacements (Aile d'ange, Propulseur) se font chez le joueur, comme le vol
 * avec des fusées : le client applique la poussée et prévient le serveur, qui montre les particules aux autres.
 */
public final class SecretPowers {
	// --- Élan ---
	/** +15 % de vitesse par seconde de sprint… */
	public static final double ELAN_PER_SECOND = 0.15;
	/** … jusqu'à +75 % (au bout de 5 s = {@link #ELAN_FULL_TICKS}). */
	public static final double ELAN_MAX = 0.75;
	public static final int ELAN_FULL_TICKS = 100;
	/** À plein élan : hauteur de marche en plus (0,6 → 1,1 bloc) et distance horizontale des sauts ×1,5. */
	public static final double ELAN_STEP = 0.5;
	public static final double ELAN_JUMP = 1.5;
	public static final Identifier ELAN_MODIFIER = MinecraftExtended.id("secret/elan");
	public static final Identifier ELAN_STEP_MODIFIER = MinecraftExtended.id("secret/elan_step");

	// --- Propulseur ---
	/** Temps de vol total, rechargé en touchant le sol (3 s). */
	public static final int JETPACK_TICKS = 60;
	/** Vitesse de montée maximale (blocs par tick) et poussée par tick. */
	public static final double JETPACK_MAX_UP = 0.32;
	public static final double JETPACK_ACCEL = 0.16;

	// --- Collecteur d'âmes ---
	public static final int MAX_SOULS = 10;
	/** Dégâts d'un tir (une âme). */
	public static final float SHOT_DAMAGE = 5.0F;
	/** Délai entre deux tirs : 0,25 s. */
	public static final int SHOT_COOLDOWN = 5;
	public static final double LASER_RANGE = 24.0;

	// --- Aile d'ange ---
	/** Freinage (touche reculer) : vitesse gardée par tick, jusqu'à une vitesse de plané lente (blocs par tick). */
	public static final double BRAKE_FACTOR = 0.93;
	public static final double BRAKE_MIN_SPEED = 0.45;

	/** Les joueurs qui ont frappé ce monstre en portant la Couronne : il les attaque de nouveau. */
	public static final AttachmentType<List<UUID>> PROVOKED = AttachmentRegistry.createPersistent(
			MinecraftExtended.id("provoked"), UUIDUtil.CODEC.listOf());

	/** Ticks de sprint en cours (Élan), dernière position et distances pas encore comptées, par joueur. */
	private static final Map<UUID, Integer> SPRINT = new HashMap<>();
	private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
	private static final Map<UUID, double[]> PENDING = new HashMap<>();

	/** Message « j'utilise la propulsion des élytres » (Aile d'ange), envoyé à chaque tick de poussée. */
	public record Boost() implements CustomPacketPayload {
		public static final Type<Boost> TYPE = new Type<>(MinecraftExtended.id("angel_wing_boost"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Boost> CODEC = StreamCodec.unit(new Boost());

		@Override
		public Type<Boost> type() {
			return TYPE;
		}
	}

	/** Message « le jetpack pousse » (Propulseur), envoyé à chaque tick de poussée. */
	public record Thrust() implements CustomPacketPayload {
		public static final Type<Thrust> TYPE = new Type<>(MinecraftExtended.id("jetpack_thrust"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Thrust> CODEC = StreamCodec.unit(new Thrust());

		@Override
		public Type<Thrust> type() {
			return TYPE;
		}
	}

	private SecretPowers() {
	}

	static void register() {
		PayloadTypeRegistry.playC2S().register(Boost.TYPE, Boost.CODEC);
		PayloadTypeRegistry.playC2S().register(Thrust.TYPE, Thrust.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Boost.TYPE, (payload, context) -> onBoost(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(Thrust.TYPE, (payload, context) -> onThrust(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(SecretPowers::tick);
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (Reinforcement.has(player.getMainHandItem(), ReinforceSecret.DESINTEGRATEUR)) {
				ReinforceSecrets.addProgress(player, player.getMainHandItem(), 1);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			markProvoked(entity, source);
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			// Un coup reçu retire la moitié de l'élan.
			if (entity instanceof ServerPlayer player && taken > 0) {
				SPRINT.computeIfPresent(player.getUUID(), (id, ticks) -> ticks / 2);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(SecretPowers::onDeath);
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
			if (reinforcement == null || !reinforcement.has(ReinforceSecret.COLLECTEUR) || reinforcement.souls() <= 0) {
				return InteractionResult.PASS;
			}
			if (player.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.FAIL;
			}
			if (player instanceof ServerPlayer serverPlayer) {
				fireSoul(serverPlayer, stack);
				player.getCooldowns().addCooldown(stack, SHOT_COOLDOWN);
			}
			return InteractionResult.SUCCESS;
		});
	}

	// ==================================================================
	// S1 Immortel
	// ==================================================================

	/**
	 * Appelé par {@code ReinforceSecretPlayerMixin} avec les dégâts après l'armure. Les dégâts normaux touchent la vie
	 * comme d'habitude ; seul un coup qui devrait tuer est annulé, et coûte 1 niveau d'XP à la place (la vie reste où
	 * elle était). Sans niveau, le joueur meurt normalement. Pas contre le vide ni {@code /kill}.
	 */
	public static float absorbWithXp(Player player, DamageSource source, float amount) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		if (amount <= 0 || !Reinforcement.has(chest, ReinforceSecret.IMMORTEL) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| !(player instanceof ServerPlayer serverPlayer) || player.experienceLevel <= 0
				|| amount - player.getAbsorptionAmount() < player.getHealth()) {
			return amount;
		}
		serverPlayer.setExperienceLevels(player.experienceLevel - 1);
		ReinforceSecrets.addProgress(player, chest, 1);
		ServerLevel world = serverPlayer.level();
		world.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 0.5F);
		world.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 0.7F);
		world.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 15, 0.3, 0.5, 0.3, 0.5);
		world.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 4, 0.3, 0.5, 0.3, 0.0);
		return 0.0F;
	}

	// ==================================================================
	// S2 Désintégrateur
	// ==================================================================

	/** Appelé par {@code ReinforceSecretBlockMixin} : tout bloc cassable se casse d'un coup (pas la bedrock). */
	public static float destroyProgress(float progress, BlockState state, Player player, BlockGetter level, BlockPos pos) {
		if (Reinforcement.has(player.getMainHandItem(), ReinforceSecret.DESINTEGRATEUR) && state.getDestroySpeed(level, pos) >= 0) {
			return Math.max(progress, 1.0F);
		}
		return progress;
	}

	// ==================================================================
	// S3 Aile d'ange
	// ==================================================================

	public static boolean hasAngelWing(Player player) {
		return Reinforcement.has(player.getItemBySlot(EquipmentSlot.CHEST), ReinforceSecret.AILE_ANGE);
	}

	/** La poussée d'une fusée, sans fusée (appelée chez le joueur à chaque tick où il avance en planant). */
	public static void angelBoost(Player player) {
		Vec3 look = player.getLookAngle();
		Vec3 motion = player.getDeltaMovement();
		player.setDeltaMovement(motion.add(look.x * 0.1 + (look.x * 1.5 - motion.x) * 0.5,
				look.y * 0.1 + (look.y * 1.5 - motion.y) * 0.5, look.z * 0.1 + (look.z * 1.5 - motion.z) * 0.5));
	}

	/** Le freinage (touche reculer en planant) : ralentit doucement, jamais sous une vitesse de plané lente. */
	public static void angelBrake(Player player) {
		Vec3 motion = player.getDeltaMovement();
		double speed = motion.length();
		if (speed > BRAKE_MIN_SPEED) {
			player.setDeltaMovement(motion.scale(Math.max(BRAKE_FACTOR, BRAKE_MIN_SPEED / speed)));
		}
	}

	private static void onBoost(ServerPlayer player) {
		if (hasAngelWing(player) && player.isFallFlying()) {
			// Une petite traînée d'étincelles derrière le joueur.
			Vec3 back = player.position().subtract(player.getLookAngle().scale(0.6));
			player.level().sendParticles(ParticleTypes.FIREWORK, back.x, back.y + 0.4, back.z, 2, 0.1, 0.1, 0.1, 0.02);
			player.level().sendParticles(ParticleTypes.END_ROD, back.x, back.y + 0.4, back.z, 1, 0.05, 0.05, 0.05, 0.0);
		}
	}

	// ==================================================================
	// S4 Couronne des ténèbres
	// ==================================================================

	/** Appelé par {@code ReinforceSecretMobMixin} : la cible que le monstre a le droit de prendre. */
	public static LivingEntity filterTarget(Mob mob, LivingEntity target) {
		return target != null && ignores(mob, target) ? null : target;
	}

	/** Le monstre ignore-t-il ce joueur (Couronne portée, monstre pas boss, jamais frappé par lui) ? */
	public static boolean ignores(Mob mob, LivingEntity target) {
		return target instanceof Player player && Reinforcement.has(player.getItemBySlot(EquipmentSlot.HEAD), ReinforceSecret.COURONNE)
				&& mob instanceof Enemy && !isBoss(mob) && !mob.getAttachedOrElse(PROVOKED, List.of()).contains(player.getUUID());
	}

	/** Les boss attaquent quand même (les élites du mod comptent comme des monstres normaux). */
	public static boolean isBoss(Mob mob) {
		return mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Warden || mob instanceof ElderGuardian
				|| mob instanceof DevourerEntity;
	}

	private static void markProvoked(LivingEntity entity, DamageSource source) {
		if (entity instanceof Mob mob && source.getEntity() instanceof Player player
				&& Reinforcement.has(player.getItemBySlot(EquipmentSlot.HEAD), ReinforceSecret.COURONNE)) {
			List<UUID> provoked = mob.getAttachedOrElse(PROVOKED, List.of());
			if (!provoked.contains(player.getUUID())) {
				List<UUID> list = new ArrayList<>(provoked);
				list.add(player.getUUID());
				mob.setAttached(PROVOKED, list);
			}
		}
	}

	/** Une fois par seconde : les monstres qui visaient déjà le porteur de la Couronne le lâchent. */
	private static void calmMonsters(ServerPlayer player) {
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32), mob -> ignores(mob, player))) {
			if (mob.getTarget() == player) {
				mob.setTarget(null);
			}
			if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
					&& mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
				mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
			}
		}
	}

	// ==================================================================
	// S5 Élan
	// ==================================================================

	/** Le bonus de vitesse d'Élan pour ce nombre de ticks de sprint (par paliers de 3 %, un tous les 4 ticks). */
	public static double elanBonus(int sprintTicks) {
		double bonus = Math.min(ELAN_MAX, ELAN_PER_SECOND * sprintTicks / 20.0);
		return Math.floor(bonus * 100 / 3 + 1e-6) * 3 / 100.0;
	}

	/** L'élan en cours (bonus de vitesse d'Élan), lu sur l'attribut : marche aussi chez le joueur. */
	public static double elanAmount(Player player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeModifier modifier = speed == null ? null : speed.getModifier(ELAN_MODIFIER);
		return modifier == null ? 0 : modifier.amount();
	}

	/** Plein élan (+75 %) : marches d'un bloc, sauts plus longs, traînée de vent. */
	public static boolean elanFull(Player player) {
		return elanAmount(player) >= ELAN_MAX - 1e-6;
	}

	/** Appelé après un saut ({@code ReinforceJumpMixin}) : à plein élan, le saut porte 50 % plus loin. */
	public static void elanJump(Player player) {
		if (elanFull(player)) {
			Vec3 motion = player.getDeltaMovement();
			player.setDeltaMovement(motion.x * ELAN_JUMP, motion.y, motion.z * ELAN_JUMP);
		}
	}

	/** Le sprint ne coûte pas de faim tant que l'élan est actif ({@code ReinforceHungerMixin}). */
	public static boolean sprintCostsFood(Player player) {
		return !(player.isSprinting() && elanAmount(player) > 0);
	}

	private static void elan(ServerPlayer player, double moved) {
		boolean active = Reinforcement.has(player.getItemBySlot(EquipmentSlot.LEGS), ReinforceSecret.ELAN) && player.isSprinting();
		int ticks = 0;
		if (active) {
			ticks = SPRINT.merge(player.getUUID(), 1, (a, b) -> Math.min(ELAN_FULL_TICKS, a + b));
			addPending(player, ReinforceSecret.ELAN, moved);
		} else {
			SPRINT.remove(player.getUUID());
		}
		boolean full = ticks >= ELAN_FULL_TICKS;
		AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
		if (full != step.hasModifier(ELAN_STEP_MODIFIER)) {
			if (full) {
				step.addOrUpdateTransientModifier(new AttributeModifier(ELAN_STEP_MODIFIER, ELAN_STEP, AttributeModifier.Operation.ADD_VALUE));
			} else {
				step.removeModifier(ELAN_STEP_MODIFIER);
			}
		}
		if (full && player.tickCount % 2 == 0) {
			Vec3 back = player.position().subtract(player.getLookAngle().multiply(1, 0, 1).normalize().scale(0.5));
			player.level().sendParticles(ParticleTypes.SMALL_GUST, back.x, back.y + 0.3, back.z, 1, 0.15, 0.1, 0.15, 0.0);
		}
		double bonus = elanBonus(ticks);
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		AttributeModifier current = speed.getModifier(ELAN_MODIFIER);
		if (bonus <= 0) {
			if (current != null) {
				speed.removeModifier(ELAN_MODIFIER);
			}
		} else if (current == null || Math.abs(current.amount() - bonus) > 1e-6) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(ELAN_MODIFIER, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	// ==================================================================
	// S6 Propulseur
	// ==================================================================

	public static boolean hasJetpack(Player player) {
		return Reinforcement.has(player.getItemBySlot(EquipmentSlot.FEET), ReinforceSecret.PROPULSEUR);
	}

	/**
	 * Une poussée vers le haut (appelée chez le joueur à chaque tick où il tient saut en l'air). Ne freine jamais
	 * un saut plus rapide (Méga saut). Renvoie {@code true} si elle a poussé (et donc usé du carburant).
	 */
	public static boolean jetpackThrust(Player player) {
		Vec3 motion = player.getDeltaMovement();
		if (motion.y >= JETPACK_MAX_UP) {
			return false;
		}
		player.setDeltaMovement(motion.x, Math.min(JETPACK_MAX_UP, motion.y + JETPACK_ACCEL), motion.z);
		player.resetFallDistance();
		return true;
	}

	private static void onThrust(ServerPlayer player) {
		if (!hasJetpack(player)) {
			return;
		}
		player.resetFallDistance();
		ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.SMALL_FLAME, player.getX(), player.getY() - 0.1, player.getZ(), 3, 0.12, 0.05, 0.12, 0.01);
		level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() - 0.2, player.getZ(), 1, 0.1, 0.05, 0.1, 0.01);
		if (player.tickCount % 5 == 0) {
			level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.12F, 1.8F);
		}
	}

	// ==================================================================
	// S7 Collecteur d'âmes
	// ==================================================================

	private static void onDeath(LivingEntity entity, DamageSource source) {
		if (!(entity instanceof Enemy) || !(source.getEntity() instanceof ServerPlayer player) || !source.is(DamageTypes.PLAYER_ATTACK)) {
			return;
		}
		ItemStack sword = player.getMainHandItem();
		Reinforcement reinforcement = sword.get(ReinforceContent.REINFORCEMENT);
		if (reinforcement == null || !reinforcement.has(ReinforceSecret.COLLECTEUR)) {
			return;
		}
		if (reinforcement.souls() < MAX_SOULS) {
			sword.set(ReinforceContent.REINFORCEMENT, reinforcement.withSouls(reinforcement.souls() + 1));
			ServerLevel level = player.level();
			level.sendParticles(ParticleTypes.SOUL, entity.getX(), entity.getY() + entity.getBbHeight() / 2, entity.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
			level.playSound(null, entity.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
		}
		ReinforceSecrets.addProgress(player, sword, 1);
	}

	/**
	 * Clic droit : une âme part en un rayon droit (24 blocs, arrêté par les blocs) qui traverse les créatures et
	 * fait 5 dégâts à chacune (sans attendre la fin de leur temps d'invulnérabilité, pour enchaîner les tirs).
	 * Renvoie le nombre de créatures touchées.
	 */
	public static int fireSoul(ServerPlayer player, ItemStack sword) {
		Reinforcement reinforcement = sword.get(ReinforceContent.REINFORCEMENT);
		if (reinforcement == null || reinforcement.souls() <= 0) {
			return 0;
		}
		ServerLevel level = player.level();
		Vec3 start = player.getEyePosition();
		Vec3 end = start.add(player.getLookAngle().scale(LASER_RANGE));
		HitResult wall = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		if (wall.getType() != HitResult.Type.MISS) {
			end = wall.getLocation();
		}
		float damage = SHOT_DAMAGE;
		sword.set(ReinforceContent.REINFORCEMENT, reinforcement.withSouls(reinforcement.souls() - 1));
		Vec3 from = start;
		Vec3 to = end;
		List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0),
				e -> e != player && e.isAlive() && e.getBoundingBox().inflate(0.3).clip(from, to).isPresent());
		for (LivingEntity target : hit) {
			target.invulnerableTime = 0;
			target.hurtServer(level, level.damageSources().indirectMagic(player, player), damage);
		}
		// Le rayon : des âmes tout le long, et un éclat au bout.
		double length = start.distanceTo(end);
		Vec3 step = end.subtract(start).normalize().scale(0.4);
		Vec3 point = start.add(player.getLookAngle().scale(0.8)).subtract(0, 0.2, 0);
		for (double d = 0.8; d < length; d += 0.4) {
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, point.x, point.y, point.z, 1, 0.02, 0.02, 0.02, 0.0);
			if (Mth.floor(d / 0.4) % 3 == 0) {
				level.sendParticles(ParticleTypes.SOUL, point.x, point.y, point.z, 1, 0.05, 0.05, 0.05, 0.01);
			}
			point = point.add(step);
		}
		level.sendParticles(ParticleTypes.SCULK_SOUL, end.x, end.y, end.z, 8, 0.2, 0.2, 0.2, 0.05);
		level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.5F, 1.5F);
		level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
		player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
		return hit.size();
	}

	// ==================================================================
	// Chaque tick : Élan, Couronne, distances pour la révélation
	// ==================================================================

	private static void tick(MinecraftServer server) {
		boolean second = server.getTickCount() % 20 == 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Vec3 pos = player.position();
			Vec3 last = LAST_POS.put(player.getUUID(), pos);
			double moved = last == null ? 0 : pos.distanceTo(last);
			if (moved > 10) {
				// Une téléportation ne compte pas.
				moved = 0;
			}
			if (hasAngelWing(player) && player.isFallFlying()) {
				addPending(player, ReinforceSecret.AILE_ANGE, moved);
			}
			elan(player, moved);
			if (hasJetpack(player)) {
				addPending(player, ReinforceSecret.PROPULSEUR, moved);
			}
			if (Reinforcement.has(player.getItemBySlot(EquipmentSlot.HEAD), ReinforceSecret.COURONNE)) {
				ServerLevel level = player.level();
				if (level.isDarkOutside() && level.canSeeSky(BlockPos.containing(player.getEyePosition()))) {
					addPending(player, ReinforceSecret.COURONNE, 1);
				}
				if (second) {
					calmMonsters(player);
				}
			}
			if (second) {
				flush(player);
			}
		}
	}

	private static void addPending(ServerPlayer player, ReinforceSecret secret, double amount) {
		PENDING.computeIfAbsent(player.getUUID(), id -> new double[ReinforceSecret.values().length])[secret.ordinal()] += amount;
	}

	/** Une fois par seconde : les distances et le temps accumulés passent dans les objets (en entier). */
	private static void flush(ServerPlayer player) {
		double[] pending = PENDING.get(player.getUUID());
		if (pending == null) {
			return;
		}
		for (ReinforceSecret secret : ReinforceSecret.values()) {
			int whole = (int) pending[secret.ordinal()];
			if (whole <= 0) {
				continue;
			}
			pending[secret.ordinal()] -= whole;
			EquipmentSlot slot = switch (secret) {
				case AILE_ANGE, IMMORTEL -> EquipmentSlot.CHEST;
				case COURONNE -> EquipmentSlot.HEAD;
				case ELAN -> EquipmentSlot.LEGS;
				case PROPULSEUR -> EquipmentSlot.FEET;
				default -> EquipmentSlot.MAINHAND;
			};
			ItemStack stack = player.getItemBySlot(slot);
			if (Reinforcement.has(stack, secret)) {
				ReinforceSecrets.addProgress(player, stack, whole);
			}
		}
	}
}
