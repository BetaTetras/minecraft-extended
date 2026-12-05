package com.mcextended.client;

import com.mcextended.MinecraftExtended;
import com.mcextended.reinforce.ReinforceContent;
import com.mcextended.reinforce.ReinforceEffect;
import com.mcextended.reinforce.ReinforceGrade;
import com.mcextended.reinforce.Reinforcement;
import com.mcextended.reinforce.ReinforceSecret;
import com.mcextended.reinforce.SecretPowers;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;

/**
 * L'infobulle d'un objet renforcé, juste sous son nom : l'icône et le nom du grade, puis les effets
 * (bonus en vert, malus en rouge).
 *
 * <p>Les icônes sont des morceaux du ❖ dessinés dans la police {@code mcextended:grades} (glyphes de 9 px) :
 * U+E000 Commun … U+E004 Originelle, puis 8 images de l'Unique dont les couleurs défilent.
 */
public final class ReinforceTooltip {
	private static final FontDescription FONT = new FontDescription.Resource(MinecraftExtended.id("grades"));
	private static final char FIRST_ICON = '';
	private static final char FIRST_UNIQUE_FRAME = '';
	private static final int UNIQUE_FRAMES = 8;
	/** Durée d'une image de l'icône Unique, en millisecondes. */
	private static final long FRAME_MILLIS = 150;
	/** Durée d'un tour complet de l'arc-en-ciel du mot « Unique ». */
	private static final float RAINBOW_MILLIS = 2400.0F;

	private ReinforceTooltip() {
	}

	static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			Reinforcement reinforcement = stack.get(ReinforceContent.REINFORCEMENT);
			if (reinforcement != null && !lines.isEmpty()) {
				lines.addAll(1, lines(reinforcement, System.currentTimeMillis()));
			}
		});
	}

	/** Les lignes ajoutées sous le nom de l'objet. */
	public static List<Component> lines(Reinforcement reinforcement, long now) {
		List<Component> lines = new ArrayList<>();
		lines.add(gradeLine(reinforcement.grade(), now));
		reinforcement.secret().ifPresent(secret -> {
			lines.add(secretLine(reinforcement, secret));
			if (secret == ReinforceSecret.COLLECTEUR) {
				lines.add(Component.translatable("mcextended.reinforce.souls", reinforcement.souls(), SecretPowers.MAX_SOULS)
						.withStyle(ChatFormatting.DARK_AQUA));
			}
		});
		List<ReinforceEffect> effects = reinforcement.effects();
		if (!effects.isEmpty()) {
			lines.add(Component.translatable("mcextended.reinforce.header").withStyle(ChatFormatting.GRAY));
			for (ReinforceEffect effect : effects) {
				lines.add(Component.translatable(effect.isMalus() ? "mcextended.reinforce.malus" : "mcextended.reinforce.bonus",
								Component.translatable(effect.translationKey()), Component.translatable(effect.translationKey() + ".desc"))
						.withStyle(effect.isMalus() ? ChatFormatting.RED : ChatFormatting.GREEN));
			}
		}
		return lines;
	}

	/**
	 * La ligne du secret : en texte corrompu (obfusqué) tant qu'il n'est pas révélé, les lettres du nom se
	 * dévoilant une par une avec la progression ; une fois révélé, le nom et la description en vert.
	 */
	public static Component secretLine(Reinforcement reinforcement, ReinforceSecret secret) {
		Component name = Component.translatable(secret.translationKey());
		Component description = Component.translatable(secret.translationKey() + ".desc");
		if (reinforcement.secretRevealed()) {
			return Component.translatable("mcextended.reinforce.secret_line", name, description).withStyle(ChatFormatting.GREEN);
		}
		String text = name.getString();
		int letters = (int) text.chars().filter(c -> c != ' ').count();
		int shown = secret.revealedLetters(reinforcement.secretProgress(), letters);
		MutableComponent hidden = Component.empty();
		int index = 0;
		for (char c : text.toCharArray()) {
			if (c == ' ') {
				hidden.append(" ");
				continue;
			}
			hidden.append(Component.literal(String.valueOf(c)).withStyle(index < shown
					? Style.EMPTY.withColor(ChatFormatting.LIGHT_PURPLE)
					: Style.EMPTY.withColor(ChatFormatting.DARK_PURPLE).withObfuscated(true)));
			index++;
		}
		return Component.empty().withStyle(ChatFormatting.DARK_PURPLE)
				.append("✦ ")
				.append(hidden)
				.append(" : ")
				.append(description.copy().withStyle(Style.EMPTY.withColor(ChatFormatting.DARK_PURPLE).withObfuscated(true)));
	}

	private static Component gradeLine(ReinforceGrade grade, long now) {
		Component name = Component.translatable(grade.translationKey());
		if (grade == ReinforceGrade.RATE) {
			return name.copy().withStyle(ChatFormatting.DARK_GRAY);
		}
		char icon = grade == ReinforceGrade.UNIQUE
				? (char) (FIRST_UNIQUE_FRAME + (int) ((now / FRAME_MILLIS) % UNIQUE_FRAMES))
				: (char) (FIRST_ICON + grade.ordinal() - 1);
		MutableComponent line = Component.empty()
				.append(Component.literal(String.valueOf(icon)).withStyle(Style.EMPTY.withFont(FONT).withColor(0xFFFFFF)))
				.append(" ");
		if (grade == ReinforceGrade.UNIQUE) {
			return line.append(rainbow(name.getString(), now));
		}
		return line.append(name.copy().withColor(grade.color));
	}

	/** Chaque lettre a sa couleur, et les couleurs défilent doucement. */
	private static Component rainbow(String text, long now) {
		MutableComponent result = Component.empty();
		float shift = (now % (long) RAINBOW_MILLIS) / RAINBOW_MILLIS;
		for (int i = 0; i < text.length(); i++) {
			float hue = (shift - i * 0.08F) % 1.0F;
			if (hue < 0) {
				hue += 1.0F;
			}
			result.append(Component.literal(String.valueOf(text.charAt(i))).withColor(Mth.hsvToRgb(hue, 0.75F, 1.0F)));
		}
		return result;
	}
}
