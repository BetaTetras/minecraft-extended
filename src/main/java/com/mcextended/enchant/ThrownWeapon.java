package com.mcextended.enchant;

import com.mcextended.MinecraftExtended;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Une arme lancée avec l'enchantement Lancée. Comme un trident : elle se plante, seul son lanceur peut la
 * ramasser, et au niveau III elle revient toute seule. Elle n'est jamais perdue : pas de disparition avec
 * le temps, et dans le vide ou la lave elle retourne directement dans l'inventaire du lanceur.
 */
public class ThrownWeapon extends AbstractArrow implements ItemSupplier {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("arme_lancee"));
	public static final EntityType<ThrownWeapon> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<ThrownWeapon>of(ThrownWeapon::new, MobCategory.MISC)
					.noLootTable()
					.sized(0.5F, 0.5F)
					.eyeHeight(0.13F)
					.clientTrackingRange(4)
					.updateInterval(20)
					.build(KEY));

	/** L'arme, envoyée au client pour la dessiner. */
	private static final EntityDataAccessor<ItemStack> DATA_ITEM = SynchedEntityData.defineId(ThrownWeapon.class, EntityDataSerializers.ITEM_STACK);
	/** Vitesse du retour au niveau III (Loyauté III). */
	private static final int RETURN_SPEED = 3;

	/** Dégâts d'un coup normal avec l'arme, calculés au lancer. */
	private float damage;
	private boolean dealtDamage;
	private int returnSoundTicks;

	/** Charge la classe au démarrage pour enregistrer l'entité. */
	static void init() {
	}

	public ThrownWeapon(EntityType<? extends ThrownWeapon> type, Level level) {
		super(type, level);
	}

	public ThrownWeapon(Level level, LivingEntity owner, ItemStack weapon, float damage) {
		super(TYPE, owner, level, weapon, null);
		this.damage = damage;
		this.entityData.set(DATA_ITEM, weapon.copy());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ITEM, ItemStack.EMPTY);
	}

	/** Niveau de Lancée de l'arme. */
	public int throwingLevel() {
		return ModEnchantments.level(this.getPickupItemStackOrigin(), ModEnchantments.THROWING);
	}

	@Override
	public ItemStack getItem() {
		return this.entityData.get(DATA_ITEM);
	}

	/** Dès le niveau II, les enchantements de l'arme s'appliquent : on la donne comme « arme du tir ». */
	@Override
	public @Nullable ItemStack getWeaponItem() {
		return this.throwingLevel() >= 2 ? this.getPickupItemStackOrigin() : null;
	}

	@Override
	public void tick() {
		if (this.inGroundTime > 4) {
			this.dealtDamage = true;
		}
		if (!this.level().isClientSide() && this.isInLava()) {
			// Jamais perdue dans la lave.
			this.giveBack();
			return;
		}
		Entity owner = this.getOwner();
		if (this.throwingLevel() >= 3 && (this.dealtDamage || this.isNoPhysics()) && this.canReturnTo(owner)) {
			// Retour comme un trident avec Loyauté III.
			this.setNoPhysics(true);
			Vec3 toOwner = owner.getEyePosition().subtract(this.position());
			this.setPosRaw(this.getX(), this.getY() + toOwner.y * 0.015 * RETURN_SPEED, this.getZ());
			this.setDeltaMovement(this.getDeltaMovement().scale(0.95).add(toOwner.normalize().scale(0.05 * RETURN_SPEED)));
			if (this.returnSoundTicks++ == 0) {
				this.playSound(SoundEvents.TRIDENT_RETURN, 10.0F, 1.0F);
			}
		} else if (this.isNoPhysics() && this.throwingLevel() >= 3) {
			// Le lanceur est mort ou parti pendant le retour : l'arme retombe et attend.
			this.setNoPhysics(false);
		}
		super.tick();
	}

	private boolean canReturnTo(@Nullable Entity owner) {
		return owner instanceof Player player && player.isAlive() && !player.isSpectator() && player.level() == this.level();
	}

	/** Rend l'arme au lanceur (inventaire, ou à ses pieds s'il est plein). Sans lanceur : au point d'apparition. */
	public void giveBack() {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		ItemStack weapon = this.getPickupItem();
		if (this.pickup == Pickup.ALLOWED) {
			if (this.getOwner() instanceof ServerPlayer player && player.isAlive()) {
				if (!player.getInventory().add(weapon)) {
					player.drop(weapon, false);
				}
				player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP,
						player.getSoundSource(), 0.2F, 1.0F);
			} else {
				BlockPos spawn = level.getRespawnData().pos();
				ItemEntity item = new ItemEntity(level, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, weapon);
				item.setUnlimitedLifetime();
				level.addFreshEntity(item);
			}
		}
		this.discard();
	}

	@Override
	protected void onBelowWorld() {
		this.giveBack();
	}

	/** Une arme lancée ne disparaît jamais avec le temps. */
	@Override
	protected void tickDespawn() {
	}

	@Override
	protected @Nullable EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
		return this.dealtDamage ? null : super.findHitEntity(from, to);
	}

	@Override
	protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to) {
		EntityHitResult hit = this.findHitEntity(from, to);
		return hit != null ? List.of(hit) : List.of();
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		Entity target = hit.getEntity();
		Entity owner = this.getOwner();
		DamageSource source = this.damageSources().trident(this, owner == null ? this : owner);
		float amount = this.damage;
		ItemStack weapon = this.getWeaponItem();
		if (weapon != null && this.level() instanceof ServerLevel level) {
			// Tranchant, Châtiment… (niveau II et plus).
			amount = EnchantmentHelper.modifyDamage(level, weapon, target, source, amount);
		}
		this.dealtDamage = true;
		if (target.hurtOrSimulate(source, amount) && target instanceof LivingEntity living) {
			if (weapon != null && this.level() instanceof ServerLevel level && owner instanceof LivingEntity attacker) {
				// Aura de feu, Aura de glace, Venin… : ces effets demandent un coup « direct », comme au corps à corps.
				DamageSource melee = attacker instanceof Player player ? this.damageSources().playerAttack(player)
						: this.damageSources().mobAttack(attacker);
				EnchantmentHelper.doPostAttackEffectsWithItemSource(level, living, melee, weapon);
			}
			this.doKnockback(living, source);
			this.doPostHurtEffects(living);
		}
		this.deflect(ProjectileDeflection.REVERSE, target, this.owner, false);
		this.setDeltaMovement(this.getDeltaMovement().multiply(0.02, 0.2, 0.02));
		this.playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.0F);
	}

	/** Comme le trident : seul le lanceur ramasse l'arme (n'importe qui si elle n'a plus de lanceur). */
	@Override
	public void playerTouch(Player player) {
		if (this.ownedBy(player) || this.getOwner() == null) {
			super.playerTouch(player);
		}
	}

	@Override
	protected boolean tryPickup(Player player) {
		return super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem());
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.IRON_SWORD);
	}

	@Override
	protected SoundEvent getDefaultHitGroundSoundEvent() {
		return SoundEvents.TRIDENT_HIT_GROUND;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putFloat("ThrowDamage", this.damage);
		output.putBoolean("DealtDamage", this.dealtDamage);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.damage = input.getFloatOr("ThrowDamage", 1.0F);
		this.dealtDamage = input.getBooleanOr("DealtDamage", false);
		this.entityData.set(DATA_ITEM, this.getPickupItemStackOrigin().copy());
	}

	@Override
	protected float getWaterInertia() {
		return 0.99F;
	}

	@Override
	public boolean shouldRender(double x, double y, double z) {
		return true;
	}
}
