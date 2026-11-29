import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * L'inverse de PixelGrid : transforme un PNG en fichier .sprite.txt modifiable
 * (une lettre par couleur), pour retoucher une texture existante du projet.
 *
 * Usage : java ToGrid.java entrée.png sortie.sprite.txt
 */
public class ToGrid {
	private static final String SYMBOLS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789@$%&*+=-~^!?<>";

	public static void main(String[] args) throws Exception {
		if (args.length != 2) {
			System.err.println("Usage : java ToGrid.java entrée.png sortie.sprite.txt");
			System.exit(2);
		}
		BufferedImage image = ImageIO.read(new File(args[0]));
		Map<Integer, Character> palette = new LinkedHashMap<>();
		StringBuilder grid = new StringBuilder();
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int argb = image.getRGB(x, y);
				if ((argb >>> 24) == 0) {
					grid.append('.');
					continue;
				}
				Character symbol = palette.get(argb);
				if (symbol == null) {
					if (palette.size() >= SYMBOLS.length()) {
						System.err.println("Trop de couleurs (" + palette.size() + "+) : réduis la palette de l'image d'abord.");
						System.exit(1);
					}
					symbol = SYMBOLS.charAt(palette.size());
					palette.put(argb, symbol);
				}
				grid.append(symbol);
			}
			grid.append('\n');
		}
		StringBuilder out = new StringBuilder("# Converti depuis ").append(new File(args[0]).getName()).append('\n');
		out.append("palette\n.  transparent\n");
		for (Map.Entry<Integer, Character> entry : palette.entrySet()) {
			int argb = entry.getKey();
			String hex = (argb >>> 24) == 0xFF ? String.format("#%06X", argb & 0xFFFFFF) : String.format("#%08X", argb);
			out.append(entry.getValue()).append("  ").append(hex).append('\n');
		}
		out.append("grid\n").append(grid);
		Files.writeString(new File(args[1]).toPath(), out.toString(), StandardCharsets.UTF_8);
		System.out.println(new File(args[1]).getName() + " : " + image.getWidth() + "×" + image.getHeight() + ", " + palette.size() + " couleurs");
	}
}
