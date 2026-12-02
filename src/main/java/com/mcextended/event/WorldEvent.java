package com.mcextended.event;

import com.mcextended.elite.EliteRank;
import com.mcextended.elite.EliteRewards;
import com.mcextended.elite.EliteThreat;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;

/**
 * Un événement en cours, lié à un joueur. Chaque événement concret décrit comment il démarre,
 * ce qu'il fait à chaque seconde, et quand il est gagné ou perdu.
 */
public abstract class WorldEvent {
	protected ServerLevel level;
	protected UUID playerId;
	protected EliteThreat.Result threat;
	protected RandomSource random;
	protected long startTime;
	protected final List<Mob> mobs = new ArrayList<>();
	protected ServerBossEvent bar;
	/** Lancé par commande : certaines conditions (lit, Nether, heure…) sont contournées. */
	protected boolean forced;
	private boolean finished;
	private boolean won;

	/** Identifiant (commandes, textes de traduction). */
	public abstract String id();

	public abstract EventTier tier();

	/** Durée maximale en ticks (20 ticks = 1 seconde). */
	protected int duration() {
		return 20 * 60 * 6;
	}

	/** Si vrai, l'événement touche toute la dimension (lune de sang, éclipse). */
	public boolean levelWide() {
		return false;
	}

	/**
	 * Si faux, l'événement n'empêche pas les autres de se lancer sur le même joueur
	 * (pluie de météorites : ce n'est pas un combat).
	 */
	public boolean exclusive() {
		return true;
	}

	/** Prépare l'événement (apparitions, blocs…). Renvoie faux si c'est impossible ici. */
	protected abstract boolean start(ServerPlayer player);

	/** Appelé toutes les 10 ticks (1/2 seconde). */
	protected abstract void tick(ServerPlayer player, long time);

	/** Progression affichée dans la boss bar (1 = plein). */
	protected float progress(long time) {
		return 1.0F - (float) (time - startTime) / duration();
	}

	protected Component barTitle() {
		return Component.translatable("mcextended.event." + id());
	}

	protected BossEvent.BossBarOverlay barOverlay() {
		return BossEvent.BossBarOverlay.PROGRESS;
	}

	/** Certains événements restent cachés au début. */
	protected boolean barVisible() {
		return true;
	}

	protected void onMobDeath(Mob mob, DamageSource source) {
	}

	/** Par défaut, si le joueur visé meurt, l'événement est perdu. */
	protected void onPlayerDeath(ServerPlayer player) {
		finish(false, Component.translatable("mcextended.event.player_died"));
	}

	/** Récompense par défaut : le butin d'élite d'un rang au-dessus de la menace, plusieurs fois. */
	protected void reward(ServerPlayer player) {
		EliteRank rank = EventSpawns.shift(EventSpawns.atLeast(EventSpawns.maxRank(threat.total()), EliteRank.FER), tier().rewardBonus());
		int rolls = 2 + tier().rewardBonus();
		for (int i = 0; i < rolls; i++) {
			EliteRewards.dropAt(level, player, random, rank);
		}
	}

	/** Nettoyage à la fin (blocs posés, mobs restants…). Par défaut : les mobs redeviennent normaux. */
	protected void cleanup() {
		for (Mob mob : mobs) {
			EventSpawns.release(mob);
		}
	}

	// ------------------------------------------------------------------
	// Fonctionnement commun
	// ------------------------------------------------------------------

	final boolean begin(ServerLevel level, ServerPlayer player, boolean forced) {
		this.forced = forced;
		this.level = level;
		this.playerId = player.getUUID();
		this.random = level.getRandom();
		this.startTime = level.getGameTime();
		this.threat = EliteThreat.compute(level, player.blockPosition(), level.getCurrentDifficultyAt(player.blockPosition()));
		if (!start(player)) {
			cleanup();
			return false;
		}
		bar = new ServerBossEvent(barTitle(), tier().color(), barOverlay());
		updateBar(player, level.getGameTime());
		return true;
	}

	final void update(long time) {
		ServerPlayer player = player();
		if (player == null || player.level() != level) {
			finish(false, null);
			return;
		}
		mobs.removeIf(mob -> mob.isRemoved() && !mob.isDeadOrDying());
		if (time - startTime >= duration()) {
			onTimeout(player);
			if (finished) {
				return;
			}
		}
		tick(player, time);
		if (!finished) {
			updateBar(player, time);
		}
	}

	/** Par défaut, à la fin du temps imparti, l'événement s'arrête sans victoire. */
	protected void onTimeout(ServerPlayer player) {
		finish(false, Component.translatable("mcextended.event." + id() + ".timeout"));
	}

	private void updateBar(ServerPlayer target, long time) {
		if (!barVisible()) {
			bar.removeAllPlayers();
			return;
		}
		bar.setName(barTitle());
		bar.setProgress(Math.max(0.0F, Math.min(1.0F, progress(time))));
		for (ServerPlayer player : level.players()) {
			boolean show = levelWide() || player == target || player.distanceToSqr(target) < 64 * 64;
			if (show && !bar.getPlayers().contains(player)) {
				bar.addPlayer(player);
			} else if (!show && bar.getPlayers().contains(player)) {
				bar.removePlayer(player);
			}
		}
	}

	/** Termine l'événement : récompense si gagné, message aux joueurs concernés, nettoyage. */
	protected final void finish(boolean won, Component message) {
		if (finished) {
			return;
		}
		finished = true;
		this.won = won;
		ServerPlayer player = player();
		if (won && player != null && player.isAlive()) {
			reward(player);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
		if (message != null) {
			broadcast(message.copy().withStyle(won ? ChatFormatting.GOLD : ChatFormatting.GRAY));
		}
		if (bar != null) {
			bar.removeAllPlayers();
		}
		cleanup();
	}

	public final boolean isFinished() {
		return finished;
	}

	/** Vrai si l'événement s'est terminé par une victoire. */
	public final boolean won() {
		return won;
	}

	/** Les mobs apparus pour cet événement. */
	public final List<Mob> eventMobs() {
		return List.copyOf(mobs);
	}

	public final boolean owns(Mob mob) {
		return mobs.contains(mob);
	}

	public final UUID playerId() {
		return playerId;
	}

	public final ServerLevel level() {
		return level;
	}

	protected final ServerPlayer player() {
		return level.getServer().getPlayerList().getPlayer(playerId);
	}

	/** Message aux joueurs concernés (toute la dimension, ou ceux proches du joueur visé). */
	protected final void broadcast(Component message) {
		ServerPlayer target = player();
		for (ServerPlayer player : level.players()) {
			if (levelWide() || player == target || (target != null && player.distanceToSqr(target) < 96 * 96)) {
				player.sendSystemMessage(message);
			}
		}
	}

	protected final int aliveCount() {
		int alive = 0;
		for (Mob mob : mobs) {
			if (mob.isAlive()) {
				alive++;
			}
		}
		return alive;
	}

	/** Les mobs de l'événement qui ont perdu leur cible la retrouvent. */
	protected final void retarget(ServerPlayer player, double range) {
		for (Mob mob : mobs) {
			if (mob.isAlive() && mob.getTarget() == null && mob.distanceToSqr(player) < range * range && !player.isCreative() && !player.isSpectator()) {
				mob.setTarget(player);
			}
		}
	}
}
