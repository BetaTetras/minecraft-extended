import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Fabrique un minerai qui se fond dans les mines, comme les minerais vanilla :
 * pierre hôte + fragments découpés dans un minerai de référence, recolorés.
 *
 * Les fragments = les pixels où le minerai de référence diffère de sa pierre de base.
 * --transpose échange lignes et colonnes : la disposition change mais la lumière reste en haut à gauche.
 * --flat met tous les fragments sur la teinte cible (utile quand leurs teintes sont très étalées,
 *        comme le diamant : de 167° à 240°, ce qui donnerait un mélange de magenta et d'orange).
 *
 * Usage : java OreCompose.java <pierre-hôte.png> <minerai-réf.png> <pierre-de-la-réf.png> <sortie.png>
 *                              <teinte-min> <teinte-max> <teinte-cible> [sat×] [lum×] [--transpose] [--flat]
 *   Ex. rubis : java OreCompose.java deepslate.png deepslate_diamond_ore.png deepslate.png
 *               deepslate_ruby_ore.png 150 250 352 1.3 1.0 --transpose --flat
 */
public class OreCompose {
	public static void main(String[] args) throws Exception {
		if (args.length < 7) {
			System.err.println("Usage : java OreCompose.java <pierre-hôte> <minerai-réf> <pierre-réf> <sortie> <teinte-min> <teinte-max> <teinte-cible> [sat×] [lum×] [--transpose]");
			System.exit(2);
		}
		BufferedImage host = ImageIO.read(new File(args[0]));
		BufferedImage refOre = ImageIO.read(new File(args[1]));
		BufferedImage refStone = ImageIO.read(new File(args[2]));
		float min = Float.parseFloat(args[4]) / 360F;
		float max = Float.parseFloat(args[5]) / 360F;
		float target = Float.parseFloat(args[6]) / 360F;
		float sat = args.length > 7 && !args[7].startsWith("--") ? Float.parseFloat(args[7]) : 1F;
		float bri = args.length > 8 && !args[8].startsWith("--") ? Float.parseFloat(args[8]) : 1F;
		boolean transpose = false;
		boolean flat = false;
		for (String arg : args) {
			transpose |= arg.equals("--transpose");
			flat |= arg.equals("--flat");
		}
		float center = min <= max ? (min + max) / 2F : ((min + max + 1F) / 2F) % 1F;

		int size = host.getWidth();
		BufferedImage out = new BufferedImage(size, host.getHeight(), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < host.getHeight(); y++) {
			for (int x = 0; x < size; x++) {
				out.setRGB(x, y, host.getRGB(x, y));
			}
		}
		int fragments = 0;
		for (int y = 0; y < refOre.getHeight(); y++) {
			for (int x = 0; x < refOre.getWidth(); x++) {
				int ore = refOre.getRGB(x, y);
				if (ore == refStone.getRGB(x, y)) {
					continue;
				}
				int a = (ore >>> 24) & 0xFF;
				float[] hsb = Color.RGBtoHSB((ore >> 16) & 0xFF, (ore >> 8) & 0xFF, ore & 0xFF, null);
				boolean inRange = min <= max ? hsb[0] >= min && hsb[0] <= max : hsb[0] >= min || hsb[0] <= max;
				int color = ore;
				if (hsb[1] > 0.12F && inRange) {
					float offset = flat ? 0F : hsb[0] - center;
					if (offset > 0.5F) {
						offset -= 1F;
					} else if (offset < -0.5F) {
						offset += 1F;
					}
					color = (a << 24) | (Color.HSBtoRGB((target + offset + 1F) % 1F, Math.min(1F, hsb[1] * sat), Math.min(1F, hsb[2] * bri)) & 0xFFFFFF);
				}
				int tx = transpose ? y : x;
				int ty = transpose ? x : y;
				out.setRGB(tx, ty, color);
				fragments++;
			}
		}
		File file = new File(args[3]);
		if (file.getParentFile() != null) {
			file.getParentFile().mkdirs();
		}
		ImageIO.write(out, "png", file);
		System.out.println(file.getName() + " : " + fragments + " pixels de fragments posés sur la pierre");
	}
}
