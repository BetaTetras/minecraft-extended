package com.mcextended.knight;

import com.mcextended.MinecraftExtended;
import com.mojang.math.Transformation;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Les lames spectrales qui flottent : celles du Chevalier déchu et celle de l'enchantement L'âme spectrale.
 * Ce sont des entités d'affichage (rien à frapper), déplacées à chaque tick par leur propriétaire.
 *
 * <p>Elles ne doivent pas survivre à un rechargement du monde : toute lame marquée qui réapparaît au
 * chargement d'un tronçon sans être suivie ici est supprimée.
 */
public final class SpectralBlades {
	public static final String TAG = "mcextended.spectral_blade";
	/** Les lames en vie (créées depuis le lancement du serveur). */
	private static final Set<UUID> LIVE = new HashSet<>();
	/** Le modèle d'objet de la lame (texture {@code item/spectral_blade.png}). */
	public static final net.minecraft.resources.Identifier MODEL = MinecraftExtended.id("spectral_blade");

	private SpectralBlades() {
	}

	static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Display.ItemDisplay && entity.getTags().contains(TAG) && !LIVE.contains(entity.getUUID())) {
				entity.discard();
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity.getTags().contains(TAG)) {
				LIVE.remove(entity.getUUID());
			}
		});
	}

	/** Une épée fantôme : une épée de fer avec le modèle de la lame spectrale (aucun lien avec le rubis). */
	public static ItemStack bladeStack() {
		ItemStack stack = new ItemStack(Items.IRON_SWORD);
		stack.set(DataComponents.ITEM_MODEL, MODEL);
		return stack;
	}

	/** Fait apparaître une lame à {@code pos}, pointe vers le bas. */
	public static Display.ItemDisplay spawn(ServerLevel level, Vec3 pos, float scale, int glowColor) {
		Display.ItemDisplay blade = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
		blade.setItemStack(bladeStack());
		blade.setItemTransform(ItemDisplayContext.FIXED);
		// Pointe du modèle (en haut à droite) tournée vers l'avant de l'entité : on l'oriente ensuite avec le lacet et le tangage.
		Quaternionf rotation = new Quaternionf().rotateX(Mth.HALF_PI).rotateZ(Mth.PI / 4.0F);
		blade.setTransformation(new Transformation(new Vector3f(), rotation, new Vector3f(scale, scale, scale), new Quaternionf()));
		blade.setBrightnessOverride(Brightness.FULL_BRIGHT);
		blade.setPosRotInterpolationDuration(2);
		blade.setViewRange(1.5F);
		if (glowColor != 0) {
			blade.setGlowingTag(true);
			blade.setGlowColorOverride(glowColor);
		}
		blade.addTag(TAG);
		blade.snapTo(pos.x, pos.y, pos.z, 0.0F, 90.0F);
		LIVE.add(blade.getUUID());
		level.addFreshEntity(blade);
		return blade;
	}

	/** Déplace la lame et la tourne pour que sa pointe regarde dans {@code direction}. */
	public static void move(Display.ItemDisplay blade, Vec3 pos, Vec3 direction) {
		double horizontal = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
		float yaw = (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90.0F;
		float pitch = (float) (-(Mth.atan2(direction.y, horizontal) * Mth.RAD_TO_DEG));
		blade.snapTo(pos.x, pos.y, pos.z, horizontal < 1.0E-4 ? blade.getYRot() : yaw, pitch);
	}

	public static void remove(Display.ItemDisplay blade) {
		if (blade != null) {
			LIVE.remove(blade.getUUID());
			blade.discard();
		}
	}
}
