package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * Les enchantements de la table en rubis. Leur définition (niveaux, objets compatibles, venin,
 * ralentissement) est dans {@code data/mcextended/enchantment/} ; ici, les effets qui demandent du code.
 */
public final class ModEnchantments {
	/** Les enchantements proposés par la table en rubis. */
	public static final TagKey<Enchantment> RUBY_TABLE = TagKey.create(Registries.ENCHANTMENT, MinecraftExtended.id("ruby_table"));

	public static final ResourceKey<Enchantment> VAMPIRISM = key("vampirism");
	public static final ResourceKey<Enchantment> SMELTING = key("smelting");
	public static final ResourceKey<Enchantment> FROST_ASPECT = key("frost_aspect");
	public static final ResourceKey<Enchantment> VENOM = key("venom");
	public static final ResourceKey<Enchantment> EXECUTION = key("execution");
	public static final ResourceKey<Enchantment> RICOCHET = key("ricochet");
	public static final ResourceKey<Enchantment> MAGNETISM = key("magnetism");
	public static final ResourceKey<Enchantment> EXCAVATION = key("excavation");
	public static final ResourceKey<Enchantment> TIMBER = key("timber");
	public static final ResourceKey<Enchantment> GREEN_HAND = key("green_hand");
	public static final ResourceKey<Enchantment> SECOND_WIND = key("second_wind");
	public static final ResourceKey<Enchantment> GUST = key("gust");
	public static final ResourceKey<Enchantment> LIFTOFF = key("liftoff");
	public static final ResourceKey<Enchantment> CHARGED_STRIKE = key("charged_strike");
	public static final ResourceKey<Enchantment> PARRY = key("parry");
	public static final ResourceKey<Enchantment> NIGHT_OWL = key("night_owl");
	public static final ResourceKey<Enchantment> SWIFTNESS = key("swiftness");
	public static final ResourceKey<Enchantment> RESONANCE = key("resonance");
	public static final ResourceKey<Enchantment> HUNTERS_MARK = key("hunters_mark");
	public static final ResourceKey<Enchantment> VEIN_MINER = key("vein_miner");
	public static final ResourceKey<Enchantment> DISCRETION = key("discretion");
	public static final ResourceKey<Enchantment> SOUL_BOND = key("soul_bond");
	public static final ResourceKey<Enchantment> LONG_REACH = key("long_reach");
	public static final ResourceKey<Enchantment> MEGA_JUMP = key("mega_jump");
	public static final ResourceKey<Enchantment> LIGHTNESS = key("lightness");
	public static final ResourceKey<Enchantment> HOT_AIR = key("hot_air");
	public static final ResourceKey<Enchantment> THROWING = key("throwing");
	public static final ResourceKey<Enchantment> FROSTBITE = key("frostbite");
	public static final ResourceKey<Enchantment> GOURMET = key("gourmet");
	public static final ResourceKey<Enchantment> PHOTOSYNTHESIS = key("photosynthesis");
	public static final ResourceKey<Enchantment> AIR_AFFINITY = key("air_affinity");
	public static final ResourceKey<Enchantment> MONOLITH = key("monolith");
	public static final ResourceKey<Enchantment> PREMONITION = key("premonition");
	/** Malédictions : seulement dans le butin. */
	public static final ResourceKey<Enchantment> FRAGILITY = key("fragility");
	public static final ResourceKey<Enchantment> INSTABILITY = key("instability");
	public static final ResourceKey<Enchantment> TREASURE_FISHING = key("treasure_fishing");
	public static final ResourceKey<Enchantment> SOFT_LANDING = key("soft_landing");
	public static final ResourceKey<Enchantment> COLLECTOR = key("collector");
	public static final ResourceKey<Enchantment> GLUTTONY = key("gluttony");
	public static final ResourceKey<Enchantment> ABSORPTION = key("absorption");
	public static final ResourceKey<Enchantment> UNNATURAL = key("unnatural");
	/** Atterrissage en douceur : dégâts de choc en vol en moins par niveau (0.25 = −25 %). */
	public static final float SOFT_LANDING_PER_LEVEL = 0.25F;
	/** Voracité : seulement sur le livre lâché par le Dévoreur des Profondeurs. */
	public static final ResourceKey<Enchantment> VORACITY = key("voracity");
	/** L'âme spectrale : seulement sur le livre lâché par le Chevalier déchu. */
	public static final ResourceKey<Enchantment> SPECTRAL_SOUL = key("spectral_soul");
	/** Terreur du Vide : seulement sur le livre lâché par le Calamar géant de l'End. */
	public static final ResourceKey<Enchantment> VOID_TERROR = key("void_terror");

	/** Exécution : la cible doit être sous cette part de sa vie maximale. */
	public static final float EXECUTION_THRESHOLD = 0.3F;
	/** Exécution : dégâts en plus par niveau (0.25 = +25 %). */
	public static final float EXECUTION_BONUS_PER_LEVEL = 0.25F;
	/** Aura de glace et Givre : durée du gel complet (et du ralentissement) par niveau, en ticks (3 s). */
	public static final int FROZEN_TICKS_PER_LEVEL = 60;

	private ModEnchantments() {
	}

	public static void register() {
		GreenHand.register();
		SecondWind.register();
		DoubleJump.register();
		NightOwl.register();
		Resonance.register();
		HuntersMark.register();
		Cooldowns.register();
		Liftoff.register();
		ChargedStrike.register();
		Parry.register();
		Discretion.register();
		SoulBond.register();
		Voracity.register();
		SpectralSoul.register();
		VoidTerror.register();
		MegaJump.register();
		HotAir.register();
		Throwing.register();
		Photosynthesis.register();
		TreasureFishing.register();
		Absorption.register();
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
			if (!blocked) {
				freeze(target, meleeLevel(source, FROST_ASPECT));
				frostbite(target, source);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(ModEnchantments::drainLife);

		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (context.getOptionalParameter(LootContextParams.BLOCK_STATE) == null) {
				return;
			}
			Object tool = context.getOptionalParameter(LootContextParams.TOOL);
			int level = tool instanceof ItemStack stack ? level(stack, SMELTING) : 0;
			if (level > 0) {
				drops.replaceAll(drop -> smelt(drop, level));
			}
		});
	}

	public static int level(ItemStack stack, ResourceKey<Enchantment> key) {
		for (var entry : stack.getEnchantments().entrySet()) {
			Holder<Enchantment> enchantment = entry.getKey();
			if (enchantment.is(key)) {
				return entry.getIntValue();
			}
		}
		return 0;
	}

	/**
	 * Niveau de l'enchantement sur l'arme, pour un coup porté au corps à corps ou avec une arme lancée
	 * (Lancée II et plus).
	 */
	private static int meleeLevel(DamageSource source, ResourceKey<Enchantment> key) {
		if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
			return level(attacker.getMainHandItem(), key);
		}
		if (source.getDirectEntity() instanceof ThrownWeapon thrown && thrown.getWeaponItem() != null) {
			return level(thrown.getWeaponItem(), key);
		}
		return 0;
	}

	/** Les enchantements qui changent les dégâts reçus : Chargement, Traque, Monolithe, Absorption, Contre nature,
	 * Atterrissage en douceur et Exécution. */
	public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
		amount = ChargedStrike.modifyDamage(source, amount);
		amount = HuntersMark.modifyDamage(target, source, amount);
		amount = Monolith.modifyDamage(target, source, amount);
		amount = Absorption.modifyDamage(target, source, amount);
		amount = Unnatural.modifyDamage(source, amount);
		if (source.is(DamageTypes.FLY_INTO_WALL)) {
			int soft = level(target.getItemBySlot(EquipmentSlot.CHEST), SOFT_LANDING);
			amount *= 1.0F - SOFT_LANDING_PER_LEVEL * Math.min(soft, 3);
		}
		// Exécution : plus de dégâts sur une cible presque morte.
		int level = meleeLevel(source, EXECUTION);
		if (level > 0 && target.getHealth() <= target.getMaxHealth() * EXECUTION_THRESHOLD) {
			return amount * (1.0F + EXECUTION_BONUS_PER_LEVEL * level);
		}
		return amount;
	}

	/** Givre : la flèche gèle et ralentit la cible comme Aura de glace (3 ou 6 s). */
	private static void frostbite(LivingEntity target, DamageSource source) {
		if (!(source.getDirectEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownWeapon) {
			return;
		}
		ItemStack weapon = arrow.getWeaponItem();
		int level = weapon == null ? 0 : level(weapon, FROSTBITE);
		if (level > 0) {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, FROZEN_TICKS_PER_LEVEL * level, 1), source.getEntity());
			freeze(target, level);
		}
	}

	/** Aura de glace et Givre : la cible gèle (elle tremble), en plus du ralentissement. */
	private static void freeze(LivingEntity target, int level) {
		if (level > 0 && target.canFreeze()) {
			// Le gel redescend de 2 par tick hors de la neige poudreuse.
			int ticks = target.getTicksRequiredToFreeze() + 2 * FROZEN_TICKS_PER_LEVEL * level;
			target.setTicksFrozen(Math.max(target.getTicksFrozen(), ticks));
		}
	}

	/** Vampirisme : un demi-cœur par niveau pour chaque monstre ou animal tué à l'épée. */
	private static void drainLife(LivingEntity killed, DamageSource source) {
		if (killed instanceof Mob && source.getEntity() instanceof Player player) {
			int level = meleeLevel(source, VAMPIRISM);
			if (level > 0) {
				player.heal(level);
			}
		}
	}

	/** Fonderie : niveau I cuivre et fer, II ajoute l'or, III ajoute les débris antiques. */
	private static ItemStack smelt(ItemStack drop, int level) {
		Item result = null;
		if (drop.is(Items.RAW_COPPER)) {
			result = Items.COPPER_INGOT;
		} else if (drop.is(Items.RAW_IRON)) {
			result = Items.IRON_INGOT;
		} else if (level >= 2 && drop.is(Items.RAW_GOLD)) {
			result = Items.GOLD_INGOT;
		} else if (level >= 3 && drop.is(Items.ANCIENT_DEBRIS)) {
			result = Items.NETHERITE_SCRAP;
		}
		return result == null ? drop : new ItemStack(result, drop.getCount());
	}

	private static ResourceKey<Enchantment> key(String name) {
		return ResourceKey.create(Registries.ENCHANTMENT, MinecraftExtended.id(name));
	}
}
