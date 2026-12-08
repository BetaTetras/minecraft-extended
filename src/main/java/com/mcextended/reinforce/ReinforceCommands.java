package com.mcextended.reinforce;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Commandes de test du renforcement (opérateurs, niveau 2), sur l'objet tenu en main :
 * <ul>
 *   <li>{@code /renforcement grade <grade>} : un tirage complet sur ce grade, avec les sons ;</li>
 *   <li>{@code /renforcement effet <id> [<id>…]} : pose exactement ces effets ;</li>
 *   <li>{@code /renforcement retirer} : enlève le renforcement ;</li>
 *   <li>{@code /renforcement info} : affiche le grade et les effets ;</li>
 *   <li>{@code /renforcement secret <nom>} : pose ce secret en grade Unique, avec la séquence spéciale (ne compte
 *       pas dans la limite « une fois par monde ») ;</li>
 *   <li>{@code /renforcement reveler} : révèle d'un coup le nom du secret.</li>
 * </ul>
 */
public final class ReinforceCommands {
	private ReinforceCommands() {
	}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(command()));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> command() {
		LiteralArgumentBuilder<CommandSourceStack> grade = Commands.literal("grade");
		for (ReinforceGrade value : ReinforceGrade.values()) {
			grade.then(Commands.literal(value.getSerializedName()).executes(ctx -> rollGrade(ctx, value)));
		}
		LiteralArgumentBuilder<CommandSourceStack> secret = Commands.literal("secret");
		for (ReinforceSecret value : ReinforceSecret.values()) {
			secret.then(Commands.literal(value.getSerializedName()).executes(ctx -> setSecret(ctx, value)));
		}
		return Commands.literal("renforcement").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(grade)
				.then(secret)
				.then(Commands.literal("reveler").executes(ReinforceCommands::reveal))
				.then(Commands.literal("effet").then(Commands.argument("effets", StringArgumentType.greedyString())
						.suggests((ctx, builder) -> suggestEffects(builder))
						.executes(ReinforceCommands::setEffects)))
				.then(Commands.literal("retirer").executes(ReinforceCommands::remove))
				.then(Commands.literal("info").executes(ReinforceCommands::info));
	}

	private static int rollGrade(CommandContext<CommandSourceStack> ctx, ReinforceGrade grade) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack stack = heldItem(ctx, player);
		if (stack == null) {
			return 0;
		}
		Reinforcement reinforcement = ReinforceRoll.roll(player.getRandom(), stack, grade);
		ReinforceContent.apply(stack, reinforcement);
		ReinforceFeedback.start((ServerLevel) player.level(), player.blockPosition().below(), grade);
		ctx.getSource().sendSuccess(() -> describe(reinforcement), false);
		return 1;
	}

	private static int setSecret(CommandContext<CommandSourceStack> ctx, ReinforceSecret secret) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack stack = heldItem(ctx, player);
		if (stack == null) {
			return 0;
		}
		if (!secret.matches(stack)) {
			ctx.getSource().sendFailure(Component.translatable("mcextended.command.reinforce.wrong_secret_item"));
			return 0;
		}
		Reinforcement reinforcement = ReinforceRoll.roll(player.getRandom(), stack, ReinforceGrade.UNIQUE).withSecret(secret);
		ReinforceContent.apply(stack, reinforcement);
		ReinforceFeedback.start((ServerLevel) player.level(), player.blockPosition().below(), ReinforceGrade.UNIQUE, true);
		ctx.getSource().sendSuccess(() -> describe(reinforcement), false);
		return 1;
	}

	private static int reveal(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack stack = heldItem(ctx, player);
		if (stack == null) {
			return 0;
		}
		if (!ReinforceSecrets.reveal(stack)) {
			ctx.getSource().sendFailure(Component.translatable("mcextended.command.reinforce.no_secret"));
			return 0;
		}
		ctx.getSource().sendSuccess(() -> Component.translatable("mcextended.command.reinforce.revealed",
				Component.translatable(Reinforcement.secretOf(stack).translationKey())), false);
		return 1;
	}

	private static int setEffects(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack stack = heldItem(ctx, player);
		if (stack == null) {
			return 0;
		}
		List<ReinforceEffect> effects = new ArrayList<>();
		for (String word : StringArgumentType.getString(ctx, "effets").trim().split("\\s+")) {
			ReinforceEffect effect = byName(word);
			if (effect == null) {
				ctx.getSource().sendFailure(Component.translatable("mcextended.command.reinforce.unknown_effect", word));
				return 0;
			}
			if (!effects.contains(effect)) {
				effects.add(effect);
			}
		}
		Reinforcement old = stack.get(ReinforceContent.REINFORCEMENT);
		Reinforcement fresh = Reinforcement.of(old != null ? old.grade() : ReinforceGrade.COMMUN, effects);
		// Le secret éventuel (et sa progression) est gardé.
		Reinforcement reinforcement = old == null ? fresh : new Reinforcement(fresh.grade(), fresh.effectIds(), old.secret(),
				old.secretProgress(), old.souls());
		ReinforceContent.apply(stack, reinforcement);
		ctx.getSource().sendSuccess(() -> describe(reinforcement), false);
		return 1;
	}

	private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack stack = heldItem(ctx, player);
		if (stack == null) {
			return 0;
		}
		stack.remove(ReinforceContent.REINFORCEMENT);
		ctx.getSource().sendSuccess(() -> Component.translatable("mcextended.command.reinforce.removed"), false);
		return 1;
	}

	private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ItemStack stack = heldItem(ctx, player);
		if (stack == null) {
			return 0;
		}
		Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
		ctx.getSource().sendSuccess(() -> reinforcement == null
				? Component.translatable("mcextended.command.reinforce.none") : describe(reinforcement), false);
		return 1;
	}

	// ------------------------------------------------------------------

	/** L'objet tenu en main, ou {@code null} (avec un message) s'il n'a pas de durabilité. */
	private static ItemStack heldItem(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		if (!ReinforceMaterials.canReinforce(stack)) {
			ctx.getSource().sendFailure(Component.translatable("mcextended.command.reinforce.no_item"));
			return null;
		}
		return stack;
	}

	/** « Légendaire : Massacreur, Véloce » (ou « aucun effet »). */
	private static Component describe(Reinforcement reinforcement) {
		MutableComponent line = Component.translatable(reinforcement.grade().translationKey()).withColor(reinforcement.grade().color).append(" : ");
		reinforcement.secret().ifPresent(secret -> line.append(Component.translatable(secret.translationKey()).withColor(0xAA55FF)).append(" ; "));
		List<ReinforceEffect> effects = reinforcement.effects();
		if (effects.isEmpty()) {
			return line.append(Component.translatable("mcextended.command.reinforce.no_effect"));
		}
		for (int i = 0; i < effects.size(); i++) {
			if (i > 0) {
				line.append(", ");
			}
			ReinforceEffect effect = effects.get(i);
			line.append(Component.translatable(effect.translationKey()).withColor(effect.isMalus() ? 0xFF5555 : 0x55FF55));
		}
		return line;
	}

	/** L'effet par son identifiant ({@code massacreur} ou {@code mcextended:massacreur}). */
	private static ReinforceEffect byName(String word) {
		String name = word.toLowerCase(Locale.ROOT);
		int colon = name.indexOf(':');
		if (colon >= 0) {
			name = name.substring(colon + 1);
		}
		for (ReinforceEffect effect : ReinforceEffect.values()) {
			if (effect.id.getPath().equals(name)) {
				return effect;
			}
		}
		return null;
	}

	/** Propose les identifiants pour le dernier mot tapé. */
	private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestEffects(SuggestionsBuilder builder) {
		String typed = builder.getRemaining();
		int start = typed.lastIndexOf(' ') + 1;
		String last = typed.substring(start).toLowerCase(Locale.ROOT);
		SuggestionsBuilder offset = builder.createOffset(builder.getStart() + start);
		for (ReinforceEffect effect : ReinforceEffect.values()) {
			if (effect.id.getPath().startsWith(last)) {
				offset.suggest(effect.id.getPath());
			}
		}
		return offset.buildFuture();
	}
}
