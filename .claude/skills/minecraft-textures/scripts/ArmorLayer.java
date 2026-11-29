import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Génère les deux couches d'armure PORTÉE (64×32) d'un matériau, de façon procédurale et originale :
 *   humanoid/<nom>.png          → casque (tête), plastron (corps + bras), bottes (bas des jambes)
 *   humanoid_leggings/<nom>.png → jambières (bassin + jambes)
 *
 * Usage : java ArmorLayer.java <nom> <dossier textures/entity/equipment> <contour> <sombre> <base> <clair> <reflet> [graine]
 *   couleurs en #RRGGBB, du plus sombre au plus clair.
 *   Ex. : java ArmorLayer.java ruby src/main/resources/assets/mcextended/textures/entity/equipment
 *         #3B0A12 #7A1022 #B3172F #E0344B #FF9AA6
 *
 * Le résultat est une bonne base cohérente ; pour un détail précis (gemme sur le plastron, motif…),
 * convertis-le en grille avec ToGrid.java, retouche, puis repasse par PixelGrid.java.
 */
public class ArmorLayer {
	private static int outline;
	private static int dark;
	private static int base;
	private static int light;
	private static int shine;
	private static Random random;

	public static void main(String[] args) throws Exception {
		if (args.length < 7) {
			System.err.println("Usage : java ArmorLayer.java <nom> <dossier equipment> <contour> <sombre> <base> <clair> <reflet> [graine]");
			System.exit(2);
		}
		String name = args[0];
		File dir = new File(args[1]);
		outline = color(args[2]);
		dark = color(args[3]);
		base = color(args[4]);
		light = color(args[5]);
		shine = color(args[6]);
		random = new Random(args.length > 7 ? Long.parseLong(args[7]) : name.hashCode());

		BufferedImage main = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
		// Casque : tête (8×8×8 en 0,0). Le devant laisse le bas du visage visible.
		cube(main, 0, 0, 8, 8, 8, 0, 8, true);
		// Plastron : corps (8×12×4 en 16,16) et bras (4×12×4 en 40,16), mains découvertes.
		cube(main, 16, 16, 8, 12, 4, 0, 12, false);
		cube(main, 40, 16, 4, 12, 4, 0, 9, false);
		// Bottes : bas des jambes (4×12×4 en 0,16), 4 dernières rangées + semelle.
		cube(main, 0, 16, 4, 12, 4, 8, 12, false);

		BufferedImage legs = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
		// Jambières : bassin (bas du corps) et jambes jusqu'au-dessus des bottes.
		cube(legs, 16, 16, 8, 12, 4, 7, 12, false);
		cube(legs, 0, 16, 4, 12, 4, 0, 9, false);

		write(main, new File(dir, "humanoid/" + name + ".png"));
		write(legs, new File(dir, "humanoid_leggings/" + name + ".png"));
	}

	/**
	 * Peint un pavé du modèle humanoïde. (u, v) = coin du patron, w/h/d = largeur/hauteur/profondeur,
	 * [fromRow, toRow) = rangées couvertes sur les faces latérales (pour les pièces partielles).
	 */
	private static void cube(BufferedImage img, int u, int v, int w, int h, int d, int fromRow, int toRow, boolean helmet) {
		boolean coversTop = fromRow == 0;
		boolean coversBottom = toRow == h;
		if (coversTop) {
			face(img, u + d, v, w, d, 0, d, false);              // dessus
		}
		if (coversBottom && !helmet) {
			face(img, u + d + w, v, w, d, 0, d, false);          // dessous
		}
		face(img, u, v + d, d, h, fromRow, toRow, false);          // côté droit
		face(img, u + d, v + d, w, h, fromRow, toRow, helmet);     // devant
		face(img, u + d + w, v + d, d, h, fromRow, toRow, false);  // côté gauche
		face(img, u + 2 * d + w, v + d, w, h, fromRow, toRow, false); // dos
	}

	private static void face(BufferedImage img, int x0, int y0, int w, int h, int fromRow, int toRow, boolean visor) {
		for (int y = fromRow; y < toRow; y++) {
			for (int x = 0; x < w; x++) {
				if (visor && y >= 3 && x >= 2 && x < w - 2) {
					continue; // ouverture du casque : on voit le visage
				}
				boolean top = y == fromRow;
				boolean bottom = y == toRow - 1;
				boolean left = x == 0;
				boolean right = x == w - 1;
				int c;
				if (bottom) {
					c = outline;
				} else if (left || right) {
					c = dark;
				} else if (top) {
					c = (x == 1) ? shine : light;
				} else if (x == 1 && y == fromRow + 1) {
					c = light;
				} else {
					c = random.nextFloat() < 0.12F ? dark : random.nextFloat() < 0.08F ? light : base;
				}
				img.setRGB(x0 + x, y0 + y, c);
			}
		}
	}

	private static int color(String hex) {
		return 0xFF000000 | Integer.parseInt(hex.replace("#", ""), 16);
	}

	private static void write(BufferedImage img, File file) throws Exception {
		file.getParentFile().mkdirs();
		ImageIO.write(img, "png", file);
		System.out.println(file.getPath());
	}
}
