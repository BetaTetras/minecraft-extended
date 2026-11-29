package com.mcextended.event;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteEvolution;
import com.mcextended.elite.EliteRank;
import com.mcextended.elite.EliteThreat;
import com.mcextended.mixin.MobAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;

/**
 * ??? — Le Dévoreur des Profondeurs.
 *
 * <p>Conditions : être sous la couche 0 dans l'Overworld, avoir tué l'Ender Dragon, menace 70+.
 * Toutes les 5 minutes passées dans ces conditions : 2 % de chance. Au plus une fois tous les 5 jours.
 *
 * <p>Prélude (1 minute, sans aucun message) : les minerais autour du joueur disparaissent un à un,
 * des battements de cœur, de la poussière qui tombe, l'obscurité… Puis il émerge.
 *
 * <p>Combat : un poisson d'argent colossal qui fait remonter des filons et les dévore pour se soigner
 * (mine-les avant lui). Sous 60 % : il appelle sa couvée et jaillit sous tes pieds (le sol tremble
 * 1,5 seconde avant). Sous 30 % : il entre en rage.
 */
public class DevourerEvent extends WorldEvent {
	public static final int CHECK_INTERVAL = 20 * 60 * 5;
	private static final double AWAKEN_CHANCE = 0.02;
	private static final long COOLDOWN = 24000L * 5;
	public static final String TAG_DEVOURER = "mcextended.devourer";
	private static final String HEART_KEY = "mcextended_devourer_heart";
	private static final Identifier HEART_MODIFIER = MinecraftExtended.id("devourer_heart");
	private static final Identifier RAGE_MODIFIER = MinecraftExtended.id("devourer_rage");
	private static final int PRELUDE = 20 * 60;
	private static final double MAX_HEALTH = 600.0;
	private static final Map<ResourceKey<Level>, Long> LAST_AWAKENING = new HashMap<>();

	private boolean fighting;
	private boolean warned;
	private boolean darkened;
	private long nextPreludeBite;
	private long nextHeartbeat;
	private Silverfish boss;
	private int stage = 1;
	private final List<BlockPos> veins = new ArrayList<>();
	private long nextDevour;
	private long nextBrood;
	private long nextBurrow;
	private long nextDarkness;
	private BlockPos strikePos;
	private long strikeAt;

	@Override
	public String id() {
		return "devoreur";
	}

	@Override
	public EventTier tier() {
		return EventTier.SECRET;
	}

	@Override
	protected int duration() {
		return PRELUDE + 20 * 60 * 15;
	}

	@Override
	protected boolean barVisible() {
		return fighting;
	}

	@Override
	protected BossEvent.BossBarOverlay barOverlay() {
		return BossEvent.BossBarOverlay.NOTCHED_20;
	}

	@Override
	protected Component barTitle() {
		return Component.translatable("mcextended.event.devoreur").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
	}

	@Override
	protected float progress(long time) {
		return boss == null ? 1.0F : boss.getHealth() / boss.getMaxHealth();
	}

	/** Vérifié toutes les 5 minutes pour chaque joueur de l'Overworld. */
	public static boolean shouldAwaken(ServerLevel level, ServerPlayer player) {
		if (level.dimension() != Level.OVERWORLD || player.getY() >= 0 || player.isCreative() || player.isSpectator()) {
			return false;
		}
		Long last = LAST_AWAKENING.get(level.dimension());
		if (last != null && level.getGameTime() - last < COOLDOWN) {
			return false;
		}
		if (!EliteThreat.hasAdvancement(player, "end/kill_dragon")) {
			return false;
		}
		EliteThreat.Result threat = EliteThreat.compute(level, player.blockPosition(), level.getCurrentDifficultyAt(player.blockPosition()));
		return threat.total() >= 70 && level.getRandom().nextDouble() < AWAKEN_CHANCE;
	}

	// ------------------------------------------------------------------
	// Prélude
	// ------------------------------------------------------------------

	@Override
	protected boolean start(ServerPlayer player) {
		if (!forced && player.getY() >= 0) {
			return false;
		}
		LAST_AWAKENING.put(level.dimension(), level.getGameTime());
		return true;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (fighting) {
			fight(player, time);
			return;
		}
		long elapsed = time - startTime;
		// Quelque chose mange les minerais autour de toi…
		if (time >= nextPreludeBite) {
			nextPreludeBite = time + 60;
			BlockPos ore = findOre(player.blockPosition(), 4, 16);
			if (ore != null) {
				BlockState state = level.getBlockState(ore);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ() + 0.5, 25, 0.4, 0.4, 0.4, 0.1);
				level.destroyBlock(ore, false);
				level.playSound(null, ore.getX(), ore.getY(), ore.getZ(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 2.0F, 0.3F);
			}
		}
		if (time >= nextHeartbeat) {
			nextHeartbeat = time + 100;
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.0F, 0.6F);
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.DEEPSLATE.defaultBlockState()),
					player.getX(), player.getY() + 3.0, player.getZ(), 25, 4.0, 1.0, 4.0, 0.0);
		}
		if (!darkened && elapsed >= PRELUDE / 2) {
			darkened = true;
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
		}
		if (!warned && elapsed >= PRELUDE - 100) {
			warned = true;
			broadcast(Component.translatable("mcextended.event.devoreur.rising").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 0.4F);
		}
		if (elapsed >= PRELUDE) {
			emerge(player);
		}
	}

	// ------------------------------------------------------------------
	// Émergence
	// ------------------------------------------------------------------

	private void emerge(ServerPlayer player) {
		BlockPos spot = EventSpawns.findStandingPos(level, player.blockPosition(), 6, 10, random, 25);
		if (spot == null) {
			spot = player.blockPosition().relative(player.getDirection(), 6);
		}
		carve(spot.above(), 3);

		boss = EntityType.SILVERFISH.create(level, EntitySpawnReason.TRIGGERED);
		if (boss == null) {
			finish(false, null);
			return;
		}
		boss.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
		setBase(Attributes.MAX_HEALTH, MAX_HEALTH);
		setBase(Attributes.ATTACK_DAMAGE, 14.0);
		setBase(Attributes.MOVEMENT_SPEED, 0.32);
		setBase(Attributes.ARMOR, 12.0);
		setBase(Attributes.ARMOR_TOUGHNESS, 6.0);
		setBase(Attributes.KNOCKBACK_RESISTANCE, 1.0);
		setBase(Attributes.FOLLOW_RANGE, 64.0);
		setBase(Attributes.SCALE, 5.0);
		setBase(Attributes.STEP_HEIGHT, 1.5);
		boss.setHealth(boss.getMaxHealth());
		boss.setPersistenceRequired();
		boss.addTag(TAG_DEVOURER);
		boss.addTag(EventSpawns.TAG_EVENT_MOB);
		boss.setCustomName(Component.translatable("mcextended.event.devoreur").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		boss.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		// Il ne se cache pas dans la roche comme un poisson d'argent ordinaire.
		((MobAccessor) boss).mcextended$getGoalSelector().removeAllGoals(goal -> goal instanceof RandomStrollGoal);
		boss.setTarget(player);
		level.addFreshEntity(boss);
		mobs.add(boss);

		placeVeins(spot, 14);

		Vec3 at = boss.position();
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), at.x, at.y + 1.0, at.z, 200, 2.0, 1.5, 2.0, 0.3);
		level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 1.0, at.z, 40, 2.0, 1.5, 2.0, 0.05);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4.0F, 0.5F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.0F, 0.4F);
		player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
		broadcast(Component.translatable("mcextended.event.devoreur.start").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));

		long now = level.getGameTime();
		nextDevour = now + 200;
		nextBurrow = now + 300;
		nextBrood = now + 400;
		nextDarkness = now + 200;
		fighting = true;
	}

	private void setBase(Holder<Attribute> attribute, double value) {
		AttributeInstance instance = boss.getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	/** Creuse une cavité pour qu'il puisse sortir (sans jamais toucher à la bedrock). */
	private void carve(BlockPos center, int radius) {
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, radius, radius))) {
			if (pos.distSqr(center) > radius * radius + 1 || pos.getY() < center.getY() - 1) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (!state.isAir() && state.getDestroySpeed(level, pos) >= 0) {
				level.destroyBlock(pos, false);
			}
		}
	}

	/** Il fait remonter des filons précieux dans les parois autour de lui. */
	private void placeVeins(BlockPos center, int count) {
		for (int attempt = 0; attempt < 400 && veins.size() < count; attempt++) {
			BlockPos pos = center.offset(random.nextInt(21) - 10, random.nextInt(9) - 3, random.nextInt(21) - 10);
			BlockState state = level.getBlockState(pos);
			if (!state.is(BlockTags.BASE_STONE_OVERWORLD) || veins.contains(pos) || !exposed(pos)) {
				continue;
			}
			boolean deep = state.is(Blocks.DEEPSLATE) || state.is(Blocks.TUFF) || pos.getY() < 0;
			float roll = random.nextFloat();
			Block ore = roll < 0.40F ? (deep ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DIAMOND_ORE)
					: roll < 0.60F ? (deep ? Blocks.DEEPSLATE_EMERALD_ORE : Blocks.EMERALD_ORE)
					: roll < 0.85F ? (deep ? Blocks.DEEPSLATE_GOLD_ORE : Blocks.GOLD_ORE)
					: Blocks.ANCIENT_DEBRIS;
			level.setBlockAndUpdate(pos, ore.defaultBlockState());
			veins.add(pos);
		}
	}

	private boolean exposed(BlockPos pos) {
		for (Direction direction : Direction.values()) {
			if (level.getBlockState(pos.relative(direction)).isAir()) {
				return true;
			}
		}
		return false;
	}

	private BlockPos findOre(BlockPos center, int minDist, int maxDist) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-maxDist, -maxDist / 2, -maxDist), center.offset(maxDist, maxDist / 2, maxDist))) {
			double dist = pos.distSqr(center);
			if (dist >= minDist * minDist && dist <= maxDist * maxDist && dist < bestDist && EliteEvolution.oreValue(level.getBlockState(pos)) > 0) {
				bestDist = dist;
				best = pos.immutable();
			}
		}
		return best;
	}

	// ------------------------------------------------------------------
	// Combat
	// ------------------------------------------------------------------

	private void fight(ServerPlayer player, long time) {
		if (boss == null || boss.isRemoved()) {
			if (boss != null && !boss.isDeadOrDying()) {
				finish(false, Component.translatable("mcextended.event.devoreur.fled"));
			}
			return;
		}
		if (!boss.isAlive()) {
			return;
		}
		if (boss.getTarget() == null && !player.isCreative() && !player.isSpectator()) {
			boss.setTarget(player);
		}

		float ratio = boss.getHealth() / boss.getMaxHealth();
		int newStage = ratio > 0.6F ? 1 : ratio > 0.3F ? 2 : 3;
		if (newStage > stage) {
			stage = newStage;
			if (stage == 2) {
				EventSpawns.infestRock(level, player.blockPosition(), 7, 0.30F, random);
				broadcast(Component.translatable("mcextended.event.devoreur.stage2").withStyle(ChatFormatting.DARK_PURPLE));
			} else {
				boss.getAttribute(Attributes.MOVEMENT_SPEED).addOrReplacePermanentModifier(
						new AttributeModifier(RAGE_MODIFIER, 0.30, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
				broadcast(Component.translatable("mcextended.event.devoreur.stage3").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
			}
			level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.0F, 0.5F + stage * 0.1F);
		}

		// Il dévore un filon pour se soigner.
		if (time >= nextDevour) {
			BlockPos ore = findOre(boss.blockPosition(), 0, stage == 3 ? 16 : 12);
			if (ore != null) {
				burrowTo(ore);
				BlockState state = level.getBlockState(ore);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ() + 0.5, 40, 0.5, 0.5, 0.5, 0.15);
				level.destroyBlock(ore, false);
				boss.heal(boss.getMaxHealth() * (stage == 3 ? 0.08F : 0.05F));
				level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 3.0F, 0.3F);
				for (ServerPlayer other : level.players()) {
					if (other.distanceToSqr(boss) < 48 * 48) {
						other.displayClientMessage(Component.translatable("mcextended.event.devoreur.devours").withStyle(ChatFormatting.DARK_PURPLE), true);
					}
				}
			}
			nextDevour = time + (stage == 3 ? 100 : 160);
		}

		// Trop loin : il te rejoint sous terre.
		if (stage == 1 && boss.distanceToSqr(player) > 20 * 20 && time >= nextBurrow) {
			BlockPos near = EventSpawns.findStandingPos(level, player.blockPosition(), 5, 8, random, 10);
			if (near != null) {
				burrowTo(near);
			}
			nextBurrow = time + 200;
		}

		// Il jaillit sous tes pieds : le sol tremble 1,5 seconde avant.
		if (stage >= 2) {
			if (strikePos == null && time >= nextBurrow) {
				strikePos = player.blockPosition();
				strikeAt = time + 30;
				boss.setInvisible(true);
				boss.setInvulnerable(true);
			}
			if (strikePos != null) {
				BlockState ground = level.getBlockState(strikePos.below());
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.DEEPSLATE.defaultBlockState() : ground),
						strikePos.getX() + 0.5, strikePos.getY() + 0.1, strikePos.getZ() + 0.5, 30, 0.8, 0.1, 0.8, 0.1);
				level.playSound(null, strikePos.getX(), strikePos.getY(), strikePos.getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 1.5F, 1.2F);
				if (time >= strikeAt) {
					erupt(player);
				}
			}
		}

		// Sa couvée.
		if (stage >= 2 && time >= nextBrood) {
			for (int i = 0; i < 3; i++) {
				BlockPos pos = EventSpawns.findStandingPos(level, boss.blockPosition(), 2, 5, random, 6);
				if (pos != null) {
					Mob brood = EventSpawns.spawn(level, EntityType.SILVERFISH, pos, player, EntitySpawnReason.TRIGGERED);
					if (brood != null) {
						EventSpawns.makeElite(brood, EventSpawns.rollCapped(threat, random, EliteRank.DIAMANT));
						mobs.add(brood);
					}
				}
			}
			nextBrood = time + 300;
		}

		if (stage == 3 && time >= nextDarkness) {
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
			nextDarkness = time + 200;
		}
	}

	private void erupt(ServerPlayer player) {
		Vec3 center = Vec3.atBottomCenterOf(strikePos);
		boss.setInvisible(false);
		boss.setInvulnerable(false);
		boss.teleportTo(center.x, center.y, center.z);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), center.x, center.y + 0.5, center.z, 120, 1.5, 0.8, 1.5, 0.3);
		level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2.0F, 1.0F);
		if (player.position().distanceToSqr(center) < 2.5 * 2.5 && !player.isCreative()) {
			player.hurtServer(level, level.damageSources().mobAttack(boss), 14.0F + stage * 3.0F);
			player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 2, false, false));
		}
		strikePos = null;
		nextBurrow = level.getGameTime() + (stage == 3 ? 120 : 200);
	}

	/** Il plonge dans la roche et ressort ailleurs. */
	private void burrowTo(BlockPos target) {
		Vec3 from = boss.position();
		BlockPos landing = EventSpawns.findStandingPos(level, target, 0, 2, random, 8);
		if (landing == null) {
			return;
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), from.x, from.y + 0.5, from.z, 60, 1.0, 0.5, 1.0, 0.2);
		boss.teleportTo(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), boss.getX(), boss.getY() + 0.5, boss.getZ(), 60, 1.0, 0.5, 1.0, 0.2);
	}

	// ------------------------------------------------------------------
	// Fin
	// ------------------------------------------------------------------

	@Override
	protected void onMobDeath(Mob mob, DamageSource source) {
		if (mob == boss) {
			ServerPlayer player = player();
			Component name = player != null ? player.getDisplayName() : Component.literal("?");
			for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
				other.sendSystemMessage(Component.translatable("mcextended.event.devoreur.win", name).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			}
			finish(true, null);
		}
	}

	@Override
	protected void onPlayerDeath(ServerPlayer player) {
		finish(false, Component.translatable("mcextended.event.devoreur.fled"));
	}

	@Override
	protected void onTimeout(ServerPlayer player) {
		finish(false, fighting ? Component.translatable("mcextended.event.devoreur.fled") : null);
	}

	@Override
	protected void cleanup() {
		// S'il est encore en vie, il retourne dans les profondeurs.
		if (boss != null && boss.isAlive()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), boss.getX(), boss.getY() + 0.5, boss.getZ(), 100, 1.5, 0.8, 1.5, 0.3);
			level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 0.5F);
			boss.discard();
		}
		super.cleanup();
	}

	@Override
	protected void reward(ServerPlayer player) {
		ExperienceOrb.award(level, player.position(), 1500);
		player.spawnAtLocation(level, createJaw());
		player.spawnAtLocation(level, createHeart());
		player.spawnAtLocation(level, new ItemStack(Items.NETHERITE_INGOT, 2 + random.nextInt(3)));
		player.spawnAtLocation(level, new ItemStack(Items.DIAMOND, 8 + random.nextInt(9)));
		player.spawnAtLocation(level, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
		player.spawnAtLocation(level, new ItemStack(Items.TOTEM_OF_UNDYING));
	}

	public Silverfish boss() {
		return boss;
	}

	public int stage() {
		return stage;
	}

	/** Pour les tests : passe directement à l'émergence. */
	public void skipPrelude() {
		startTime = level.getGameTime() - PRELUDE;
	}

	public boolean isFighting() {
		return fighting;
	}

	public List<BlockPos> veins() {
		return veins;
	}

	// ------------------------------------------------------------------
	// Récompenses uniques
	// ------------------------------------------------------------------

	/** La Mâchoire du Dévoreur : une pioche avec des enchantements au-delà des niveaux normaux. */
	public ItemStack createJaw() {
		ItemStack jaw = new ItemStack(Items.NETHERITE_PICKAXE);
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		jaw.enchant(enchantments.getOrThrow(Enchantments.EFFICIENCY), 6);
		jaw.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 4);
		jaw.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 5);
		jaw.enchant(enchantments.getOrThrow(Enchantments.MENDING), 1);
		jaw.set(DataComponents.CUSTOM_NAME, Component.translatable("mcextended.item.devourer_jaw")
				.withStyle(style -> style.withColor(ChatFormatting.DARK_PURPLE).withItalic(false).withBold(true)));
		jaw.set(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("mcextended.item.devourer_jaw.lore").withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(true)))));
		return jaw;
	}

	/** Le Cœur du Dévoreur : à utiliser (clic droit) pour gagner 2 cœurs de vie pour toujours. */
	public static ItemStack createHeart() {
		ItemStack heart = new ItemStack(Items.HEART_OF_THE_SEA);
		CompoundTag data = new CompoundTag();
		data.putBoolean(HEART_KEY, true);
		heart.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		heart.set(DataComponents.CUSTOM_NAME, Component.translatable("mcextended.item.devourer_heart")
				.withStyle(style -> style.withColor(ChatFormatting.DARK_PURPLE).withItalic(false).withBold(true)));
		heart.set(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("mcextended.item.devourer_heart.lore").withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(true)))));
		heart.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return heart;
	}

	public static boolean isHeart(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return stack.is(Items.HEART_OF_THE_SEA) && data != null && data.copyTag().getBooleanOr(HEART_KEY, false);
	}

	/** +4 PV max (2 cœurs) pour chaque Cœur consommé. */
	public static double heartBonus(ServerPlayer player) {
		AttributeModifier modifier = player.getAttribute(Attributes.MAX_HEALTH).getModifier(HEART_MODIFIER);
		return modifier == null ? 0 : modifier.amount();
	}

	static void registerItems() {
		UseItemCallback.EVENT.register((player, world, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!isHeart(stack)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer serverPlayer) {
				AttributeInstance maxHealth = serverPlayer.getAttribute(Attributes.MAX_HEALTH);
				double bonus = heartBonus(serverPlayer) + 4.0;
				maxHealth.addOrReplacePermanentModifier(new AttributeModifier(HEART_MODIFIER, bonus, AttributeModifier.Operation.ADD_VALUE));
				serverPlayer.heal(4.0F);
				stack.shrink(1);
				ServerLevel level = (ServerLevel) serverPlayer.level();
				level.playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
				level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(), 60, 0.5, 1.0, 0.5, 0.4);
				serverPlayer.sendSystemMessage(Component.translatable("mcextended.item.devourer_heart.used", (int) (bonus / 2)).withStyle(ChatFormatting.DARK_PURPLE));
			}
			return InteractionResult.SUCCESS;
		});
		// Le bonus de vie survit à la mort.
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			AttributeModifier modifier = oldPlayer.getAttribute(Attributes.MAX_HEALTH).getModifier(HEART_MODIFIER);
			if (modifier != null) {
				newPlayer.getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(modifier);
			}
		});
	}
}
