import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Planche d'aperçu : chaque texture agrandie (pixels nets) sur un damier, pour la regarder avec Read.
 *
 * Usage : java Preview.java sortie.png [--tile] a.png b.png [--notile] c.png …
 *   --tile   : les textures suivantes sont répétées 3×3 (pour vérifier qu'un bloc se raccorde sans couture)
 *   --notile : revient à l'affichage simple
 */
public class Preview {
	private static final int TARGET = 128;

	public static void main(String[] args) throws Exception {
		if (args.length < 2) {
			System.err.println("Usage : java Preview.java sortie.png [--tile] a.png b.png …");
			System.exit(2);
		}
		List<BufferedImage> tiles = new ArrayList<>();
		boolean tile = false;
		for (int i = 1; i < args.length; i++) {
			if (args[i].equals("--tile")) {
				tile = true;
			} else if (args[i].equals("--notile")) {
				tile = false;
			} else {
				BufferedImage img = ImageIO.read(new File(args[i]));
				if (img == null) {
					System.err.println("Image illisible : " + args[i]);
					System.exit(1);
				}
				tiles.add(tile ? repeat(img) : img);
			}
		}
		int cellW = 0;
		int cellH = 0;
		List<int[]> sizes = new ArrayList<>();
		for (BufferedImage img : tiles) {
			int scale = Math.max(1, TARGET / Math.max(img.getWidth() / (img.getWidth() > img.getHeight() * 1.5 ? 2 : 1), img.getHeight()));
			sizes.add(new int[] {img.getWidth() * scale, img.getHeight() * scale});
			cellW = Math.max(cellW, img.getWidth() * scale);
			cellH = Math.max(cellH, img.getHeight() * scale);
		}
		int pad = 8;
		int cols = Math.max(1, Math.min(tiles.size(), 1400 / (cellW + pad)));
		int rows = (tiles.size() + cols - 1) / cols;
		BufferedImage sheet = new BufferedImage(cols * (cellW + pad) + pad, rows * (cellH + pad) + pad, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = sheet.createGraphics();
		g.setColor(new Color(0x2B2B2B));
		g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		for (int i = 0; i < tiles.size(); i++) {
			int x = pad + (i % cols) * (cellW + pad);
			int y = pad + (i / cols) * (cellH + pad);
			int[] size = sizes.get(i);
			checker(g, x, y, size[0], size[1]);
			g.drawImage(tiles.get(i), x, y, size[0], size[1], null);
		}
		g.dispose();
		ImageIO.write(sheet, "png", new File(args[0]));
		System.out.println("Aperçu : " + args[0] + " (" + tiles.size() + " texture(s))");
	}

	private static BufferedImage repeat(BufferedImage img) {
		BufferedImage out = new BufferedImage(img.getWidth() * 3, img.getHeight() * 3, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		for (int i = 0; i < 9; i++) {
			g.drawImage(img, (i % 3) * img.getWidth(), (i / 3) * img.getHeight(), null);
		}
		g.dispose();
		return out;
	}

	private static void checker(Graphics2D g, int x, int y, int w, int h) {
		int square = 8;
		for (int yy = 0; yy < h; yy += square) {
			for (int xx = 0; xx < w; xx += square) {
				g.setColor(((xx / square + yy / square) % 2 == 0) ? new Color(0x5A5A5A) : new Color(0x4A4A4A));
				g.fillRect(x + xx, y + yy, Math.min(square, w - xx), Math.min(square, h - yy));
			}
		}
	}
}
