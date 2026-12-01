package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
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
	/** Voracité : seulement sur le livre lâché par le Dévoreur des Profondeurs. */
	public static final ResourceKey<Enchantment> VORACITY = key("voracity");

	/** Exécution : la cible doit être sous cette part de sa vie maximale. */
	public static final float EXECUTION_THRESHOLD = 0.3F;
	/** Exécution : dégâts en plus par niveau (0.25 = +25 %). */
	public static final float EXECUTION_BONUS_PER_LEVEL = 0.25F;
	/** Aura de glace : durée du gel complet par niveau, en ticks (3 s). */
	private static final int FROZEN_TICKS_PER_LEVEL = 60;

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
		MegaJump.register();
		HotAir.register();
		ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
			if (!blocked) {
				freeze(target, source);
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

	/** Niveau de l'enchantement sur l'arme, uniquement pour un coup porté au corps à corps. */
	private static int meleeLevel(DamageSource source, ResourceKey<Enchantment> key) {
		if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker) {
			return level(attacker.getMainHandItem(), key);
		}
		return 0;
	}

	/** Les enchantements qui changent les dégâts reçus : Chargement, Traque et Exécution. */
	public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
		amount = ChargedStrike.modifyDamage(source, amount);
		amount = HuntersMark.modifyDamage(target, source, amount);
		// Exécution : plus de dégâts sur une cible presque morte.
		int level = meleeLevel(source, EXECUTION);
		if (level > 0 && target.getHealth() <= target.getMaxHealth() * EXECUTION_THRESHOLD) {
			return amount * (1.0F + EXECUTION_BONUS_PER_LEVEL * level);
		}
		return amount;
	}

	/** Aura de glace : la cible gèle (elle tremble), en plus du ralentissement défini en JSON. */
	private static void freeze(LivingEntity target, DamageSource source) {
		int level = meleeLevel(source, FROST_ASPECT);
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
