package com.mcextended.elite;

import com.mcextended.boss.DevourerContent;
import com.mcextended.boss.DevourerEntity;
import com.mcextended.event.EventManager;
import com.mcextended.knight.ArcLayout;
import com.mcextended.knight.FallenKnightEntity;
import com.mcextended.knight.KnightContent;
import com.mcextended.kraken.KrakenContent;
import com.mcextended.kraken.KrakenEntity;
import net.minecraft.world.level.block.Rotation;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Commandes de test :
 * <ul>
 *   <li>{@code /elite summon <mob> <rang> [trait]} : fait apparaître un élite (triche requise) ;</li>
 *   <li>{@code /elite menace} : affiche la menace là où tu es et les chances de chaque rang ;</li>
 *   <li>{@code /elite devoreur nid} : génère un nid du Dévoreur sous tes pieds (triche requise) ;</li>
 *   <li>{@code /elite chevalier arc | arc_detruit | invoquer} : arc entier avec le Chevalier déchu, arc détruit
 *   avec son épée plantée, ou le chevalier seul (triche requise) ;</li>
 *   <li>{@code /elite calamar ile} : île du Calamar géant de l'End (triche requise).</li>
 * </ul>
 */
public final class EliteCommands {
	private EliteCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
				dispatcher.register(Commands.literal("elite")
						.then(summonCommand(buildContext))
						.then(Commands.literal("evoluer")
								.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
								.executes(EliteCommands::evolveNearest))
						.then(eventCommand())
						.then(devourerCommand())
						.then(knightCommand())
						.then(krakenCommand())
						.then(Commands.literal("menace").executes(EliteCommands::showThreat))));
	}

	/** {@code /elite evenement <nom>} lance un événement sur toi, {@code /elite evenement stop} l'arrête. */
	private static LiteralArgumentBuilder<CommandSourceStack> eventCommand() {
		var root = Commands.literal("evenement").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
		root.then(Commands.literal("stop").executes(ctx -> {
			int stopped = EventManager.stop(ctx.getSource().getPlayerOrException());
			ctx.getSource().sendSuccess(() -> Component.translatable("mcextended.command.event.stopped", stopped), true);
			return stopped;
		}));
		for (String id : EventManager.definitions().keySet()) {
			root.then(Commands.literal(id).executes(ctx -> {
				ServerPlayer player = ctx.getSource().getPlayerOrException();
				if (EventManager.start(id, player, true) == null) {
					ctx.getSource().sendFailure(EventManager.hasEvent(player) && !"meteorites".equals(id)
							? Component.translatable("mcextended.command.event.already")
							: Component.translatable("mcextended.command.event.cannot_start." + id));
					return 0;
				}
				ctx.getSource().sendSuccess(() -> Component.translatable("mcextended.command.event.started", Component.translatable("mcextended.event." + id)), true);
				return 1;
			}));
		}
		return root;
	}

	/** {@code /elite devoreur nid} : creuse un nid du Dévoreur 16 blocs sous le joueur, avec le Dévoreur endormi. */
	private static LiteralArgumentBuilder<CommandSourceStack> devourerCommand() {
		return Commands.literal("devoreur").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("nid").executes(ctx -> {
					CommandSourceStack source = ctx.getSource();
					BlockPos center = BlockPos.containing(source.getPosition()).below(16);
					DevourerEntity devourer = DevourerContent.generateNest(source.getLevel(), center);
					if (devourer == null) {
						source.sendFailure(Component.translatable("mcextended.command.nest.failed"));
						return 0;
					}
					BlockPos at = devourer.blockPosition();
					source.sendSuccess(() -> Component.translatable("mcextended.command.nest.created", at.getX(), at.getY(), at.getZ()), true);
					return 1;
				}));
	}

	/**
	 * {@code /elite chevalier arc} : pose l'arc entier centré sur le joueur, avec le Chevalier déchu à genoux ;
	 * {@code arc_detruit} : un arc détruit avec son épée en rubis plantée ; {@code invoquer} : le chevalier seul,
	 * avec une arène de 23 × 19 blocs autour de lui.
	 */
	private static LiteralArgumentBuilder<CommandSourceStack> knightCommand() {
		return Commands.literal("chevalier").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("arc").executes(ctx -> {
					CommandSourceStack source = ctx.getSource();
					ServerLevel level = source.getLevel();
					ArcLayout layout = KnightContent.placeArc(level, BlockPos.containing(source.getPosition()), ArcLayout.WHOLE, Rotation.NONE);
					KnightContent.moveOutOfArc(source.getEntity(), layout);
					FallenKnightEntity knight = KnightContent.spawnKnight(level, layout);
					BlockPos at = knight == null ? layout.kneel() : knight.blockPosition();
					source.sendSuccess(() -> Component.translatable("mcextended.command.knight.arc", at.getX(), at.getY(), at.getZ()), true);
					return 1;
				}))
				.then(Commands.literal("arc_detruit").executes(ctx -> {
					CommandSourceStack source = ctx.getSource();
					ServerLevel level = source.getLevel();
					var template = ArcLayout.BROKEN.get(level.getRandom().nextInt(ArcLayout.BROKEN.size()));
					ArcLayout layout = KnightContent.placeArc(level, BlockPos.containing(source.getPosition()), template, Rotation.NONE);
					KnightContent.moveOutOfArc(source.getEntity(), layout);
					KnightContent.plantSword(level, layout.anvil(), level.getRandom());
					BlockPos at = layout.anvil();
					source.sendSuccess(() -> Component.translatable("mcextended.command.knight.broken", at.getX(), at.getY(), at.getZ()), true);
					return 1;
				}))
				.then(Commands.literal("invoquer").executes(ctx -> {
					CommandSourceStack source = ctx.getSource();
					ServerLevel level = source.getLevel();
					FallenKnightEntity knight = FallenKnightEntity.TYPE.create(level, EntitySpawnReason.COMMAND);
					if (knight == null) {
						return 0;
					}
					Vec3 pos = source.getPosition();
					knight.snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
					level.addFreshEntity(knight);
					source.sendSuccess(() -> Component.translatable("mcextended.command.knight.summoned"), true);
					return 1;
				}));
	}

	/**
	 * {@code /elite calamar ile} : pose l'île du calamar (plateforme ronde de 21 blocs) sous le joueur, avec le Calamar géant
	 * de l'End caché dessous (il se réveille quand on monte sur la plateforme).
	 */
	private static LiteralArgumentBuilder<CommandSourceStack> krakenCommand() {
		return Commands.literal("calamar").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("ile").executes(ctx -> {
					CommandSourceStack source = ctx.getSource();
					ServerLevel level = source.getLevel();
					BlockPos feet = BlockPos.containing(source.getPosition());
					BlockPos top = feet.below();
					KrakenEntity kraken = KrakenContent.placeIsland(level, feet);
					if (kraken == null) {
						return 0;
					}
					if (source.getEntity() != null) {
						// À côté du pilier qui se dresse au centre de la plateforme.
						source.getEntity().teleportTo(top.getX() + 0.5, top.getY() + 1.0, top.getZ() + 3.5);
					}
					source.sendSuccess(() -> Component.translatable("mcextended.command.kraken.island", top.getX(), top.getY(), top.getZ()), true);
					return 1;
				}));
	}

	/** {@code /elite evoluer} : fait évoluer l'élite le plus proche (16 blocs). */
	private static int evolveNearest(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		ServerLevel level = source.getLevel();
		Vec3 pos = source.getPosition();
		Mob nearest = null;
		double best = Double.MAX_VALUE;
		for (Mob mob : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(pos, pos).inflate(16), EliteManager::isElite)) {
			double distance = mob.distanceToSqr(pos);
			if (mob.isAlive() && distance < best) {
				best = distance;
				nearest = mob;
			}
		}
		if (nearest == null) {
			source.sendFailure(Component.translatable("mcextended.command.no_elite_nearby"));
			return 0;
		}
		if (!EliteEvolution.evolve(level, nearest)) {
			source.sendFailure(Component.translatable("mcextended.command.max_rank"));
			return 0;
		}
		Mob evolved = nearest;
		source.sendSuccess(() -> Component.translatable("mcextended.evolution.ranked_up", evolved.getDisplayName()), true);
		return 1;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> summonCommand(CommandBuildContext buildContext) {
		var entityArgument = Commands.argument("mob", ResourceArgument.resource(buildContext, Registries.ENTITY_TYPE));
		for (EliteRank rank : EliteRank.values()) {
			var rankLiteral = Commands.literal(rank.id()).executes(ctx -> summon(ctx, rank, null));
			for (EliteTrait trait : EliteTrait.values()) {
				rankLiteral.then(Commands.literal(trait.id()).executes(ctx -> summon(ctx, rank, trait)));
			}
			entityArgument.then(rankLiteral);
		}
		return Commands.literal("summon")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(entityArgument);
	}

	private static int summon(CommandContext<CommandSourceStack> ctx, EliteRank rank, EliteTrait forcedTrait) throws CommandSyntaxException {
		CommandSourceStack source = ctx.getSource();
		EntityType<?> type = ResourceArgument.getSummonableEntityType(ctx, "mob").value();
		ServerLevel level = source.getLevel();
		Entity entity = type.create(level, EntitySpawnReason.COMMAND);
		if (!(entity instanceof Mob mob) || !EliteManager.canBecomeElite(mob)) {
			if (entity != null) {
				entity.discard();
			}
			source.sendFailure(Component.translatable("mcextended.command.cannot_be_elite"));
			return 0;
		}

		Vec3 pos = source.getPosition();
		mob.snapTo(pos.x, pos.y, pos.z, source.getRotation().y, 0.0F);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.COMMAND, null);

		List<EliteTrait> traits = new ArrayList<>(EliteTrait.roll(mob, rank.traitCount(), mob.getRandom()));
		if (forcedTrait != null && !traits.contains(forcedTrait)) {
			if (!traits.isEmpty()) {
				traits.remove(traits.size() - 1);
			}
			traits.add(0, forcedTrait);
		}
		EliteManager.makeElite(mob, rank, traits);
		level.addFreshEntityWithPassengers(mob);

		source.sendSuccess(() -> Component.translatable("mcextended.command.summoned", mob.getDisplayName()), true);
		return 1;
	}

	private static int showThreat(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayerOrException();
		ServerLevel level = source.getLevel();
		BlockPos pos = player.blockPosition();
		EliteThreat.Result threat = EliteThreat.compute(level, pos, level.getCurrentDifficultyAt(pos));

		source.sendSuccess(() -> Component.translatable("mcextended.command.threat.header",
				Component.literal(format(threat.total())).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)), false);
		source.sendSuccess(() -> Component.translatable("mcextended.command.threat.breakdown",
				format(threat.days()), format(threat.regional()), format(threat.dimension()),
				format(threat.progression()), format(threat.difficulty())).withStyle(ChatFormatting.GRAY), false);
		source.sendSuccess(() -> Component.translatable("mcextended.command.threat.chance",
				Component.literal(format(threat.eliteChance() * 100.0)).withStyle(ChatFormatting.YELLOW)), false);

		MutableComponent ranks = Component.translatable("mcextended.command.threat.ranks").withStyle(ChatFormatting.GRAY);
		for (Map.Entry<EliteRank, Double> entry : threat.rankChances().entrySet()) {
			EliteRank rank = entry.getKey();
			ranks.append(Component.literal("  "));
			ranks.append(Component.translatable(rank.translationKey()).withStyle(style -> style.withColor(rank.color())));
			ranks.append(Component.literal(" " + format(entry.getValue() * 100.0) + "%").withStyle(ChatFormatting.WHITE));
		}
		source.sendSuccess(() -> ranks, false);
		return 1;
	}

	private static String format(double value) {
		return String.format(java.util.Locale.ROOT, "%.1f", value);
	}
}
