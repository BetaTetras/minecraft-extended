package com.mcextended.arrow;

import com.mcextended.MinecraftExtended;
import com.mcextended.meteor.MeteorContent;
import com.mcextended.ruby.RubyContent;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;

/**
 * Les pépites et les flèches en matériaux.
 *
 * <ul>
 *   <li>Pépites de diamant, de rubis, de netherite et d'astérite : 9 pépites = 1 gemme ou 1 lingot, et l'inverse
 *       (le fer, l'or et le cuivre ont déjà les leurs).</li>
 *   <li>Une pépite donne 2 pointes de flèche ; pointe + bâton + plume = des flèches de ce matériau
 *       (effets : voir {@link ArrowMaterial}).</li>
 * </ul>
 */
public final class ArrowContent {
	public static final Item DIAMOND_NUGGET = item("diamond_nugget", Item::new, new Item.Properties());
	public static final Item RUBY_NUGGET = item("ruby_nugget", Item::new, new Item.Properties());
	public static final Item NETHERITE_NUGGET = item("netherite_nugget", Item::new, new Item.Properties().fireResistant());
	public static final Item ASTERITE_NUGGET = item("asterite_nugget", Item::new, new Item.Properties().fireResistant());

	/** Nombre de flèches obtenues avec une pointe, un bâton et une plume (aussi dans la recette JSON). */
	public static final int ARROWS_PER_CRAFT = 2;

	private static final Map<ArrowMaterial, EntityType<MaterialArrow>> ENTITY_TYPES = new EnumMap<>(ArrowMaterial.class);
	private static final Map<ArrowMaterial, Item> ARROWHEADS = new EnumMap<>(ArrowMaterial.class);
	private static final Map<ArrowMaterial, Item> ARROWS = new EnumMap<>(ArrowMaterial.class);

	static {
		for (ArrowMaterial material : ArrowMaterial.values()) {
			String name = material.id() + "_arrow";
			ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id(name));
			EntityType.Builder<MaterialArrow> builder = EntityType.Builder.<MaterialArrow>of(
							(type, level) -> new MaterialArrow(type, level, material), MobCategory.MISC)
					.noLootTable().sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20);
			if (material.fireImmune()) {
				builder = builder.fireImmune();
			}
			ENTITY_TYPES.put(material, Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key)));

			Item.Properties head = new Item.Properties();
			Item.Properties arrow = new Item.Properties();
			if (material.fireImmune()) {
				head.fireResistant();
				arrow.fireResistant();
			}
			ARROWHEADS.put(material, item(material.id() + "_arrowhead", Item::new, head));
			ARROWS.put(material, item(name, properties -> new MaterialArrowItem(material, properties), arrow));
		}
	}

	private ArrowContent() {
	}

	/** Appelé au démarrage du mod : charge cette classe (donc enregistre tout) et branche le reste. */
	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
			entries.addAfter(Items.DIAMOND, DIAMOND_NUGGET);
			entries.addAfter(RubyContent.RUBY, RUBY_NUGGET);
			entries.addAfter(Items.NETHERITE_INGOT, NETHERITE_NUGGET);
			entries.addAfter(MeteorContent.ASTERITE_INGOT, ASTERITE_NUGGET);
			Item previous = Items.FEATHER;
			for (ArrowMaterial material : ArrowMaterial.values()) {
				entries.addAfter(previous, ARROWHEADS.get(material));
				previous = ARROWHEADS.get(material);
			}
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
			Item previous = Items.SPECTRAL_ARROW;
			for (ArrowMaterial material : ArrowMaterial.values()) {
				entries.addAfter(previous, ARROWS.get(material));
				previous = ARROWS.get(material);
			}
		});
		for (Item arrow : ARROWS.values()) {
			DispenserBlock.registerProjectileBehavior(arrow);
		}
	}

	public static EntityType<MaterialArrow> entityType(ArrowMaterial material) {
		return ENTITY_TYPES.get(material);
	}

	/** Le matériau d'une flèche d'après son type d'entité. */
	public static ArrowMaterial materialOf(EntityType<?> type) {
		for (Map.Entry<ArrowMaterial, EntityType<MaterialArrow>> entry : ENTITY_TYPES.entrySet()) {
			if (entry.getValue() == type) {
				return entry.getKey();
			}
		}
		throw new IllegalArgumentException("Pas une flèche en matériau : " + type);
	}

	public static Item arrowhead(ArrowMaterial material) {
		return ARROWHEADS.get(material);
	}

	public static Item arrow(ArrowMaterial material) {
		return ARROWS.get(material);
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}
}
