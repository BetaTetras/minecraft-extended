package com.mcextended.event;

import com.mcextended.challenge.ChallengeBell;
import com.mcextended.elite.EliteRank;
import com.mcextended.enchant.ModEnchantments;
import com.mcextended.meteor.MeteorContent;
import com.mcextended.ruby.RubyContent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Le défi de la cloche : 5 vagues de plus en plus dures, déclenchées par le joueur avec une cloche de défi.
 * Il y a une cloche par monde (Overworld, Nether, End), chacune avec ses monstres et son butin ({@link ChallengeKind}).
 *
 * <ul>
 *   <li>Difficulté fixe pour chaque cloche (Overworld &lt; Nether &lt; End) : elle ne dépend pas de la menace.</li>
 *   <li>Chaque vague tenue ajoute de l'équipement au butin. On ne le touche qu'en s'arrêtant entre deux vagues
 *       (clic droit sur la cloche posée au centre) ou après la 5e vague.</li>
 *   <li>La zone est un cercle de particules de 32 blocs de rayon. Dehors : Assombrissement et compte à rebours de
 *       10 secondes. Compte à rebours écoulé ou mort = monstres et butin disparaissent.</li>
 *   <li>Tout ce que lâchent les monstres va dans le butin du défi, pas au sol.</li>
 *   <li>20 secondes de pause entre les vagues. Les monstres arrivent de tous les côtés ; bloqués, ils cassent les
 *       blocs tendres qui les gênent ou montent sur des piliers de pierre pour t'atteindre.</li>
 * </ul>
 */
public class ChallengeEvent extends WorldEvent {
	public static final int WAVES = 5;
	/** Rayon de la zone du défi (à l'horizontale) autour de l'endroit où la cloche a sonné. */
	public static final double MAX_DISTANCE = 32.0;
	/** Temps passé hors de la zone avant de perdre le défi, en ticks. */
	public static final int OUTSIDE_TICKS = 20 * 10;
	/** Pause entre deux vagues, en ticks. */
	public static final int PAUSE_TICKS = 20 * 20;
	/** Temps passé bloqué (en mises à jour de 1/2 s) avant qu'un monstre creuse ou monte. */
	private static final int STUCK_UPDATES = 6;
	/** Nombre d'endroits essayés pour faire apparaître chaque monstre. */
	private static final int SPAWN_ATTEMPTS = 10;
	/** Les blocs plus durs que ça résistent aux monstres (pierre 1,5, planches 2, pierre des abîmes 3, obsidienne 50). */
	private static final float MAX_BREAKABLE_HARDNESS = 3.0F;

	private final ChallengeKind kind;
	private BlockPos center;
	/** Vague en cours (1 à 5), 0 avant la première. */
	private int wave;
	private int waveTotal;
	/** Tick de fin de la pause en cours, ou -1 pendant une vague. */
	private long pauseEnd = -1;
	/** Tick où le joueur est sorti de la zone, ou -1 s'il est dedans. */
	private long outsideSince = -1;
	private ChallengeZone zone;
	/** La cloche du joueur, posée au centre pendant le défi (vide si le défi est lancé par commande). */
	private ItemStack bell = ItemStack.EMPTY;
	/** L'équipement gagné en tenant les vagues. */
	private final List<ItemStack> prizes = new ArrayList<>();
	/** Tout ce que les monstres du défi ont lâché. */
	private final List<ItemStack> mobLoot = new ArrayList<>();
	private final Map<Mob, Double> lastDistance = new HashMap<>();
	private final Map<Mob, Integer> stuck = new HashMap<>();
	private final List<BlockPos> pillars = new ArrayList<>();

	public ChallengeEvent(ChallengeKind kind) {
		this.kind = kind;
	}

	public ChallengeKind kind() {
		return kind;
	}

	@Override
	public String id() {
		return kind.eventId();
	}

	@Override
	public EventTier tier() {
		return EventTier.RARE;
	}

	@Override
	protected int duration() {
		return 20 * 60 * 30;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		if (level.getDifficulty() == Difficulty.PEACEFUL || (!forced && level.dimension() != kind.dimension())) {
			return false;
		}
		center = player.blockPosition();
		zone = new ChallengeZone(this, level, kind, center);
		level.playSound(null, center.getX() + 0.5, center.getY(), center.getZ() + 0.5, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0F, 0.6F);
		level.playSound(null, center.getX() + 0.5, center.getY(), center.getZ() + 0.5, SoundEvents.RAID_HORN, SoundSource.HOSTILE, 1.5F, 0.8F);
		broadcast(Component.translatable("mcextended.event.defi.start", WAVES, (int) MAX_DISTANCE));
		if (!startWave(player, 1)) {
			return false;
		}
		zone.showBell(new ItemStack(ChallengeBell.item(kind)), false);
		return true;
	}

	/** La cloche quitte la main du joueur : c'est elle qui flotte au centre, et elle lui revient à la fin. */
	public void placeBell(ItemStack inHand) {
		bell = inHand.split(1);
		zone.showBell(bell, true);
	}

	// ------------------------------------------------------------------
	// Les vagues
	// ------------------------------------------------------------------

	private boolean startWave(ServerPlayer player, int number) {
		wave = number;
		pauseEnd = -1;
		lastDistance.clear();
		stuck.clear();
		List<Mob> spawned = new ArrayList<>();
		switch (kind) {
			case OVERWORLD -> overworldWave(player, number, spawned);
			case NETHER -> netherWave(player, number, spawned);
			case END -> endWave(player, number, spawned);
		}
		if (spawned.isEmpty()) {
			return false;
		}
		spawned.forEach(zone::mark);
		waveTotal = spawned.size();
		level.playSound(null, center.getX() + 0.5, center.getY(), center.getZ() + 0.5, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0F, 0.5F + 0.1F * number);
		broadcast(Component.translatable(number == WAVES ? "mcextended.event.defi.last_wave" : "mcextended.event.defi.wave", number, WAVES, waveTotal));
		return true;
	}

	/** Overworld : zombies, squelettes, araignées, poissons d'argent ; chef élite Diamant. */
	private void overworldWave(ServerPlayer player, int number, List<Mob> spawned) {
		switch (number) {
			case 1 -> {
				spawnMany(player, EntityType.ZOMBIE, 4, spawned);
				spawnMany(player, EntityType.SKELETON, 4, spawned);
			}
			case 2 -> {
				spawnMany(player, EntityType.ZOMBIE, 5, spawned);
				spawnMany(player, EntityType.SKELETON, 4, spawned);
				spawnMany(player, EntityType.SPIDER, 3, spawned);
				eliteAmong(spawned, EliteRank.FER);
			}
			case 3 -> {
				spawnMany(player, EntityType.ZOMBIE, 5, spawned);
				spawnMany(player, EntityType.SKELETON, 4, spawned);
				eliteAmong(spawned, EliteRank.OR, EliteRank.FER);
				spawnMany(player, EntityType.SILVERFISH, 6, spawned);
			}
			case 4 -> {
				spawnMany(player, EntityType.ZOMBIE, 5, spawned);
				spawnMany(player, EntityType.SKELETON, 4, spawned);
				spawnMany(player, EntityType.HUSK, 4, spawned);
				eliteAmong(spawned, EliteRank.OR, EliteRank.FER, EliteRank.FER);
				int before = spawned.size();
				spawnMany(player, EntityType.SPIDER, 5, spawned);
				for (Mob spider : spawned.subList(before, spawned.size())) {
					// Les araignées sauteuses : elles passent par-dessus les murs bas.
					spider.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, MobEffectInstance.INFINITE_DURATION, 2, false, false));
				}
			}
			default -> {
				spawnMany(player, EntityType.ZOMBIE, 6, spawned);
				spawnMany(player, EntityType.SKELETON, 5, spawned);
				spawnMany(player, EntityType.STRAY, 4, spawned);
				spawnMany(player, EntityType.SPIDER, 5, spawned);
				// Le chef de la dernière vague : un élite Diamant, avec deux élites Or.
				eliteAmong(spawned, EliteRank.DIAMANT, EliteRank.OR, EliteRank.OR);
			}
		}
	}

	/** Nether : squelettes wither, brutes piglins, blazes, cubes de magma, hoglins ; chef élite Netherite. */
	private void netherWave(ServerPlayer player, int number, List<Mob> spawned) {
		switch (number) {
			case 1 -> {
				spawnMany(player, EntityType.WITHER_SKELETON, 4, spawned);
				spawnMany(player, EntityType.MAGMA_CUBE, 3, spawned);
				spawnMany(player, EntityType.BLAZE, 3, spawned);
				eliteAmong(spawned, EliteRank.FER);
			}
			case 2 -> {
				spawnMany(player, EntityType.WITHER_SKELETON, 4, spawned);
				spawnMany(player, EntityType.PIGLIN_BRUTE, 3, spawned);
				spawnMany(player, EntityType.BLAZE, 3, spawned);
				spawnMany(player, EntityType.MAGMA_CUBE, 2, spawned);
				eliteAmong(spawned, EliteRank.OR, EliteRank.FER);
			}
			case 3 -> {
				spawnMany(player, EntityType.WITHER_SKELETON, 4, spawned);
				spawnMany(player, EntityType.PIGLIN_BRUTE, 3, spawned);
				spawnMany(player, EntityType.HOGLIN, 3, spawned);
				spawnMany(player, EntityType.BLAZE, 3, spawned);
				spawnMany(player, EntityType.MAGMA_CUBE, 2, spawned);
				eliteAmong(spawned, EliteRank.OR, EliteRank.OR);
			}
			case 4 -> {
				spawnMany(player, EntityType.WITHER_SKELETON, 5, spawned);
				spawnMany(player, EntityType.PIGLIN_BRUTE, 4, spawned);
				spawnMany(player, EntityType.HOGLIN, 3, spawned);
				spawnMany(player, EntityType.BLAZE, 4, spawned);
				spawnMany(player, EntityType.MAGMA_CUBE, 2, spawned);
				eliteAmong(spawned, EliteRank.DIAMANT, EliteRank.OR, EliteRank.OR);
			}
			default -> {
				spawnMany(player, EntityType.WITHER_SKELETON, 6, spawned);
				spawnMany(player, EntityType.PIGLIN_BRUTE, 5, spawned);
				spawnMany(player, EntityType.HOGLIN, 3, spawned);
				spawnMany(player, EntityType.BLAZE, 4, spawned);
				spawnMany(player, EntityType.MAGMA_CUBE, 2, spawned);
				// Le chef : un squelette wither élite Netherite, avec deux élites Diamant.
				eliteAmong(spawned, EliteRank.NETHERITE, EliteRank.DIAMANT, EliteRank.DIAMANT);
			}
		}
	}

	/** End : endermen, shulkers, endermites ; les élites les plus forts, chef élite Netherite plus coriace. */
	private void endWave(ServerPlayer player, int number, List<Mob> spawned) {
		switch (number) {
			case 1 -> {
				spawnMany(player, EntityType.ENDERMAN, 5, spawned);
				spawnMany(player, EntityType.ENDERMITE, 5, spawned);
				eliteAmong(spawned, EliteRank.OR);
			}
			case 2 -> {
				spawnMany(player, EntityType.ENDERMAN, 6, spawned);
				spawnMany(player, EntityType.SHULKER, 2, spawned);
				spawnMany(player, EntityType.ENDERMITE, 4, spawned);
				eliteAmong(spawned, EliteRank.OR, EliteRank.OR);
			}
			case 3 -> {
				spawnMany(player, EntityType.ENDERMAN, 7, spawned);
				spawnMany(player, EntityType.SHULKER, 4, spawned);
				spawnMany(player, EntityType.ENDERMITE, 4, spawned);
				eliteAmong(spawned, EliteRank.DIAMANT, EliteRank.OR);
			}
			case 4 -> {
				spawnMany(player, EntityType.ENDERMAN, 8, spawned);
				spawnMany(player, EntityType.SHULKER, 5, spawned);
				spawnMany(player, EntityType.ENDERMITE, 5, spawned);
				eliteAmong(spawned, EliteRank.DIAMANT, EliteRank.DIAMANT, EliteRank.OR);
			}
			default -> {
				spawnMany(player, EntityType.ENDERMAN, 10, spawned);
				spawnMany(player, EntityType.SHULKER, 5, spawned);
				spawnMany(player, EntityType.ENDERMITE, 5, spawned);
				eliteAmong(spawned, EliteRank.NETHERITE, EliteRank.DIAMANT, EliteRank.DIAMANT);
				// Plus coriace que le chef du Nether : il encaisse moins de dégâts.
				spawned.getFirst().addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
			}
		}
	}

	private void spawnMany(ServerPlayer player, EntityType<? extends Mob> type, int count, List<Mob> out) {
		for (int i = 0; i < count; i++) {
			Mob mob = null;
			// L'endroit tiré peut être trop étroit (une araignée contre une pente) : on en essaie d'autres.
			for (int attempt = 0; attempt < SPAWN_ATTEMPTS && mob == null; attempt++) {
				// Tout autour de la cloche, pas d'une seule direction.
				BlockPos pos = EventSpawns.findStandingPos(level, center, 14, 22, random, 12);
				if (pos == null) {
					pos = EventSpawns.findStandingPos(level, center, 6, 14, random, 12);
				}
				if (pos == null) {
					break;
				}
				mob = EventSpawns.spawn(level, type, pos, player, EntitySpawnReason.TRIGGERED);
			}
			if (mob != null) {
				mobs.add(mob);
				out.add(mob);
			}
		}
	}

	/** Rend élites les premiers mobs de la liste, avec ces rangs (le premier est le chef). */
	private static void eliteAmong(List<Mob> spawned, EliteRank... ranks) {
		for (int i = 0; i < ranks.length && i < spawned.size(); i++) {
			EventSpawns.makeElite(spawned.get(i), ranks[i]);
		}
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		zone.tick(time);
		checkZone(player, time);
		if (isFinished()) {
			return;
		}

		if (pauseEnd >= 0) {
			if (time >= pauseEnd && !startWave(player, wave + 1)) {
				// Plus aucun endroit où faire apparaître les monstres : on s'arrête là, le butin est gardé.
				finish(true, Component.translatable("mcextended.event.defi.no_room"));
			}
			return;
		}

		if (time % 20 == 0) {
			retarget(player, 64);
		}
		helpStuckMobs(player);

		if (aliveCount() == 0) {
			endOfWave(player, time);
		}
	}

	/** Hors de la zone : Assombrissement et compte à rebours. Revenir l'annule ; à 0, tout est perdu. */
	private void checkZone(ServerPlayer player, long time) {
		if (horizontalDistanceSqr(player) <= MAX_DISTANCE * MAX_DISTANCE) {
			if (outsideSince >= 0) {
				clearCountdown(player);
			}
			return;
		}
		if (outsideSince < 0) {
			outsideSince = time;
		}
		long elapsed = time - outsideSince;
		if (elapsed >= OUTSIDE_TICKS) {
			finish(false, Component.translatable("mcextended.event.defi.fled"));
			return;
		}
		// Renouvelé tant qu'on est dehors ; il s'efface tout seul 3 secondes après le retour.
		player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
		if (elapsed % 20 == 0) {
			long seconds = (OUTSIDE_TICKS - elapsed) / 20;
			player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 25, 5));
			player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("mcextended.event.defi.outside")));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(Long.toString(seconds)).withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1.0F, seconds <= 3 ? 1.6F : 1.0F);
		}
	}

	private void clearCountdown(ServerPlayer player) {
		outsideSince = -1;
		player.connection.send(new ClientboundClearTitlesPacket(true));
	}

	private void endOfWave(ServerPlayer player, long time) {
		ItemStack prize = prizeFor(wave);
		prizes.add(prize);
		if (wave >= WAVES) {
			finish(true, Component.translatable("mcextended.event.defi.win", lootCount()));
			return;
		}
		pauseEnd = time + PAUSE_TICKS;
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
		broadcast(Component.translatable("mcextended.event.defi.wave_cleared", wave, prize.getHoverName(), PAUSE_TICKS / 20));
	}

	/** Clic droit sur la cloche posée au centre : on part avec le butin, mais seulement entre deux vagues. */
	public boolean tryCashOut(ServerPlayer player) {
		if (isFinished() || !player.getUUID().equals(playerId)) {
			return false;
		}
		if (pauseEnd < 0) {
			player.displayClientMessage(Component.translatable("mcextended.event.defi.cannot_stop"), true);
			return false;
		}
		finish(true, Component.translatable("mcextended.event.defi.cashed_out", wave, lootCount()));
		return true;
	}

	public boolean inPause() {
		return pauseEnd >= 0;
	}

	public int wave() {
		return wave;
	}

	/** L'équipement gagné en tenant les vagues. */
	public List<ItemStack> prizes() {
		return List.copyOf(prizes);
	}

	/** Tout ce que les monstres du défi ont lâché. */
	public List<ItemStack> mobLoot() {
		return List.copyOf(mobLoot);
	}

	/** Nombre total d'objets dans le butin. */
	public int lootCount() {
		return prizes.stream().mapToInt(ItemStack::getCount).sum() + mobLoot.stream().mapToInt(ItemStack::getCount).sum();
	}

	/** Vrai pendant le compte à rebours hors de la zone. */
	public boolean isOutside() {
		return outsideSince >= 0;
	}

	/** La zone où cliquer pour partir avec le butin, à l'endroit de la cloche. */
	public Entity bellButton() {
		return zone.button();
	}

	public Entity bellDisplay() {
		return zone.display();
	}

	public BlockPos center() {
		return center;
	}

	/** Pour les tests : fait apparaître la vague suivante sans attendre la fin de la pause. */
	public void skipPause() {
		if (pauseEnd >= 0) {
			pauseEnd = level.getGameTime();
		}
	}

	private double horizontalDistanceSqr(ServerPlayer player) {
		double dx = player.getX() - (center.getX() + 0.5);
		double dz = player.getZ() - (center.getZ() + 0.5);
		return dx * dx + dz * dz;
	}

	// ------------------------------------------------------------------
	// Les monstres ne se laissent pas bloquer
	// ------------------------------------------------------------------

	/**
	 * Un monstre qui ne se rapproche plus pendant 3 secondes alors qu'il est à moins de 24 blocs :
	 * si tu es au-dessus de lui, il monte sur un pilier de pierre ; sinon il casse le bloc tendre qui le gêne.
	 */
	private void helpStuckMobs(ServerPlayer player) {
		if (player.isCreative() || player.isSpectator()) {
			return;
		}
		for (Mob mob : mobs) {
			if (!mob.isAlive() || mob.getType() == EntityType.SILVERFISH) {
				continue;
			}
			double dist = mob.distanceTo(player);
			Double previous = lastDistance.put(mob, dist);
			if (dist > 24 || dist < 2.5 || previous == null || previous - dist > 0.4) {
				stuck.remove(mob);
				continue;
			}
			int count = stuck.merge(mob, 1, Integer::sum);
			if (count < STUCK_UPDATES) {
				continue;
			}
			stuck.remove(mob);
			double above = player.getY() - mob.getY();
			double horizontal = Math.sqrt(Math.pow(player.getX() - mob.getX(), 2) + Math.pow(player.getZ() - mob.getZ(), 2));
			if (above >= 2 && horizontal < 5 && mob.onGround()) {
				pillarUp(mob);
			} else {
				digToward(mob, player);
			}
		}
	}

	private void pillarUp(Mob mob) {
		BlockPos feet = mob.blockPosition();
		BlockPos headroom = feet.above(2);
		if (!level.getBlockState(feet).canBeReplaced() || level.getBlockState(headroom).blocksMotion()) {
			return;
		}
		mob.teleportTo(mob.getX(), feet.getY() + 1.0, mob.getZ());
		level.setBlockAndUpdate(feet, Blocks.COBBLESTONE.defaultBlockState());
		level.playSound(null, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, SoundEvents.STONE_PLACE, SoundSource.HOSTILE, 1.0F, 0.8F);
		pillars.add(feet);
	}

	private void digToward(Mob mob, ServerPlayer player) {
		Vec3 toPlayer = player.position().subtract(mob.position());
		Direction direction = Direction.getApproximateNearest(toPlayer.x, 0, toPlayer.z);
		BlockPos front = mob.blockPosition().relative(direction);
		// Les pieds, la tête, puis le bloc au-dessus de la tête (pour passer sous un plafond bas).
		for (BlockPos pos : new BlockPos[] {front.above(), front, mob.blockPosition().above(2)}) {
			if (canBreak(pos)) {
				level.destroyBlock(pos, true, mob);
				return;
			}
		}
	}

	private boolean canBreak(BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.isAir() || !state.blocksMotion() || state.hasBlockEntity()) {
			return false;
		}
		float hardness = state.getDestroySpeed(level, pos);
		return hardness >= 0 && hardness <= MAX_BREAKABLE_HARDNESS;
	}

	// ------------------------------------------------------------------
	// Butin
	// ------------------------------------------------------------------

	private static final Item[] IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.IRON_SWORD, Items.IRON_AXE};
	private static final Item[] DIAMOND = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD, Items.DIAMOND_AXE};
	private static final Item[] RUBY = {RubyContent.RUBY_HELMET, RubyContent.RUBY_CHESTPLATE, RubyContent.RUBY_LEGGINGS, RubyContent.RUBY_BOOTS, RubyContent.RUBY_SWORD, RubyContent.RUBY_AXE};
	private static final Item[] NETHERITE = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, Items.NETHERITE_SWORD, Items.NETHERITE_AXE};
	private static final Item[] ASTERITE = {MeteorContent.ASTERITE_HELMET, MeteorContent.ASTERITE_CHESTPLATE, MeteorContent.ASTERITE_LEGGINGS, MeteorContent.ASTERITE_BOOTS, MeteorContent.ASTERITE_SWORD, MeteorContent.ASTERITE_AXE};

	/** La pièce de la dernière vague : rubis (Overworld), netherite (Nether), astérite (End). */
	public static Item[] finalPrizes(ChallengeKind kind) {
		return switch (kind) {
			case OVERWORLD -> RUBY;
			case NETHER -> NETHERITE;
			case END -> ASTERITE;
		};
	}

	/** Ce que rapporte chaque vague, selon la cloche : le butin monte d'un matériau à chaque monde. */
	ItemStack prizeFor(int number) {
		return switch (kind) {
			case OVERWORLD -> switch (number) {
				case 1 -> enchanted(pick(IRON), 8 + random.nextInt(5));
				case 2 -> random.nextFloat() < 0.3F ? enchanted(Items.BOW, 20 + random.nextInt(11)) : enchanted(pick(IRON), 20 + random.nextInt(11));
				case 3 -> enchanted(pick(DIAMOND), 10 + random.nextInt(6));
				case 4 -> random.nextFloat() < 0.3F ? rubyTableBook() : enchanted(pick(DIAMOND), 25 + random.nextInt(6));
				default -> enchanted(pick(RUBY), 30);
			};
			case NETHER -> switch (number) {
				case 1 -> enchanted(pick(DIAMOND), 10 + random.nextInt(6));
				case 2 -> random.nextFloat() < 0.3F ? enchanted(Items.BOW, 30) : enchanted(pick(DIAMOND), 25 + random.nextInt(6));
				case 3 -> enchanted(pick(RUBY), 20 + random.nextInt(6));
				case 4 -> random.nextFloat() < 0.3F ? rubyTableBook() : enchanted(pick(RUBY), 30);
				default -> enchanted(pick(NETHERITE), 30);
			};
			case END -> switch (number) {
				case 1 -> enchanted(pick(RUBY), 20 + random.nextInt(6));
				case 2 -> random.nextFloat() < 0.3F ? rubyTableBook() : enchanted(pick(RUBY), 30);
				case 3 -> enchanted(pick(NETHERITE), 20 + random.nextInt(6));
				case 4 -> random.nextFloat() < 0.3F ? rubyTableBook() : enchanted(pick(NETHERITE), 30);
				default -> enchanted(pick(ASTERITE), 30);
			};
		};
	}

	private Item pick(Item[] items) {
		return items[random.nextInt(items.length)];
	}

	private ItemStack enchanted(Item item, int enchantLevel) {
		Optional<? extends HolderSet<Enchantment>> table = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.get(EnchantmentTags.IN_ENCHANTING_TABLE);
		return EnchantmentHelper.enchantItem(random, new ItemStack(item), enchantLevel, level.registryAccess(), table);
	}

	private ItemStack rubyTableBook() {
		Holder<Enchantment> enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getRandomElementOf(ModEnchantments.RUBY_TABLE, random).orElse(null);
		if (enchantment == null) {
			return enchanted(pick(DIAMOND), 30);
		}
		int max = enchantment.value().getMaxLevel();
		return EnchantmentHelper.createBook(new EnchantmentInstance(enchantment, 1 + random.nextInt(max)));
	}

	public static void register() {
		ChallengeZone.register();
	}

	/** Vrai pour un monstre de défi : il disparaît avec le défi, il ne doit donc rien voler à un joueur. */
	public static boolean isChallengeMob(Entity entity) {
		return ChallengeZone.isChallengeEntity(entity);
	}

	/** Un monstre appelé en renfort par un monstre du défi en fait partie aussi. */
	public static void joinChallenge(Entity summoner, Entity summoned) {
		ChallengeZone.join(summoner, summoned);
	}

	/** Un monstre lâche un objet en mourant : s'il est du défi, l'objet va dans le butin (renvoie vrai) au lieu de tomber. */
	public static boolean takeDrop(Entity entity, ItemStack stack) {
		if (stack.isEmpty() || !(entity instanceof Mob mob) || !mob.isDeadOrDying()) {
			return false;
		}
		ChallengeEvent challenge = ChallengeZone.challengeOf(mob);
		if (challenge == null || challenge.isFinished()) {
			return false;
		}
		challenge.addMobLoot(stack.copy());
		return true;
	}

	private void addMobLoot(ItemStack stack) {
		for (ItemStack existing : mobLoot) {
			if (ItemStack.isSameItemSameComponents(existing, stack)) {
				int moved = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
				existing.grow(moved);
				stack.shrink(moved);
				if (stack.isEmpty()) {
					return;
				}
			}
		}
		mobLoot.add(stack);
	}

	/** Victoire ou départ entre deux vagues : tout le butin gagné va dans l'inventaire (au sol s'il est plein). */
	@Override
	protected void reward(ServerPlayer player) {
		for (ItemStack stack : prizes) {
			player.getInventory().placeItemBackInInventory(stack.copy());
		}
		for (ItemStack stack : mobLoot) {
			player.getInventory().placeItemBackInInventory(stack.copy());
		}
	}

	// ------------------------------------------------------------------
	// Affichage et fin
	// ------------------------------------------------------------------

	@Override
	protected Component barTitle() {
		if (pauseEnd >= 0) {
			long seconds = Math.max(0, (pauseEnd - level.getGameTime()) / 20);
			return Component.translatable("mcextended.event.defi.bar_pause", wave + 1, WAVES, seconds, lootCount());
		}
		return Component.translatable("mcextended.event.defi.bar", wave, WAVES, aliveCount(), waveTotal, lootCount());
	}

	@Override
	protected float progress(long time) {
		if (pauseEnd >= 0) {
			return (float) Math.max(0, pauseEnd - time) / PAUSE_TICKS;
		}
		return waveTotal == 0 ? 0 : (float) aliveCount() / waveTotal;
	}

	@Override
	protected void onPlayerDeath(ServerPlayer player) {
		finish(false, Component.translatable("mcextended.event.defi.lost"));
	}

	@Override
	protected void cleanup() {
		if (zone == null) {
			return;
		}
		ServerPlayer player = player();
		if (player != null && outsideSince >= 0) {
			clearCountdown(player);
		}
		// Défi perdu (fuite, mort, arrêt du jeu…) : les monstres disparaissent. Gagné : les derniers redeviennent normaux.
		zone.close(!won());
		super.cleanup();
		// Les piliers des monstres disparaissent.
		for (BlockPos pos : pillars) {
			if (level.getBlockState(pos).is(Blocks.COBBLESTONE)) {
				level.removeBlock(pos, false);
			}
		}
		pillars.clear();
		returnBell(player);
	}

	/**
	 * La cloche s'use à chaque défi, gagné ou perdu, et se casse au bout de 2. Elle revient dans l'inventaire
	 * si on gagne ou si on part avec le butin ; sinon elle tombe au centre de la zone.
	 */
	private void returnBell(ServerPlayer player) {
		if (bell.isEmpty()) {
			return;
		}
		ItemStack worn = player != null && player.hasInfiniteMaterials() ? bell : ChallengeBell.wear(bell);
		bell = ItemStack.EMPTY;
		if (worn.isEmpty()) {
			Vec3 pos = zone.bellPos();
			level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
		} else if (won() && player != null && player.isAlive()) {
			player.getInventory().placeItemBackInInventory(worn);
		} else {
			zone.dropBell(worn);
		}
	}
}
