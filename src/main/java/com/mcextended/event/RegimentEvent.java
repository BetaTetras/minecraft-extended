package com.mcextended.event;

import com.mcextended.elite.EliteRank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Régiment de squelettes : des squelettes en formation (lignes face au joueur), et derrière eux un
 * porte-étendard élite qui rend ses soldats plus résistants et plus rapides tant qu'il vit.
 */
public class RegimentEvent extends WorldEvent {
	private static final int PER_ROW = 6;
	private Mob bearer;
	private int total;

	@Override
	public String id() {
		return "regiment";
	}

	@Override
	public EventTier tier() {
		return EventTier.COMMUN;
	}

	@Override
	protected boolean start(ServerPlayer player) {
		double menace = threat.total();
		BlockPos center = EventSpawns.findStandingPos(level, player.blockPosition(), 24, 32, random, 30);
		if (center == null) {
			return false;
		}
		Vec3 toPlayer = player.position().subtract(Vec3.atCenterOf(center)).multiply(1, 0, 1).normalize();
		Vec3 side = new Vec3(-toPlayer.z, 0, toPlayer.x);
		int count = Math.min(16, 6 + (int) (menace / 8));
		EliteRank bearerRank = EventSpawns.atLeast(EventSpawns.maxRank(menace + 15), EliteRank.FER);
		EliteRank soldierCap = EventSpawns.shift(bearerRank, -1);
		int eliteCount = 1 + (int) (menace / 25);

		for (int i = 0; i < count; i++) {
			int row = i / PER_ROW;
			int col = i % PER_ROW;
			int inRow = Math.min(PER_ROW, count - row * PER_ROW);
			double lateral = (col - (inRow - 1) / 2.0) * 2.0;
			Vec3 slot = Vec3.atCenterOf(center).add(side.scale(lateral)).subtract(toPlayer.scale(row * 2.5));
			BlockPos pos = EventSpawns.findGround(level, BlockPos.containing(slot), 6);
			Mob soldier = EventSpawns.spawn(level, pickType(menace), pos != null ? pos : center, player, EntitySpawnReason.TRIGGERED);
			if (soldier != null) {
				soldier.setYRot((float) Math.toDegrees(Math.atan2(-toPlayer.x, toPlayer.z)));
				mobs.add(soldier);
			}
		}
		if (mobs.isEmpty()) {
			return false;
		}
		for (int i = 0; i < Math.min(eliteCount, mobs.size()); i++) {
			EventSpawns.makeElite(mobs.get(random.nextInt(mobs.size())), EventSpawns.rollCapped(threat, random, soldierCap));
		}

		// Le porte-étendard, derrière la dernière ligne.
		int rows = (count + PER_ROW - 1) / PER_ROW;
		BlockPos back = EventSpawns.findGround(level, BlockPos.containing(Vec3.atCenterOf(center).subtract(toPlayer.scale(rows * 2.5 + 2))), 6);
		bearer = EventSpawns.spawn(level, EntityType.SKELETON, back != null ? back : center, player, EntitySpawnReason.TRIGGERED);
		if (bearer != null) {
			EventSpawns.makeElite(bearer, bearerRank);
			bearer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.BLACK_BANNER));
			bearer.setDropChance(EquipmentSlot.HEAD, 0.0F);
			mobs.add(bearer);
		}
		total = mobs.size();

		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN, SoundSource.HOSTILE, 1.5F, 1.2F);
		broadcast(Component.translatable("mcextended.event.regiment.start", total,
				EventSpawns.direction(player.position(), Vec3.atCenterOf(center))));
		return true;
	}

	private EntityType<? extends AbstractSkeleton> pickType(double menace) {
		float roll = random.nextFloat();
		if (menace >= 50 && roll < 0.20F) {
			return EntityType.BOGGED;
		}
		if (menace >= 25 && roll < 0.45F) {
			return EntityType.STRAY;
		}
		return EntityType.SKELETON;
	}

	@Override
	protected void tick(ServerPlayer player, long time) {
		if (time % 20 == 0) {
			retarget(player, 96);
			// L'étendard galvanise les soldats proches.
			if (bearer != null && bearer.isAlive()) {
				for (Mob soldier : mobs) {
					if (soldier != bearer && soldier.isAlive() && soldier.distanceToSqr(bearer) < 20 * 20) {
						soldier.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 0, true, true));
						soldier.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, 0, true, true));
					}
				}
			}
		}
		if (aliveCount() == 0) {
			finish(true, Component.translatable("mcextended.event.regiment.win"));
		}
	}

	@Override
	protected float progress(long time) {
		return total == 0 ? 0 : (float) aliveCount() / total;
	}

	@Override
	protected Component barTitle() {
		return Component.translatable("mcextended.event.regiment.bar", aliveCount(), total);
	}

	@Override
	protected void onMobDeath(Mob mob, DamageSource source) {
		if (mob == bearer) {
			broadcast(Component.translatable("mcextended.event.regiment.bearer_slain"));
		}
	}

	public Mob bearer() {
		return bearer;
	}

	/** En plus du butin : des flèches à effet et un arc enchanté. */
	@Override
	protected void reward(ServerPlayer player) {
		super.reward(player);
		Holder<Potion>[] potions = new Holder[] {Potions.POISON, Potions.SLOWNESS, Potions.WEAKNESS, Potions.HARMING};
		ItemStack arrows = PotionContents.createItemStack(Items.TIPPED_ARROW, potions[random.nextInt(potions.length)]);
		arrows.setCount(16);
		player.spawnAtLocation(level, arrows);
		ItemStack bow = new ItemStack(Items.BOW);
		var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		bow.enchant(enchantments.getOrThrow(Enchantments.POWER), Math.min(5, 2 + (int) (threat.total() / 25)));
		player.spawnAtLocation(level, bow);
	}
}
