import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Mesure la teinte réelle des pixels colorés d'une texture, pour bien régler Recolor.java.
 * (Recolor garde l'écart de chaque pixel par rapport au CENTRE de la plage : si la plage n'est pas
 * centrée sur la vraie teinte, le résultat dérive — ex. un rouge qui vire au rose.)
 *
 * Usage : java HueStats.java texture.png [teinte-min] [teinte-max]   (degrés, par défaut toute la roue)
 */
public class HueStats {
	public static void main(String[] args) throws Exception {
		BufferedImage img = ImageIO.read(new File(args[0]));
		float lo = args.length > 1 ? Float.parseFloat(args[1]) / 360F : 0F;
		float hi = args.length > 2 ? Float.parseFloat(args[2]) / 360F : 1F;
		double sum = 0;
		float min = 1F;
		float max = 0F;
		int count = 0;
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				int p = img.getRGB(x, y);
				if ((p >>> 24) == 0) {
					continue;
				}
				float[] hsb = Color.RGBtoHSB((p >> 16) & 255, (p >> 8) & 255, p & 255, null);
				if (hsb[1] < 0.12F || hsb[0] < lo || hsb[0] > hi) {
					continue;
				}
				sum += hsb[0];
				min = Math.min(min, hsb[0]);
				max = Math.max(max, hsb[0]);
				count++;
			}
		}
		if (count == 0) {
			System.out.println("Aucun pixel coloré dans cette plage.");
			return;
		}
		System.out.printf("Teinte moyenne %.0f°, de %.0f° à %.0f° (%d pixels). Pour Recolor : plage centrée sur %.0f°.%n",
				sum / count * 360, min * 360, max * 360, count, sum / count * 360);
	}
}
