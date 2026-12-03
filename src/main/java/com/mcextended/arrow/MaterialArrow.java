package com.mcextended.arrow;

import com.mcextended.enchant.Parry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

/** Une flèche en matériau : mêmes règles qu'une flèche normale, plus l'effet de son matériau. */
public class MaterialArrow extends AbstractArrow {
	/** Flèche en cuivre : chance de foudre pendant un orage. */
	public static final float LIGHTNING_CHANCE = 0.5F;
	/** Flèche en astérite : durée de l'étourdissement, en ticks (moitié moins pour un boss). */
	public static final int STUN_TICKS = 30;
	/** Flèche en diamant : part de l'armure ignorée. */
	public static final double ARMOR_IGNORED = 0.5;
	/** Flèche en netherite : durée du feu sur la cible, en secondes. */
	public static final float FIRE_SECONDS = 5.0F;

	/** Poussière bleu-violet de la traînée de l'astérite. */
	private static final DustParticleOptions STAR_DUST = new DustParticleOptions(0xA49EE6, 1.0F);

	private final ArrowMaterial material;
	/** Copie des dégâts de base (le champ de la classe mère n'a pas de lecture publique). */
	private double baseDamage;

	public MaterialArrow(EntityType<? extends MaterialArrow> type, Level level, ArrowMaterial material) {
		super(type, level);
		this.material = material;
		this.setBaseDamage(material.baseDamage());
	}

	public MaterialArrow(ArrowMaterial material, Level level, LivingEntity shooter, ItemStack arrow, @Nullable ItemStack weapon) {
		super(ArrowContent.entityType(material), shooter, level, arrow, weapon);
		this.material = material;
		this.setBaseDamage(material.baseDamage());
	}

	public MaterialArrow(ArrowMaterial material, Level level, double x, double y, double z, ItemStack arrow, @Nullable ItemStack weapon) {
		super(ArrowContent.entityType(material), x, y, z, level, arrow, weapon);
		this.material = material;
		this.setBaseDamage(material.baseDamage());
	}

	@Override
	public void setBaseDamage(double damage) {
		super.setBaseDamage(damage);
		this.baseDamage = damage;
	}

	public ArrowMaterial material() {
		return material;
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		// Appelé par le constructeur de la classe mère, avant que « material » soit rempli : on passe par le type.
		return new ItemStack(ArrowContent.arrow(ArrowContent.materialOf(this.getType())));
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() && !this.isInGround()) {
			trail();
		}
	}

	/** Traînée en vol : flammes et fumée pour la netherite, poussière d'étoile bleu-violet pour l'astérite. */
	private void trail() {
		Level level = this.level();
		double x = this.getX(), y = this.getY(), z = this.getZ();
		if (material == ArrowMaterial.NETHERITE) {
			level.addParticle(ParticleTypes.FLAME, x, y, z, 0.0, 0.01, 0.0);
			level.addParticle(ParticleTypes.SMALL_FLAME, x - this.getDeltaMovement().x * 0.5, y - this.getDeltaMovement().y * 0.5,
					z - this.getDeltaMovement().z * 0.5, 0.0, 0.0, 0.0);
			if (this.random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.02, 0.0);
			}
		} else if (material == ArrowMaterial.ASTERITE) {
			level.addParticle(STAR_DUST, x, y, z, 0.0, 0.0, 0.0);
			level.addParticle(STAR_DUST, x - this.getDeltaMovement().x * 0.5, y - this.getDeltaMovement().y * 0.5,
					z - this.getDeltaMovement().z * 0.5, 0.0, 0.0, 0.0);
			if (this.random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0, 0.0, 0.0);
			}
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		Entity target = hit.getEntity();
		double base = this.baseDamage;
		if (target instanceof LivingEntity living) {
			if (material == ArrowMaterial.IRON && living.isBlocking()) {
				// Le bouclier est baissé juste avant l'impact : la flèche passe.
				living.stopUsingItem();
			} else if (material == ArrowMaterial.DIAMOND) {
				this.setBaseDamage(base * armorPiercingFactor(living));
			}
		}
		super.onHitEntity(hit);
		this.setBaseDamage(base);
		if (material == ArrowMaterial.RUBY && !this.isRemoved()) {
			shatter();
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (material == ArrowMaterial.RUBY) {
			shatter();
		}
	}

	@Override
	protected void doPostHurtEffects(LivingEntity target) {
		super.doPostHurtEffects(target);
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		switch (material) {
			case COPPER -> {
				if (level.isThundering() && level.canSeeSky(target.blockPosition()) && this.random.nextFloat() < LIGHTNING_CHANCE) {
					LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
					if (bolt != null) {
						bolt.snapTo(target.getX(), target.getY(), target.getZ());
						if (this.getOwner() instanceof ServerPlayer player) {
							bolt.setCause(player);
						}
						level.addFreshEntity(bolt);
					}
				}
			}
			case GOLD -> {
				if (!target.isAlive() && !(target instanceof Player)) {
					ExperienceOrb.award(level, target.position(), target.getExperienceReward(level, this.getOwner()));
				}
			}
			case NETHERITE -> target.igniteForSeconds(FIRE_SECONDS);
			case ASTERITE -> {
				if (target.isAlive()) {
					Parry.stunFor(target, STUN_TICKS);
				}
			}
			default -> {
			}
		}
	}

	/**
	 * Multiplie les dégâts pour compenser environ la moitié de ce que l'armure aurait retenu. Approximation
	 * de la formule vanilla : chaque point d'armure retient environ 4 % des dégâts (au plus 80 %).
	 */
	private static double armorPiercingFactor(LivingEntity target) {
		double reduction = Math.min(20.0, target.getArmorValue()) * 0.04;
		return (1.0 - reduction * (1.0 - ARMOR_IGNORED)) / (1.0 - reduction);
	}

	/** La flèche en rubis se brise : éclats et son de verre, rien à ramasser. */
	private void shatter() {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ArrowContent.arrow(ArrowMaterial.RUBY))),
					this.getX(), this.getY(), this.getZ(), 8, 0.1, 0.1, 0.1, 0.05);
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 0.6F, 1.6F);
		}
		this.discard();
	}
}
