package com.mcextended.elite;

import com.mcextended.boss.BabyDevourerEntity;
import com.mcextended.boss.DevourerEntity;
import com.mcextended.knight.FallenKnightEntity;
import com.mcextended.MinecraftExtended;
import com.mcextended.event.EventManager;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Transforme les monstres en élites et lit leurs infos.
 *
 * <p>Le rang et les traits sont stockés dans les tags de l'entité (comme {@code /tag}),
 * donc ils sont sauvegardés avec le monde sans rien faire de plus.
 */
public final class EliteManager {
	public static final String TAG_ELITE = "mcextended.elite";
	public static final String TAG_MINION = "mcextended.minion";
	/** Marque invisible posée sur l'icône d'un nom d'élite, pour que l'affichage la reconnaisse. */
	private static final String ICON_MARK = "mcextended:elite_icon";
	private static final String TAG_RANK_PREFIX = "mcextended.rank.";
	private static final String TAG_TRAIT_PREFIX = "mcextended.trait.";

	/** Seuls ces types d'apparition peuvent donner un élite (pas les spawners, œufs, commandes…). */
	private static final Set<EntitySpawnReason> ELITE_SPAWN_REASONS = EnumSet.of(
			EntitySpawnReason.NATURAL,
			EntitySpawnReason.CHUNK_GENERATION,
			EntitySpawnReason.STRUCTURE,
			EntitySpawnReason.PATROL,
			EntitySpawnReason.REINFORCEMENT,
			EntitySpawnReason.JOCKEY,
			EntitySpawnReason.EVENT);

	private EliteManager() {
	}

	// ------------------------------------------------------------------
	// Lecture
	// ------------------------------------------------------------------

	public static boolean isElite(Entity entity) {
		return entity instanceof Mob && entity.getTags().contains(TAG_ELITE);
	}

	/** Rang de l'élite, ou {@code null} si ce n'est pas un élite. */
	public static EliteRank getRank(Entity entity) {
		for (String tag : entity.getTags()) {
			if (tag.startsWith(TAG_RANK_PREFIX)) {
				return EliteRank.byId(tag.substring(TAG_RANK_PREFIX.length()));
			}
		}
		return null;
	}

	public static List<EliteTrait> getTraits(Entity entity) {
		List<EliteTrait> traits = new ArrayList<>();
		for (String tag : entity.getTags()) {
			if (tag.startsWith(TAG_TRAIT_PREFIX)) {
				EliteTrait trait = EliteTrait.byId(tag.substring(TAG_TRAIT_PREFIX.length()));
				if (trait != null) {
					traits.add(trait);
				}
			}
		}
		return traits;
	}

	public static boolean hasTrait(Entity entity, EliteTrait trait) {
		return entity.getTags().contains(TAG_TRAIT_PREFIX + trait.id());
	}

	// ------------------------------------------------------------------
	// Petites données texte stockées dans les tags (« préfixe:valeur »)
	// ------------------------------------------------------------------

	public static String readTag(Entity entity, String prefix, String fallback) {
		for (String tag : entity.getTags()) {
			if (tag.startsWith(prefix)) {
				return tag.substring(prefix.length());
			}
		}
		return fallback;
	}

	public static int readIntTag(Entity entity, String prefix) {
		try {
			return Integer.parseInt(readTag(entity, prefix, "0"));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	public static void writeTag(Entity entity, String prefix, String value) {
		for (String tag : List.copyOf(entity.getTags())) {
			if (tag.startsWith(prefix)) {
				entity.removeTag(tag);
			}
		}
		entity.addTag(prefix + value);
	}

	/** Les boss (vanilla et du mod) ne deviennent jamais élites ni ennemis jurés. */
	public static boolean canBecomeElite(Entity entity) {
		return entity instanceof Mob
				&& entity instanceof Enemy
				&& !(entity instanceof EnderDragon)
				&& !(entity instanceof WitherBoss)
				&& !(entity instanceof Warden)
				&& !(entity instanceof ElderGuardian)
				&& !(entity instanceof DevourerEntity)
				&& !(entity instanceof BabyDevourerEntity)
				&& !(entity instanceof FallenKnightEntity)
				&& !(entity instanceof com.mcextended.kraken.KrakenEntity);
	}

	// ------------------------------------------------------------------
	// Apparition
	// ------------------------------------------------------------------

	/** Appelé (via mixin) quand un mob apparaît : tire au sort s'il devient élite. */
	public static void onMobSpawn(Mob mob, ServerLevelAccessor accessor, DifficultyInstance difficulty, EntitySpawnReason reason) {
		if (!ELITE_SPAWN_REASONS.contains(reason) || !canBecomeElite(mob) || isElite(mob)) {
			return;
		}
		ServerLevel level = accessor.getLevel();
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			return;
		}
		EliteThreat.Result threat = EliteThreat.compute(level, mob.blockPosition(), difficulty);
		RandomSource random = mob.getRandom();
		double chance = threat.eliteChance() * EventManager.eliteChanceMultiplier(level);
		if (random.nextDouble() >= chance) {
			return;
		}
		makeElite(mob, threat.rollRank(random), random);
	}

	public static void makeElite(Mob mob, EliteRank rank, RandomSource random) {
		makeElite(mob, rank, EliteTrait.roll(mob, rank.traitCount(), random));
	}

	public static void makeElite(Mob mob, EliteRank rank, List<EliteTrait> traits) {
		if (isElite(mob)) {
			return;
		}
		mob.addTag(TAG_ELITE);
		mob.addTag(TAG_RANK_PREFIX + rank.id());
		for (EliteTrait trait : traits) {
			mob.addTag(TAG_TRAIT_PREFIX + trait.id());
		}
		applyRank(mob, rank, traits);
	}

	/**
	 * Fait monter l'élite d'un rang (évolution, ou quand il tue un joueur).
	 * Il gagne les stats du nouveau rang, les traits manquants, et se soigne complètement.
	 *
	 * @return {@code false} s'il est déjà Netherite (ou pas élite).
	 */
	public static boolean promote(Mob mob) {
		EliteRank rank = getRank(mob);
		if (rank == null || rank == EliteRank.NETHERITE) {
			return false;
		}
		setRank(mob, EliteRank.values()[rank.ordinal() + 1]);
		return true;
	}

	public static void setRank(Mob mob, EliteRank newRank) {
		EliteRank oldRank = getRank(mob);
		if (oldRank != null) {
			mob.removeTag(TAG_RANK_PREFIX + oldRank.id());
		}
		mob.addTag(TAG_RANK_PREFIX + newRank.id());

		List<EliteTrait> traits = getTraits(mob);
		if (traits.size() < newRank.traitCount()) {
			for (EliteTrait trait : EliteTrait.roll(mob, newRank.traitCount() - traits.size(), mob.getRandom(), traits)) {
				mob.addTag(TAG_TRAIT_PREFIX + trait.id());
				traits.add(trait);
			}
		}
		applyRank(mob, newRank, traits);
	}

	private static void applyRank(Mob mob, EliteRank rank, List<EliteTrait> traits) {
		applyAttributes(mob, rank, traits);
		if (wearsVisibleArmor(mob)) {
			mob.setItemSlot(EquipmentSlot.HEAD, rank.createHelmet());
			mob.setDropChance(EquipmentSlot.HEAD, 0.0F);
		}
		if (rank == EliteRank.NETHERITE) {
			// Un élite Netherite ne meurt pas bêtement au soleil ou dans la lave.
			mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		}
		refreshName(mob);
		mob.setCustomNameVisible(true);
		mob.setHealth(mob.getMaxHealth());
	}

	public static void refreshName(Mob mob) {
		mob.setCustomName(buildName(mob));
	}

	public static boolean wearsVisibleArmor(Mob mob) {
		return mob instanceof Zombie || mob instanceof AbstractSkeleton || mob instanceof AbstractPiglin;
	}

	private static void applyAttributes(Mob mob, EliteRank rank, List<EliteTrait> traits) {
		double speed = rank.speedBonus();
		double armor = rank.armor();
		double knockback = rank.knockbackResistance();
		if (traits.contains(EliteTrait.RAPIDE)) {
			speed += 0.30;
		}
		if (traits.contains(EliteTrait.BLINDE)) {
			armor += 6;
			knockback += 0.5;
		}

		addModifier(mob, Attributes.MAX_HEALTH, "health", rank.healthBonus(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		addModifier(mob, Attributes.ATTACK_DAMAGE, "damage", rank.damageBonus(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		addModifier(mob, Attributes.MOVEMENT_SPEED, "speed", speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		addModifier(mob, Attributes.FLYING_SPEED, "flying_speed", speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		addModifier(mob, Attributes.ARMOR, "armor", armor, AttributeModifier.Operation.ADD_VALUE);
		addModifier(mob, Attributes.ARMOR_TOUGHNESS, "toughness", rank.toughness(), AttributeModifier.Operation.ADD_VALUE);
		addModifier(mob, Attributes.KNOCKBACK_RESISTANCE, "knockback_resistance", Math.min(1.0, knockback), AttributeModifier.Operation.ADD_VALUE);
		addModifier(mob, Attributes.SCALE, "scale", rank.scale() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		// Les élites te repèrent de plus loin : +10 % de portée de détection par rang.
		addModifier(mob, Attributes.FOLLOW_RANGE, "follow_range", rank.ordinal() * 0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	}

	private static void addModifier(Mob mob, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation operation) {
		if (amount == 0) {
			return;
		}
		AttributeInstance instance = mob.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		Identifier id = MinecraftExtended.id("elite_" + name);
		instance.removeModifier(id);
		instance.addPermanentModifier(new AttributeModifier(id, amount, operation));
	}

	/**
	 * Retire tout ce qui fait d'un mob un élite ou un ennemi juré (tags, bonus de stats, nom, casque, barre).
	 * Pour les boss qui n'auraient jamais dû le devenir (mondes d'une ancienne version).
	 *
	 * @return le butin volé qu'il gardait (à rendre au joueur)
	 */
	public static List<ItemStack> strip(Mob mob) {
		boolean wasElite = isElite(mob);
		for (String tag : List.copyOf(mob.getTags())) {
			if (tag.equals(TAG_ELITE) || tag.startsWith(TAG_RANK_PREFIX) || tag.startsWith(TAG_TRAIT_PREFIX)
					|| tag.startsWith(NemesisManager.TAG_NEMESIS)) {
				mob.removeTag(tag);
			}
		}
		for (String name : List.of("health", "damage", "speed", "flying_speed", "armor", "toughness", "knockback_resistance", "scale", "follow_range")) {
			for (Holder<Attribute> attribute : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED,
					Attributes.FLYING_SPEED, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE, Attributes.SCALE,
					Attributes.FOLLOW_RANGE)) {
				AttributeInstance instance = mob.getAttribute(attribute);
				if (instance != null) {
					instance.removeModifier(MinecraftExtended.id("elite_" + name));
				}
			}
		}
		if (wasElite) {
			mob.setCustomName(null);
			mob.setCustomNameVisible(false);
			mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			mob.removeEffect(MobEffects.FIRE_RESISTANCE);
		}
		List<ItemStack> hoard = NemesisManager.getHoard(mob);
		mob.removeAttached(NemesisManager.HOARD);
		EliteEvents.untrack(mob);
		mob.setHealth(Math.min(mob.getHealth(), mob.getMaxHealth()));
		return hoard;
	}

	/** Nom court : une icône à la couleur du rang (crâne pour un ennemi juré), puis le type du monstre. */
	public static Component buildName(Mob mob) {
		EliteRank rank = getRank(mob);
		if (rank == null) {
			return mob.getType().getDescription();
		}
		MutableComponent icon = Component.literal(NemesisManager.isNemesis(mob) ? "☠" : "◆")
				.withStyle(style -> style.withColor(rank.color()).withBold(rank == EliteRank.NETHERITE)
						.withInsertion(ICON_MARK));
		return Component.empty()
				.append(icon)
				.append(Component.literal(" "))
				.append(mob.getType().getDescription().copy().withStyle(ChatFormatting.WHITE));
	}

	/** L'icône seule si {@code name} est un nom d'élite, sinon {@code null}. */
	public static Component nameIcon(Component name) {
		if (name == null || name.getSiblings().isEmpty()) {
			return null;
		}
		Component first = name.getSiblings().getFirst();
		return ICON_MARK.equals(first.getStyle().getInsertion()) ? first : null;
	}

	// ------------------------------------------------------------------
	// Dégâts
	// ------------------------------------------------------------------

	/**
	 * Appelé (via mixin) avant qu'une entité prenne des dégâts. Les dégâts de mêlée
	 * utilisent déjà l'attribut d'attaque ; ici on booste les projectiles et les
	 * explosions des élites (squelettes, ghasts, creepers…).
	 */
	public static float modifyIncomingDamage(LivingEntity victim, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (!(attacker instanceof Mob mob) || !mob.isAlive() || !isElite(mob)) {
			return amount;
		}
		boolean projectile = source.getDirectEntity() != null && source.getDirectEntity() != attacker;
		boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
		if (!projectile && !explosion) {
			return amount;
		}
		EliteRank rank = getRank(mob);
		return rank == null ? amount : amount * (float) (1.0 + rank.damageBonus());
	}
}
