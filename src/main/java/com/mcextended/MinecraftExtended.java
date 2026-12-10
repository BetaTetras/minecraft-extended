package com.mcextended;

import com.mcextended.arrow.ArrowContent;
import com.mcextended.boss.DevourerContent;
import com.mcextended.cage.CageContent;
import com.mcextended.capture.SoulOrb;
import com.mcextended.challenge.ChallengeBell;
import com.mcextended.cooking.CookingContent;
import com.mcextended.elite.EliteCommands;
import com.mcextended.elite.EliteEvents;
import com.mcextended.elite.NemesisManager;
import com.mcextended.enchant.RubyEnchanting;
import com.mcextended.event.EventManager;
import com.mcextended.knight.KnightContent;
import com.mcextended.kraken.KrakenContent;
import com.mcextended.meteor.MeteorContent;
import com.mcextended.reinforce.ReinforceContent;
import com.mcextended.ruby.RubyContent;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MinecraftExtended implements ModInitializer {
	public static final String MOD_ID = "mcextended";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		RubyContent.register();
		RubyEnchanting.register();
		MeteorContent.register();
		ArrowContent.register();
		SoulOrb.register();
		CageContent.register();
		ChallengeBell.register();
		CookingContent.register();
		ReinforceContent.register();
		EliteEvents.register();
		NemesisManager.register();
		DevourerContent.register();
		KnightContent.register();
		KrakenContent.register();
		EventManager.register();
		EliteCommands.register();
		LOGGER.info("Minecraft Extended chargé : les mobs élites rôdent.");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
