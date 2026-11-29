import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Change la teinte d'une plage de couleurs (ex. décliner le rubis rouge en saphir bleu).
 * Les pixels peu saturés (gris, blancs, noirs) et hors de la plage ne bougent pas.
 *
 * Usage : java Recolor.java entrée.png sortie.png <teinte-min> <teinte-max> <teinte-cible> [saturation×] [luminosité×]
 *   teintes en degrés (0 = rouge, 120 = vert, 240 = bleu) ; la plage peut passer par 0 (ex. 330 20).
 *   Ex. rubis → saphir : java Recolor.java ruby.png sapphire.png 330 20 220
 *
 * À n'utiliser que sur des textures ORIGINALES du projet : recolorer une texture vanilla
 * reste une œuvre dérivée des textures de Mojang (gênant sur un dépôt public).
 */
public class Recolor {
	public static void main(String[] args) throws Exception {
		if (args.length < 5) {
			System.err.println("Usage : java Recolor.java entrée.png sortie.png <teinte-min> <teinte-max> <teinte-cible> [saturation×] [luminosité×]");
			System.exit(2);
		}
		float min = Float.parseFloat(args[2]) / 360F;
		float max = Float.parseFloat(args[3]) / 360F;
		float target = Float.parseFloat(args[4]) / 360F;
		float satFactor = args.length > 5 ? Float.parseFloat(args[5]) : 1F;
		float briFactor = args.length > 6 ? Float.parseFloat(args[6]) : 1F;
		float center = min <= max ? (min + max) / 2F : ((min + max + 1F) / 2F) % 1F;

		BufferedImage in = ImageIO.read(new File(args[0]));
		BufferedImage out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
		int changed = 0;
		for (int y = 0; y < in.getHeight(); y++) {
			for (int x = 0; x < in.getWidth(); x++) {
				int argb = in.getRGB(x, y);
				int a = (argb >>> 24) & 0xFF;
				float[] hsb = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
				boolean inRange = min <= max ? hsb[0] >= min && hsb[0] <= max : hsb[0] >= min || hsb[0] <= max;
				if (a > 0 && hsb[1] > 0.12F && inRange) {
					// On garde l'écart de teinte de chaque pixel par rapport au centre de la plage (le « hue shifting » reste intact).
					float offset = hsb[0] - center;
					if (offset > 0.5F) {
						offset -= 1F;
					} else if (offset < -0.5F) {
						offset += 1F;
					}
					float hue = (target + offset + 1F) % 1F;
					int rgb = Color.HSBtoRGB(hue, Math.min(1F, hsb[1] * satFactor), Math.min(1F, hsb[2] * briFactor)) & 0xFFFFFF;
					argb = (a << 24) | rgb;
					changed++;
				}
				out.setRGB(x, y, argb);
			}
		}
		File file = new File(args[1]);
		if (file.getParentFile() != null) {
			file.getParentFile().mkdirs();
		}
		ImageIO.write(out, "png", file);
		System.out.println(file.getName() + " : " + changed + " pixels recolorés");
	}
}
