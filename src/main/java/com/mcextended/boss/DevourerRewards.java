package com.mcextended.boss;

import com.mcextended.MinecraftExtended;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.ruby.RubyContent;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Ce que lâche le Dévoreur à sa mort. Tout est dans {@link #give} : c'est ici qu'on change les récompenses.
 *
 * <p>La Mâchoire (pioche) et le Cœur du Dévoreur ne sont plus lâchés, mais leur code reste : un cœur déjà
 * obtenu s'utilise toujours, et le bonus de vie déjà gagné reste valable dans les anciens mondes.
 */
public final class DevourerRewards {
	public static final int XP = 1500;
	private static final String HEART_KEY = "mcextended_devourer_heart";
	private static final Identifier HEART_MODIFIER = MinecraftExtended.id("devourer_heart");

	/** Les « minerais divers » : objet, quantité minimum, quantité maximum. */
	private record Loot(Item item, int min, int max) {
	}

	private static final List<Loot> ORES = List.of(
			new Loot(Items.RAW_IRON, 4, 10),
			new Loot(Items.RAW_GOLD, 3, 7),
			new Loot(Items.RAW_COPPER, 5, 12),
			new Loot(Items.DIAMOND, 2, 4),
			new Loot(Items.EMERALD, 2, 4),
			new Loot(RubyContent.RUBY, 1, 3),
			new Loot(Items.LAPIS_LAZULI, 4, 9),
			new Loot(Items.REDSTONE, 4, 9));

	private DevourerRewards() {
	}

	/** Les récompenses du Dévoreur : à {@code killer} s'il y en a un, sinon là où il est mort. */
	public static void give(ServerLevel level, DevourerEntity boss, ServerPlayer killer) {
		Entity receiver = killer != null ? killer : boss;
		RandomSource random = level.getRandom();
		ExperienceOrb.award(level, receiver.position(), XP);
		receiver.spawnAtLocation(level, new ItemStack(DevourerContent.MANDIBLE));
		receiver.spawnAtLocation(level, createVoracityBook(level));
		receiver.spawnAtLocation(level, new ItemStack(DevourerContent.HEAD_ITEM));
		for (Loot loot : ORES) {
			receiver.spawnAtLocation(level, new ItemStack(loot.item(), loot.min() + random.nextInt(loot.max() - loot.min() + 1)));
		}
		Component name = killer != null ? killer.getDisplayName() : Component.literal("?");
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			player.sendSystemMessage(Component.translatable("mcextended.boss.devoreur.win", name).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		}
		if (killer != null) {
			level.playSound(null, killer.getX(), killer.getY(), killer.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
	}

	/**
	 * La Mâchoire du Dévoreur : une pioche avec des enchantements au-delà des niveaux normaux. Elle n'est plus
	 * lâchée (remplacée par la Mandibule en 0.15.0) ; les pioches déjà obtenues restent de simples pioches enchantées.
	 */
	public static ItemStack createJaw(ServerLevel level) {
		ItemStack jaw = new ItemStack(Items.NETHERITE_PICKAXE);
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		jaw.enchant(enchantments.getOrThrow(Enchantments.EFFICIENCY), 6);
		jaw.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 4);
		jaw.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 5);
		jaw.enchant(enchantments.getOrThrow(Enchantments.MENDING), 1);
		jaw.set(DataComponents.CUSTOM_NAME, Component.translatable("mcextended.item.devourer_jaw")
				.withStyle(style -> style.withColor(ChatFormatting.DARK_RED).withItalic(false).withBold(true)));
		jaw.set(DataComponents.LORE, new ItemLore(List.of(
				Component.translatable("mcextended.item.devourer_jaw.lore").withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(true)))));
		return jaw;
	}

	/** Le livre de Voracité (seul moyen de l'obtenir). */
	public static ItemStack createVoracityBook(ServerLevel level) {
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		return EnchantmentHelper.createBook(new EnchantmentInstance(enchantments.getOrThrow(ModEnchantments.VORACITY), 1));
	}

	// ------------------------------------------------------------------
	// Ancienne récompense : le Cœur du Dévoreur (plus lâché, toujours utilisable)
	// ------------------------------------------------------------------

	/** Le Cœur du Dévoreur : à utiliser (clic droit) pour gagner 2 cœurs de vie pour toujours. */
	public static ItemStack createHeart() {
		ItemStack heart = new ItemStack(Items.HEART_OF_THE_SEA);
		CompoundTag data = new CompoundTag();
		data.putBoolean(HEART_KEY, true);
		heart.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		heart.set(DataComponents.CUSTOM_NAME, Component.translatable("mcextended.item.devourer_heart")
				.withStyle(style -> style.withColor(ChatFormatting.DARK_RED).withItalic(false).withBold(true)));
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

	static void registerHeart() {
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
				serverPlayer.sendSystemMessage(Component.translatable("mcextended.item.devourer_heart.used", (int) (bonus / 2)).withStyle(ChatFormatting.DARK_RED));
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
