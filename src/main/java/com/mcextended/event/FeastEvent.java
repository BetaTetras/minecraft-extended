package com.mcextended.event;

import com.mcextended.elite.EliteEvolution;
import com.mcextended.elite.EliteRank;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Festin : un groupe d'élites a trouvé un filon de minerai près du joueur et le dévore.
 * S'ils finissent le filon, ils évoluent tous. Tue-les avant : le reste du filon est pour toi.
 */
public class FeastEvent extends WorldEvent {
	private static final int SEARCH_RADIUS = 24;
	private static final int BITE_INTERVAL = 30;
	private final List<BlockPos> vein = new ArrayList<>();
	private Vec3 veinCenter;
	private int initialOres;
	private long nextBite;

	@Override
	public String id() {
		return "festin";
	}

	@Override
	public EventTier tier() {
		return EventTier.RARE;
	}

	@Override
	protected int duration() {
		return 20 * 60 * 8;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		if (!findVein(player.blockPosition())) {
			return false;
		}
		int count = 3 + (int) (threat.total() / 30);
		EliteRank cap = EventSpawns.shift(EventSpawns.atLeast(EventSpawns.maxRank(threat.total()), EliteRank.CUIVRE), -1);
		BlockPos anchor = BlockPos.containing(veinCenter);
		for (int i = 0; i < count; i++) {
			BlockPos pos = EventSpawns.findStandingPos(level, anchor, 1, 3, random, 12);
			if (pos == null) {
				continue;
			}
			EntityType<? extends Mob> type = random.nextFloat() < 0.7F ? EntityType.ZOMBIE : EntityType.SKELETON;
			// Ils mangent : ils ne viennent pas te chercher tout de suite (pas de cible au départ).
			Mob mob = EventSpawns.spawn(level, type, pos, null, EntitySpawnReason.TRIGGERED);
			if (mob != null) {
				EventSpawns.makeElite(mob, EventSpawns.rollCapped(threat, random, cap));
				mobs.add(mob);
			}
		}
		if (mobs.isEmpty()) {
			return false;
		}
		initialOres = vein.size();
		nextBite = level.getGameTime() + BITE_INTERVAL;
		BlockState ore = level.getBlockState(vein.getFirst());
		int distance = (int) Math.round(Math.sqrt(player.distanceToSqr(veinCenter)));
		Component where = veinCenter.y < player.getY() - 3 ? Component.translatable("mcextended.event.below")
				: veinCenter.y > player.getY() + 3 ? Component.translatable("mcextended.event.above") : Component.empty();
		broadcast(Component.translatable("mcextended.event.festin.start", ore.getBlock().getName(), distance,
				EventSpawns.direction(player.position(), veinCenter), where));
		return true;
	}

	/** Cherche le filon le plus précieux autour du joueur (au moins 3 blocs de minerai reliés). */
	private boolean findVein(BlockPos center) {
		BlockPos bestSeed = null;
		int bestValue = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-SEARCH_RADIUS, -12, -SEARCH_RADIUS), center.offset(SEARCH_RADIUS, 12, SEARCH_RADIUS))) {
			int value = EliteEvolution.oreValue(level.getBlockState(pos));
			if (value > bestValue || (value == bestValue && value > 0 && random.nextFloat() < 0.05F)) {
				List<BlockPos> cluster = collectVein(pos.immutable());
				if (cluster.size() >= 3) {
					bestValue = value;
					bestSeed = pos.immutable();
				}
			}
		}
		if (bestSeed == null) {
			return false;
		}
		vein.addAll(collectVein(bestSeed));
		double x = 0;
		double y = 0;
		double z = 0;
		for (BlockPos pos : vein) {
			x += pos.getX() + 0.5;
			y += pos.getY() + 0.5;
			z += pos.getZ() + 0.5;
		}
		veinCenter = new Vec3(x / vein.size(), y / vein.size(), z / vein.size());
		return true;
	}

	/** Tous les blocs de minerai de même valeur reliés à {@code seed}. */
	private List<BlockPos> collectVein(BlockPos seed) {
		int value = EliteEvolution.oreValue(level.getBlockState(seed));
		List<BlockPos> result = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> queue = new ArrayDeque<>();
		queue.add(seed);
		seen.add(seed);
		while (!queue.isEmpty() && result.size() < 32) {
			BlockPos pos = queue.poll();
			if (EliteEvolution.oreValue(level.getBlockState(pos)) != value) {
				continue;
			}
			result.add(pos);
			for (Direction direction : Direction.values()) {
				BlockPos next = pos.relative(direction);
				if (seen.add(next) && next.distManhattan(seed) < 8) {
					queue.add(next);
				}
			}
		}
		return result;
	}

	private int remainingOres() {
		int remaining = 0;
		for (BlockPos pos : vein) {
			if (EliteEvolution.oreValue(level.getBlockState(pos)) > 0) {
				remaining++;
			}
		}
		return remaining;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (aliveCount() == 0) {
			finish(true, Component.translatable("mcextended.event.festin.win", remainingOres()));
			return;
		}
		if (remainingOres() == 0) {
			finish(false, Component.translatable("mcextended.event.festin.fail"));
			return;
		}
		boolean bite = time >= nextBite;
		if (bite) {
			nextBite = time + BITE_INTERVAL;
		}
		for (Mob mob : mobs) {
			if (!mob.isAlive() || mob.getTarget() != null) {
				continue;
			}
			if (mob.distanceToSqr(veinCenter) > 4 * 4) {
				mob.getNavigation().moveTo(veinCenter.x, veinCenter.y, veinCenter.z, 1.0);
			} else if (bite) {
				BlockPos closest = null;
				double best = Double.MAX_VALUE;
				for (BlockPos pos : vein) {
					double distance = mob.distanceToSqr(Vec3.atCenterOf(pos));
					if (distance < best && distance < 4.5 * 4.5 && EliteEvolution.oreValue(level.getBlockState(pos)) > 0) {
						best = distance;
						closest = pos;
					}
				}
				if (closest != null) {
					EliteEvolution.devour(level, mob, closest);
				}
			}
		}
	}

	@Override
	protected float progress(long time) {
		return initialOres == 0 ? 0 : (float) remainingOres() / initialOres;
	}

	@Override
	protected Component barTitle() {
		return Component.translatable("mcextended.event.festin.bar", remainingOres());
	}

	public Vec3 veinCenter() {
		return veinCenter;
	}

	public int initialOres() {
		return initialOres;
	}

	public int oresLeft() {
		return remainingOres();
	}
}
