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

	public static final ResourceKey<Enchantment> VAMPIRISM = key("vampirisme");
	public static final ResourceKey<Enchantment> SMELTING = key("fonderie");
	public static final ResourceKey<Enchantment> FROST_ASPECT = key("aura_de_glace");
	public static final ResourceKey<Enchantment> VENOM = key("venin");
	public static final ResourceKey<Enchantment> EXECUTION = key("execution");

	/** Exécution : la cible doit être sous cette part de sa vie maximale. */
	public static final float EXECUTION_THRESHOLD = 0.3F;
	/** Exécution : dégâts en plus par niveau (0.25 = +25 %). */
	public static final float EXECUTION_BONUS_PER_LEVEL = 0.25F;
	/** Aura de glace : durée du gel complet par niveau, en ticks (3 s). */
	private static final int FROZEN_TICKS_PER_LEVEL = 60;

	private ModEnchantments() {
	}

	public static void register() {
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

	/** Exécution : plus de dégâts sur une cible presque morte. */
	public static float modifyDamage(LivingEntity target, DamageSource source, float amount) {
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
