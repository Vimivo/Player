import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Package the transparent Vimivo mark for full-bleed stores and masked launchers. */
public final class BrandIcon {
    public static void main(String[] args) throws Exception {
        File root = new File(args[0]);
        BufferedImage logo = ImageIO.read(new File(root, "assets/logo.png"));
        for (String variant : new String[]{"source", "foreground-source", "round"}) {
            boolean foreground = variant.equals("foreground-source");
            boolean round = variant.equals("round");
            BufferedImage canvas = new BufferedImage(1024, 1024,
                foreground || round ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
            Graphics2D g = canvas.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (!foreground) {
                g.setPaint(new GradientPaint(220, 0, new Color(0x12234d), 600, 1024, new Color(0x04071f)));
                if (round) g.fill(new Ellipse2D.Float(0, 0, 1024, 1024));
                else g.fillRect(0, 0, 1024, 1024);
            }
            int size = foreground ? 552 : 800;
            g.drawImage(logo, (1024-size)/2, (1024-size)/2 - size/40, size, size, null);
            g.dispose();
            File output = round ? new File(args[1]) : new File(root,"docs/brand/vimivo-icon-"+variant+".png");
            ImageIO.write(canvas, "png", output);
        }
    }
}
