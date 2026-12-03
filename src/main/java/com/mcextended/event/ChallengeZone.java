package com.mcextended.event;

import com.mcextended.challenge.ChallengeBell;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * La partie visible d'un défi : le cercle de particules et la cloche qui tourne au centre.
 *
 * <p>Tout ce qui appartient à un défi (monstres, cloche) porte la même étiquette, propre à ce défi. Les petits cubes
 * de magma et les monstres qui se transforment en héritent. Si le jeu plante en plein défi, ce qui traîne est
 * reconnu à son étiquette et retiré quand le monde est rechargé.
 */
final class ChallengeZone {
	private static final String TAG_PREFIX = "mcextended.challenge.";
	/** La cloche posée vient d'un joueur (et pas d'une commande) : elle doit lui revenir. */
	private static final String TAG_OWNED = "mcextended.challenge_bell_owned";
	/** Distance entre deux points du cercle, en blocs. */
	private static final double POINT_SPACING = 1.5;
	/** Jusqu'où chercher le sol, au-dessus et en dessous de la hauteur du centre. */
	private static final int GROUND_RANGE = 16;
	private static final double BELL_HEIGHT = 1.5;
	/** Le centre reste chargé (en tronçons autour) même si le joueur s'éloigne pendant le compte à rebours. */
	private static final int LOADED_RADIUS = 4;

	/** Les défis en cours, par étiquette. */
	private static final Map<String, ChallengeEvent> LIVE = new HashMap<>();
	/** Restes d'un défi interrompu par un plantage, à retirer à la fin du tick. */
	private static final List<Entity> STRAYS = new ArrayList<>();

	private final ServerLevel level;
	private final ChallengeKind kind;
	private final BlockPos center;
	private final String tag = TAG_PREFIX + UUID.randomUUID();
	private final Vec3 bellPos;
	private Display.ItemDisplay display;
	private Interaction button;

	ChallengeZone(ChallengeEvent event, ServerLevel level, ChallengeKind kind, BlockPos center) {
		this.level = level;
		this.kind = kind;
		this.center = center;
		BlockPos ground = findGround(center);
		this.bellPos = Vec3.atBottomCenterOf(ground != null ? ground : center).add(0, BELL_HEIGHT, 0);
		LIVE.put(tag, event);
	}

	static void register() {
		UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			// Le jeu envoie chaque clic deux fois (avec et sans l'endroit touché) : un seul compte.
			if (hit != null || hand != InteractionHand.MAIN_HAND || !(entity instanceof Interaction) || !(player instanceof ServerPlayer serverPlayer)) {
				return InteractionResult.PASS;
			}
			ChallengeEvent challenge = challengeOf(entity);
			if (challenge == null) {
				return InteractionResult.PASS;
			}
			challenge.tryCashOut(serverPlayer);
			return InteractionResult.SUCCESS;
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (tagOf(entity) != null && challengeOf(entity) == null) {
				STRAYS.add(entity);
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			if (!STRAYS.isEmpty()) {
				for (Entity entity : List.copyOf(STRAYS)) {
					if (entity.level() == world) {
						removeStray(world, entity);
						STRAYS.remove(entity);
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STRAYS.clear();
			LIVE.clear();
		});
	}

	private static void removeStray(ServerLevel level, Entity entity) {
		if (entity.isRemoved()) {
			return;
		}
		if (entity instanceof Display.ItemDisplay bell && entity.getTags().contains(TAG_OWNED)) {
			// Le jeu a planté en plein défi : la cloche n'est pas perdue, elle tombe au sol.
			ItemStack stack = ChallengeBell.wear(bell.getItemStack());
			if (!stack.isEmpty()) {
				dropBell(level, entity.position(), stack);
			}
		}
		vanish(entity);
	}

	private static String tagOf(Entity entity) {
		for (String tag : entity.getTags()) {
			if (tag.startsWith(TAG_PREFIX)) {
				return tag;
			}
		}
		return null;
	}

	/** Le défi en cours auquel appartient cette entité, ou {@code null}. */
	static ChallengeEvent challengeOf(Entity entity) {
		return LIVE.isEmpty() ? null : LIVE.get(tagOf(entity));
	}

	static boolean isChallengeEntity(Entity entity) {
		return tagOf(entity) != null;
	}

	/** Un monstre appelé par un monstre du défi fait lui aussi partie du défi. */
	static void join(Entity from, Entity added) {
		String tag = tagOf(from);
		if (tag != null) {
			added.addTag(tag);
		}
	}

	// ------------------------------------------------------------------
	// Monstres
	// ------------------------------------------------------------------

	/** Marque un monstre du défi (et sa monture ou son cavalier). Il ne ramasse rien : son butin n'est qu'à lui. */
	void mark(Mob mob) {
		mob.getRootVehicle().getSelfAndPassengers().forEach(entity -> {
			entity.addTag(tag);
			if (entity instanceof Mob member) {
				member.setCanPickUpLoot(false);
			}
		});
	}

	private List<Entity> members() {
		List<Entity> members = new ArrayList<>();
		for (Entity entity : level.getAllEntities()) {
			if (entity.getTags().contains(tag)) {
				members.add(entity);
			}
		}
		return members;
	}

	private static void vanish(Entity entity) {
		if (entity instanceof Slime slime) {
			// Un cube en train de mourir se diviserait en disparaissant.
			slime.setSize(1, false);
		}
		entity.discard();
	}

	// ------------------------------------------------------------------
	// Cloche et cercle
	// ------------------------------------------------------------------

	/** Pose la cloche au centre. {@code owned} : elle vient d'un joueur. */
	void showBell(ItemStack stack, boolean owned) {
		if (display == null) {
			display = EntityType.ITEM_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
			button = EntityType.INTERACTION.create(level, EntitySpawnReason.TRIGGERED);
			display.setPos(bellPos.x, bellPos.y, bellPos.z);
			display.setItemTransform(ItemDisplayContext.FIXED);
			display.setBrightnessOverride(Brightness.FULL_BRIGHT);
			display.setPosRotInterpolationDuration(10);
			display.addTag(tag);
			button.setPos(bellPos.x, bellPos.y - 0.6, bellPos.z);
			button.setWidth(1.1F);
			button.setHeight(1.2F);
			button.setResponse(true);
			button.addTag(tag);
			level.addFreshEntity(display);
			level.addFreshEntity(button);
		}
		display.setItemStack(stack.copy());
		if (owned) {
			display.addTag(TAG_OWNED);
		}
	}

	/** Appelé toutes les demi-secondes. */
	void tick(long time) {
		level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, new ChunkPos(center), LOADED_RADIUS);
		// Un tour en 6 secondes ; le jeu adoucit le mouvement entre deux mises à jour.
		display.setYRot((display.getYRot() + 30.0F) % 360.0F);
		ParticleOptions particle = particle();
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI * 2.0 * i / 8 + time * 0.05;
			level.sendParticles(particle, bellPos.x + Math.cos(angle) * 0.9, bellPos.y, bellPos.z + Math.sin(angle) * 0.9, 1, 0.05, 0.25, 0.05, 0.0);
		}
		if (time % 20 == 0) {
			drawCircle(particle);
		}
	}

	private ParticleOptions particle() {
		return switch (kind) {
			case OVERWORLD -> ParticleTypes.SOUL_FIRE_FLAME;
			case NETHER -> ParticleTypes.FLAME;
			case END -> ParticleTypes.REVERSE_PORTAL;
		};
	}

	private void drawCircle(ParticleOptions particle) {
		double radius = ChallengeEvent.MAX_DISTANCE;
		List<ServerPlayer> viewers = new ArrayList<>();
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(Vec3.atCenterOf(center)) < 80 * 80) {
				viewers.add(player);
			}
		}
		int points = (int) Math.round(Math.PI * 2.0 * radius / POINT_SPACING);
		for (int i = 0; i < points && !viewers.isEmpty(); i++) {
			double angle = Math.PI * 2.0 * i / points;
			double x = center.getX() + 0.5 + Math.cos(angle) * radius;
			double z = center.getZ() + 0.5 + Math.sin(angle) * radius;
			BlockPos column = BlockPos.containing(x, center.getY(), z);
			BlockPos ground = findGround(column);
			if (ground == null) {
				if (!level.isLoaded(column) || !isOpen(column)) {
					continue;
				}
				// Au-dessus du vide (End) : le cercle flotte à la hauteur de la cloche.
				ground = column;
			}
			for (ServerPlayer viewer : viewers) {
				// « true » : visible au-delà de 32 blocs, sinon on ne verrait pas le bord d'en face.
				level.sendParticles(viewer, particle, true, false, x, ground.getY() + 0.4, z, 2, 0.05, 0.25, 0.05, 0.0);
			}
		}
	}

	/** La place libre posée sur le sol la plus proche de cette hauteur (marche en grotte comme en surface, et sur l'eau). */
	private BlockPos findGround(BlockPos column) {
		if (!level.isLoaded(column)) {
			return null;
		}
		for (int dy = 0; dy <= GROUND_RANGE; dy++) {
			if (isGround(column.above(dy))) {
				return column.above(dy);
			}
			if (isGround(column.below(dy))) {
				return column.below(dy);
			}
		}
		return null;
	}

	private boolean isGround(BlockPos pos) {
		return isOpen(pos) && !isOpen(pos.below());
	}

	private boolean isOpen(BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
	}

	Interaction button() {
		return button;
	}

	Display.ItemDisplay display() {
		return display;
	}

	// ------------------------------------------------------------------
	// Fin
	// ------------------------------------------------------------------

	/** Retire la cloche. {@code removeMobs} : les monstres du défi disparaissent aussi, sans butin. */
	void close(boolean removeMobs) {
		for (Entity entity : members()) {
			if (removeMobs && entity instanceof Mob mob && !mob.isDeadOrDying()) {
				level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY(0.5), mob.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
			}
			if (removeMobs || !(entity instanceof Mob)) {
				vanish(entity);
			} else {
				entity.removeTag(tag);
			}
		}
		LIVE.remove(tag);
	}

	void dropBell(ItemStack stack) {
		dropBell(level, bellPos, stack);
	}

	private static void dropBell(ServerLevel level, Vec3 pos, ItemStack stack) {
		ItemEntity item = new ItemEntity(level, pos.x, pos.y - 1.0, pos.z, stack, 0.0, 0.1, 0.0);
		// Elle attend son joueur, même s'il met du temps à revenir.
		item.setUnlimitedLifetime();
		level.addFreshEntity(item);
	}

	Vec3 bellPos() {
		return bellPos;
	}
}
