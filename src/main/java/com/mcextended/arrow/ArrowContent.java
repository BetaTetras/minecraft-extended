package com.mcextended.arrow;

import com.mcextended.MinecraftExtended;
import com.mcextended.meteor.MeteorContent;
import com.mcextended.ruby.RubyContent;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Les pépites et les flèches en matériaux.
 *
 * <ul>
 *   <li>Pépites de diamant, de rubis, de netherite et d'astérite : 9 pépites = 1 gemme ou 1 lingot, et l'inverse
 *       (le fer, l'or et le cuivre ont déjà les leurs).</li>
 * </ul>
 */
public final class ArrowContent {
	public static final Item DIAMOND_NUGGET = item("diamond_nugget", Item::new, new Item.Properties());
	public static final Item RUBY_NUGGET = item("ruby_nugget", Item::new, new Item.Properties());
	public static final Item NETHERITE_NUGGET = item("netherite_nugget", Item::new, new Item.Properties().fireResistant());
	public static final Item ASTERITE_NUGGET = item("asterite_nugget", Item::new, new Item.Properties().fireResistant());

	private ArrowContent() {
	}

	/** Appelé au démarrage du mod : charge cette classe (donc enregistre tout) et branche le reste. */
	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
			entries.addAfter(Items.DIAMOND, DIAMOND_NUGGET);
			entries.addAfter(RubyContent.RUBY, RUBY_NUGGET);
			entries.addAfter(Items.NETHERITE_INGOT, NETHERITE_NUGGET);
			entries.addAfter(MeteorContent.ASTERITE_INGOT, ASTERITE_NUGGET);
		});
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MinecraftExtended.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}
}
