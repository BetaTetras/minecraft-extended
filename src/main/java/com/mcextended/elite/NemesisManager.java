package com.mcextended.elite;

import com.mcextended.MinecraftExtended;
import com.mcextended.event.ChallengeEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Les ennemis jurés : quand un monstre tue un joueur, il devient son ennemi juré.
 * <ul>
 *   <li>il ramasse tout l'équipement du joueur (et porte son armure et son arme s'il le peut) ;</li>
 *   <li>il monte d'un rang, a une boss bar violette et ne disparaît plus ;</li>
 *   <li>quand il revoit sa victime, il la nargue ;</li>
 *   <li>le tuer rend tout le butin, plus un trophée.</li>
 * </ul>
 */
public final class NemesisManager {
	public static final String TAG_NEMESIS = "mcextended.nemesis";
	private static final String TAG_VICTIM = "mcextended.nemesis.victim:";
	private static final String TAG_ARMED = "mcextended.nemesis.armed";
	private static final int TAUNT_COOLDOWN = 20 * 60;
	private static final int TAUNT_LINES = 4;

	/** Le butin volé, sauvegardé avec le mob. */
	public static final AttachmentType<List<ItemStack>> HOARD =
			AttachmentRegistry.createPersistent(MinecraftExtended.id("hoard"), ItemStack.CODEC.listOf());

	private static final Map<UUID, Long> NEXT_TAUNT = new HashMap<>();

	private NemesisManager() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register(NemesisManager::afterDeath);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> NEXT_TAUNT.clear());
	}

	// ------------------------------------------------------------------
	// Infos
	// ------------------------------------------------------------------

	public static boolean isNemesis(Entity entity) {
		return entity.getTags().contains(TAG_NEMESIS);
	}

	public static boolean hasKilled(Entity nemesis, Player player) {
		return nemesis.getTags().contains(TAG_VICTIM + player.getStringUUID());
	}

	public static List<ItemStack> getHoard(Mob mob) {
		return mob.getAttachedOrElse(HOARD, List.of());
	}

	// ------------------------------------------------------------------
	// Un monstre tue un joueur
	// ------------------------------------------------------------------

	private static void afterDeath(LivingEntity entity, DamageSource source) {
		if (entity instanceof ServerPlayer player) {
			onPlayerKilled(player, source);
		} else if (entity instanceof Mob mob && isNemesis(mob)) {
			onNemesisKilled(mob, source);
		}
	}

	private static void onPlayerKilled(ServerPlayer player, DamageSource source) {
		if (!(source.getEntity() instanceof Mob killer) || killer instanceof Creeper
				// Un monstre de défi disparaît quand on meurt : il ne doit pas emporter l'inventaire du joueur.
				|| ChallengeEvent.isChallengeMob(killer)
				|| !killer.isAlive() || !EliteManager.canBecomeElite(killer)
				|| !(killer.level() instanceof ServerLevel level)) {
			return;
		}
		RandomSource random = killer.getRandom();

		// Le joueur vient de lâcher son inventaire (ce tick-ci) : le monstre ramasse tout.
		List<ItemStack> loot = new ArrayList<>();
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0),
				item -> item.isAlive() && item.getAge() == 0)) {
			loot.add(item.getItem().copy());
			item.discard();
		}

		if (!EliteManager.isElite(killer)) {
			EliteManager.makeElite(killer, EliteRank.CHARBON, random);
		}
		if (!isNemesis(killer)) {
			killer.addTag(TAG_NEMESIS);
			killer.setPersistenceRequired();
			// Il garde le butin d'un joueur : on évite qu'il brûle bêtement au soleil.
			killer.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		}
		killer.addTag(TAG_VICTIM + player.getStringUUID());

		if (!EliteManager.promote(killer)) {
			killer.setHealth(killer.getMaxHealth());
		}
		equipAndHoard(killer, loot);
		EliteManager.refreshName(killer);
		killer.setTarget(null);

		level.playSound(null, killer.getX(), killer.getY(), killer.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.5F, 0.7F);
		level.sendParticles(ParticleTypes.SOUL, killer.getX(), killer.getY() + 1.0, killer.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
		String key = loot.isEmpty() ? "mcextended.nemesis.born" : "mcextended.nemesis.born_with_loot";
		level.getServer().getPlayerList().broadcastSystemMessage(
				Component.translatable(key, player.getDisplayName(), killer.getDisplayName()).withStyle(ChatFormatting.RED), false);
	}

	/** Porte l'armure et l'arme volées quand c'est possible, le reste va dans son butin. */
	private static void equipAndHoard(Mob mob, List<ItemStack> loot) {
		if (EliteManager.wearsVisibleArmor(mob)) {
			for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				if (!mob.getItemBySlot(slot).isEmpty()) {
					continue;
				}
				Iterator<ItemStack> it = loot.iterator();
				while (it.hasNext()) {
					ItemStack stack = it.next();
					if (mob.getEquipmentSlotForItem(stack) == slot) {
						mob.setItemSlot(slot, stack);
						mob.setGuaranteedDrop(slot);
						it.remove();
						break;
					}
				}
			}
			if (!mob.getTags().contains(TAG_ARMED)) {
				ItemStack weapon = takeWeapon(mob, loot);
				if (weapon != null) {
					mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
					mob.setGuaranteedDrop(EquipmentSlot.MAINHAND);
					mob.addTag(TAG_ARMED);
				}
			}
		}
		if (!loot.isEmpty()) {
			List<ItemStack> hoard = new ArrayList<>(getHoard(mob));
			hoard.addAll(loot);
			mob.setAttached(HOARD, List.copyOf(hoard));
		}
	}

	private static ItemStack takeWeapon(Mob mob, List<ItemStack> loot) {
		Iterator<ItemStack> it = loot.iterator();
		while (it.hasNext()) {
			ItemStack stack = it.next();
			boolean fits = mob instanceof AbstractSkeleton
					? stack.is(Items.BOW)
					: mob instanceof Zombie && (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES));
			if (fits) {
				it.remove();
				return stack;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------
	// Un ennemi juré meurt
	// ------------------------------------------------------------------

	private static void onNemesisKilled(Mob mob, DamageSource source) {
		if (!(mob.level() instanceof ServerLevel level)) {
			return;
		}
		for (ItemStack stack : getHoard(mob)) {
			mob.spawnAtLocation(level, stack.copy());
		}
		mob.removeAttached(HOARD);

		if (source.getEntity() instanceof Player killer) {
			ItemStack trophy = trophyFor(mob);
			trophy.set(DataComponents.CUSTOM_NAME, Component.translatable("mcextended.nemesis.trophy", mob.getDisplayName())
					.withStyle(style -> style.withColor(ChatFormatting.GOLD).withItalic(false)));
			trophy.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			mob.spawnAtLocation(level, trophy);

			String key = hasKilled(mob, killer) ? "mcextended.nemesis.revenge" : "mcextended.nemesis.slain";
			level.getServer().getPlayerList().broadcastSystemMessage(
					Component.translatable(key, killer.getDisplayName(), mob.getDisplayName()).withStyle(ChatFormatting.GOLD), false);
			level.playSound(null, killer.getX(), killer.getY(), killer.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
		NEXT_TAUNT.remove(mob.getUUID());
	}

	private static ItemStack trophyFor(Mob mob) {
		if (mob instanceof ZombifiedPiglin || mob instanceof AbstractPiglin) {
			return new ItemStack(Items.PIGLIN_HEAD);
		}
		if (mob instanceof Zombie) {
			return new ItemStack(Items.ZOMBIE_HEAD);
		}
		if (mob instanceof WitherSkeleton) {
			return new ItemStack(Items.WITHER_SKELETON_SKULL);
		}
		if (mob instanceof AbstractSkeleton) {
			return new ItemStack(Items.SKELETON_SKULL);
		}
		if (mob instanceof Creeper) {
			return new ItemStack(Items.CREEPER_HEAD);
		}
		return new ItemStack(Items.NAME_TAG);
	}

	// ------------------------------------------------------------------
	// Il te reconnaît
	// ------------------------------------------------------------------

	/** Appelé régulièrement pour chaque ennemi juré : s'il revoit une de ses victimes, il la nargue. */
	public static void tickTaunt(ServerLevel level, Mob mob, long time) {
		if (!(mob.getTarget() instanceof ServerPlayer target) || !hasKilled(mob, target)) {
			return;
		}
		if (time < NEXT_TAUNT.getOrDefault(mob.getUUID(), 0L)) {
			return;
		}
		NEXT_TAUNT.put(mob.getUUID(), time + TAUNT_COOLDOWN);
		Component line = Component.literal("<").append(mob.getDisplayName()).append("> ")
				.append(Component.translatable("mcextended.nemesis.taunt." + mob.getRandom().nextInt(TAUNT_LINES), target.getDisplayName())
						.withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(mob) < 48 * 48) {
				player.sendSystemMessage(line);
			}
		}
		level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.8F, 1.1F);
	}
}
