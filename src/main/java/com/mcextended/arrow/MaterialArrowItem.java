package com.mcextended.arrow;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** L'objet flèche d'un matériau : tiré par l'arc, l'arbalète ou un distributeur. */
public class MaterialArrowItem extends ArrowItem {
	private final ArrowMaterial material;

	public MaterialArrowItem(ArrowMaterial material, Properties properties) {
		super(properties);
		this.material = material;
	}

	@Override
	public AbstractArrow createArrow(Level level, ItemStack arrow, LivingEntity shooter, @Nullable ItemStack weapon) {
		return new MaterialArrow(material, level, shooter, arrow.copyWithCount(1), weapon);
	}

	@Override
	public Projectile asProjectile(Level level, Position position, ItemStack arrow, Direction direction) {
		MaterialArrow projectile = new MaterialArrow(material, level, position.x(), position.y(), position.z(), arrow.copyWithCount(1), null);
		projectile.pickup = AbstractArrow.Pickup.ALLOWED;
		return projectile;
	}
}
