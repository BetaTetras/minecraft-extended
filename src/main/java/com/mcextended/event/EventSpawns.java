package com.mcextended.event;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteManager;
import com.mcextended.elite.EliteRank;
import com.mcextended.elite.EliteThreat;
import com.mcextended.mixin.MobAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Outils communs aux événements : trouver où faire apparaître les mobs, les marquer, les libérer. */
public final class EventSpawns {
	public static final String TAG_EVENT_MOB = "mcextended.event_mob";
	private static final Identifier FOLLOW_RANGE_ID = MinecraftExtended.id("event_follow_range");
	private static final String[] DIRECTIONS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

	private EventSpawns() {
	}

	// ------------------------------------------------------------------
	// Positions
	// ------------------------------------------------------------------

	/**
	 * Cherche un endroit où un mob peut se tenir debout, entre {@code minDist} et {@code maxDist}
	 * blocs de {@code center}, à peu près à la même hauteur (fonctionne en surface comme en grotte).
	 */
	public static BlockPos findStandingPos(ServerLevel level, BlockPos center, double minDist, double maxDist, RandomSource random, int tries) {
		for (int attempt = 0; attempt < tries; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double dist = minDist + random.nextDouble() * Math.max(0.0, maxDist - minDist);
			BlockPos found = findGround(level, center.offset((int) Math.round(Math.cos(angle) * dist), 0, (int) Math.round(Math.sin(angle) * dist)), 8);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** Le sol le plus proche verticalement de {@code pos} (cherche jusqu'à {@code range} blocs au-dessus et en dessous). */
	public static BlockPos findGround(ServerLevel level, BlockPos pos, int range) {
		if (!level.isLoaded(pos)) {
			return null;
		}
		for (int dy = 0; dy <= range; dy++) {
			for (int sign : new int[] {1, -1}) {
				BlockPos candidate = pos.above(dy * sign);
				if (canStandAt(level, candidate)) {
					return candidate;
				}
				if (dy == 0) {
					break;
				}
			}
		}
		// En surface, si rien n'est trouvé autour de la hauteur de départ, on tente le sommet du terrain.
		if (level.canSeeSky(pos)) {
			BlockPos top = new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()), pos.getZ());
			if (Math.abs(top.getY() - pos.getY()) < 24 && canStandAt(level, top)) {
				return top;
			}
		}
		return null;
	}

	public static boolean canStandAt(ServerLevel level, BlockPos pos) {
		if (pos.getY() <= level.getMinY() || pos.getY() >= level.getMaxY() - 2) {
			return false;
		}
		BlockState feet = level.getBlockState(pos);
		BlockState head = level.getBlockState(pos.above());
		BlockState ground = level.getBlockState(pos.below());
		return !feet.blocksMotion() && feet.getFluidState().isEmpty()
				&& !head.blocksMotion() && head.getFluidState().isEmpty()
				&& ground.isFaceSturdy(level, pos.below(), Direction.UP);
	}

	/** Transforme une partie de la roche autour en blocs infestés (pierre, pierre des abîmes, briques…). */
	public static void infestRock(ServerLevel level, BlockPos center, int radius, float chance, RandomSource random) {
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
			if (pos.distSqr(center) > radius * radius || random.nextFloat() >= chance) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (InfestedBlock.isCompatibleHostBlock(state)) {
				level.setBlock(pos, InfestedBlock.infestedStateByHost(state), 2);
			}
		}
	}

	public static boolean isDark(ServerLevel level, BlockPos pos) {
		return level.getBrightness(LightLayer.BLOCK, pos) < 8;
	}

	/** « nord », « sud-est »… : la direction de {@code to} vue depuis {@code from}. */
	public static Component direction(Vec3 from, Vec3 to) {
		double dx = to.x - from.x;
		double dz = to.z - from.z;
		double bearing = (Math.toDegrees(Math.atan2(dx, -dz)) + 360.0) % 360.0;
		int index = (int) Math.round(bearing / 45.0) % 8;
		return Component.translatable("mcextended.direction." + DIRECTIONS[index]);
	}

	// ------------------------------------------------------------------
	// Mobs
	// ------------------------------------------------------------------

	/**
	 * Fait apparaître un mob d'événement : il te cible, te repère de loin et ne disparaît pas
	 * tant que l'événement dure. {@code reason} : TRIGGERED = pas d'élite au hasard,
	 * NATURAL = élite possible comme un mob normal.
	 */
	public static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, BlockPos pos, ServerPlayer target, EntitySpawnReason reason) {
		T mob = type.create(level, reason);
		if (mob == null) {
			return null;
		}
		mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
		if (!level.noCollision(mob)) {
			mob.discard();
			return null;
		}
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
		mob.addTag(TAG_EVENT_MOB);
		mob.setPersistenceRequired();
		if (target != null) {
			AttributeInstance followRange = mob.getAttribute(Attributes.FOLLOW_RANGE);
			if (followRange != null) {
				followRange.addOrReplacePermanentModifier(new AttributeModifier(FOLLOW_RANGE_ID, 48.0, AttributeModifier.Operation.ADD_VALUE));
			}
			mob.setTarget(target);
		}
		level.addFreshEntityWithPassengers(mob);
		return mob;
	}

	/** Fin d'événement : le mob redevient normal (il peut disparaître, il ne te traque plus de loin). */
	public static void release(Mob mob) {
		if (mob.isRemoved()) {
			return;
		}
		mob.removeTag(TAG_EVENT_MOB);
		AttributeInstance followRange = mob.getAttribute(Attributes.FOLLOW_RANGE);
		if (followRange != null) {
			followRange.removeModifier(FOLLOW_RANGE_ID);
		}
		if (!mob.getTags().contains(com.mcextended.elite.NemesisManager.TAG_NEMESIS)) {
			((MobAccessor) mob).mcextended$setPersistenceRequired(false);
		}
	}

	/** Fait fuir un mob loin du joueur (horde dispersée…). */
	public static void flee(Mob mob, Vec3 from) {
		mob.setTarget(null);
		Vec3 away = mob.position().subtract(from).normalize().scale(24.0);
		mob.getNavigation().moveTo(mob.getX() + away.x, mob.getY(), mob.getZ() + away.z, 1.3);
	}

	// ------------------------------------------------------------------
	// Rangs
	// ------------------------------------------------------------------

	/** Le rang le plus haut que la menace autorise. */
	public static EliteRank maxRank(double threat) {
		EliteRank best = EliteRank.CHARBON;
		for (EliteRank rank : EliteRank.values()) {
			if (threat >= rank.minThreat()) {
				best = rank;
			}
		}
		return best;
	}

	public static EliteRank atLeast(EliteRank rank, EliteRank minimum) {
		return rank.ordinal() >= minimum.ordinal() ? rank : minimum;
	}

	public static EliteRank shift(EliteRank rank, int offset) {
		int index = Math.max(0, Math.min(EliteRank.values().length - 1, rank.ordinal() + offset));
		return EliteRank.values()[index];
	}

	/** Un rang tiré selon la menace, mais jamais au-dessus de {@code cap}. */
	public static EliteRank rollCapped(EliteThreat.Result threat, RandomSource random, EliteRank cap) {
		EliteRank rank = threat.rollRank(random);
		return rank.ordinal() > cap.ordinal() ? cap : rank;
	}

	public static void makeElite(Mob mob, EliteRank rank) {
		if (mob != null && !EliteManager.isElite(mob)) {
			EliteManager.makeElite(mob, rank, mob.getRandom());
		}
	}
}
