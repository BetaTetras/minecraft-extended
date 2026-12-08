package com.mcextended.reinforce;

import com.mcextended.MinecraftExtended;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Les secrets côté monde : qui a déjà été forgé (un seul exemplaire de chaque par monde), le tirage à l'enclume et
 * la progression de la révélation du nom.
 */
public final class ReinforceSecrets {
	/** Une « nuit dehors » pour la Couronne des ténèbres : 10 000 ticks dehors la nuit (environ une nuit entière). */
	public static final int NIGHT_TICKS = 10_000;
	/** Quand un tirage donne Unique sur un objet qui a un secret : 1 chance sur 10 d'avoir le secret. */
	public static final int SECRET_ONE_IN = 10;

	/** Les secrets déjà forgés dans ce monde (gardé dans les données du monde principal). */
	public static final AttachmentType<List<String>> TAKEN = AttachmentRegistry.createPersistent(
			MinecraftExtended.id("secrets_taken"), Codec.STRING.listOf());

	private ReinforceSecrets() {
	}

	/**
	 * Après un tirage à l'enclume : sur un Unique, 1 chance sur 10 que l'objet reçoive son secret à la place
	 * d'un unique, si ce secret n'a pas encore été forgé dans le monde.
	 */
	public static Reinforcement rollSecret(MinecraftServer server, RandomSource random, ItemStack stack, Reinforcement reinforcement) {
		if (reinforcement.grade() != ReinforceGrade.UNIQUE || random.nextInt(SECRET_ONE_IN) != 0) {
			return reinforcement;
		}
		return grantIfFree(server, stack, reinforcement);
	}

	/** Donne le secret de l'objet s'il est encore libre dans ce monde (et le marque comme pris). */
	public static Reinforcement grantIfFree(MinecraftServer server, ItemStack stack, Reinforcement reinforcement) {
		ReinforceSecret secret = ReinforceSecret.forItem(stack);
		if (secret == null || isTaken(server, secret)) {
			return reinforcement;
		}
		ServerLevel world = server.overworld();
		List<String> taken = new ArrayList<>(world.getAttachedOrElse(TAKEN, List.of()));
		taken.add(secret.getSerializedName());
		world.setAttached(TAKEN, taken);
		return reinforcement.withSecret(secret);
	}

	public static boolean isTaken(MinecraftServer server, ReinforceSecret secret) {
		return server.overworld().getAttachedOrElse(TAKEN, List.of()).contains(secret.getSerializedName());
	}

	/** Remet la liste à zéro (tests). */
	public static void resetTaken(MinecraftServer server) {
		server.overworld().removeAttached(TAKEN);
	}

	/**
	 * Ajoute de la progression au secret de l'objet (s'il en a un et qu'il n'est pas déjà révélé). Quand le nom
	 * devient entièrement visible, le joueur a un petit message et un son.
	 */
	public static void addProgress(Player player, ItemStack stack, int amount) {
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		if (amount <= 0 || reinforcement == null || reinforcement.secret().isEmpty() || reinforcement.secretRevealed()) {
			return;
		}
		ReinforceSecret secret = reinforcement.secret().get();
		int progress = (int) Math.min(secret.goal, (long) reinforcement.secretProgress() + amount);
		stack.set(ReinforceContent.REINFORCEMENT, reinforcement.withSecretProgress(progress));
		if (progress >= secret.goal && player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(Component.translatable("mcextended.reinforce.secret_revealed",
					Component.translatable(secret.translationKey()).withStyle(ChatFormatting.GREEN)).withStyle(ChatFormatting.DARK_PURPLE));
			serverPlayer.level().playSound(null, serverPlayer.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.6F);
		}
	}

	/** Révèle tout le nom d'un coup (commande de test). */
	public static boolean reveal(ItemStack stack) {
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		if (reinforcement == null || reinforcement.secret().isEmpty()) {
			return false;
		}
		stack.set(ReinforceContent.REINFORCEMENT, reinforcement.withSecretProgress(reinforcement.secret().get().goal));
		return true;
	}
}
