import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Transforme une grille de caractères (fichier .sprite.txt) en image PNG.
 *
 * Format :
 *   # commentaire (ignoré, partout)
 *   palette
 *   .  transparent
 *   o  #3B0A12        (couleur #RRGGBB ou #AARRGGBB ; le reste de la ligne est un commentaire libre)
 *   grid
 *   ....oooo....      (une ligne = une rangée de pixels, toutes de la même longueur)
 *
 * La taille de l'image = largeur des lignes × nombre de lignes (16×16 pour un objet ou un bloc,
 * 64×32 pour une couche d'armure portée…).
 *
 * Usage : java PixelGrid.java entrée.sprite.txt sortie.png
 */
public class PixelGrid {
	public static void main(String[] args) throws Exception {
		if (args.length != 2) {
			System.err.println("Usage : java PixelGrid.java entrée.sprite.txt sortie.png");
			System.exit(2);
		}
		List<String> lines = Files.readAllLines(new File(args[0]).toPath(), StandardCharsets.UTF_8);
		Map<Character, Integer> palette = new HashMap<>();
		List<String> grid = new ArrayList<>();
		String section = "";
		for (int i = 0; i < lines.size(); i++) {
			String raw = lines.get(i);
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#") && !section.equals("grid")) {
				continue;
			}
			if (line.equals("palette") || line.equals("grid")) {
				section = line;
				continue;
			}
			if (section.equals("palette")) {
				String[] parts = line.split("\\s+");
				if (parts.length < 2 || parts[0].length() != 1) {
					fail(args[0], i, "ligne de palette attendue : « <caractère> <#couleur|transparent> »");
				}
				palette.put(parts[0].charAt(0), parseColor(parts[1], args[0], i));
			} else if (section.equals("grid")) {
				if (line.startsWith("#") && line.length() > 1 && line.charAt(1) == ' ') {
					continue; // commentaire dans la grille : « # texte »
				}
				grid.add(raw.stripTrailing());
			} else {
				fail(args[0], i, "le fichier doit commencer par « palette » puis « grid »");
			}
		}
		if (grid.isEmpty()) {
			fail(args[0], lines.size(), "aucune ligne après « grid »");
		}
		int width = grid.get(0).length();
		BufferedImage image = new BufferedImage(width, grid.size(), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < grid.size(); y++) {
			String row = grid.get(y);
			if (row.length() != width) {
				fail(args[0], -1, "la rangée " + (y + 1) + " fait " + row.length() + " pixels au lieu de " + width);
			}
			for (int x = 0; x < width; x++) {
				Integer color = palette.get(row.charAt(x));
				if (color == null) {
					fail(args[0], -1, "caractère « " + row.charAt(x) + " » absent de la palette (rangée " + (y + 1) + ", colonne " + (x + 1) + ")");
				}
				image.setRGB(x, y, color);
			}
		}
		File out = new File(args[1]);
		if (out.getParentFile() != null) {
			out.getParentFile().mkdirs();
		}
		ImageIO.write(image, "png", out);
		System.out.println(out.getName() + " : " + width + "×" + grid.size() + ", " + palette.size() + " couleurs");
	}

	private static int parseColor(String value, String file, int line) {
		if (value.equalsIgnoreCase("transparent")) {
			return 0;
		}
		String hex = value.startsWith("#") ? value.substring(1) : value;
		try {
			if (hex.length() == 6) {
				return 0xFF000000 | Integer.parseInt(hex, 16);
			}
			if (hex.length() == 8) {
				return (int) Long.parseLong(hex, 16);
			}
		} catch (NumberFormatException ignored) {
			// message ci-dessous
		}
		fail(file, line, "couleur invalide « " + value + " » (attendu #RRGGBB, #AARRGGBB ou transparent)");
		return 0;
	}

	private static void fail(String file, int line, String message) {
		System.err.println(file + (line >= 0 ? ":" + (line + 1) : "") + " : " + message);
		System.exit(1);
	}
}
