import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * Draws the app mark, Logo() in HomeScreens.kt, as the logo PNG and the Android and iOS app icons.
 * The dev and staging Android flavors get the same launcher icon with a ribbon naming the flavor.
 * Run from the repository root: java branding/Icons.java
 *
 * Sizes are in the units of Logo(): a 112 tile with 32 corners, 12 padding and a 3×3 grid of
 * cells 4 apart with 6 corners. The ✓ and ★ text glyphs are drawn as shapes so they stay sharp.
 */
public class Icons {
    static final Color PRIMARY = new Color(0x3D5CFF), PRIMARY_END = new Color(0x6B7FFF), AMBER = new Color(0xFFD166);
    static final double TILE = 112, CORNER = 32, GRID = 88, GAP = 4, CELL = (GRID - 2 * GAP) / 3, CELL_CORNER = 6;
    static final String RES = "app/androidApp/src/main/res/";

    /** A flavor's ribbon: its [label] in [ink] on a band of [fill]. The flavor's res folder overrides main's icon. */
    record Ribbon(String flavor, String label, Color fill, Color ink) {}

    static final Ribbon[] RIBBONS = {
        new Ribbon("dev", "DEV", new Color(0x079E77), Color.WHITE), // the app's green
        new Ribbon("staging", "STAGING", new Color(0xFF9F1C), new Color(0x16162B)), // the app's orange
    };

    /** The app's own bold font, for the ribbon labels. */
    static Font poppins;

    public static void main(String[] args) throws Exception {
        poppins = Font.createFont(Font.TRUETYPE_FONT, new File("app/shared/src/commonMain/composeResources/font/poppins_bold.ttf"));
        write("branding/bingoal-logo.png", logo(1024));
        write("branding/play-store-icon.png", fullBleed(512));
        write("app/iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/app-icon-1024.png", fullBleed(1024));
        Files.writeString(new File(RES + "drawable/ic_launcher_background.xml").toPath(), adaptiveBackground());
        launcher(RES, null);
        for (Ribbon ribbon : RIBBONS) launcher("app/androidApp/src/" + ribbon.flavor() + "/res/", ribbon);
    }

    /** The launcher icons in [res]: legacy PNGs for each density and the adaptive foreground, with [ribbon] if any. */
    static void launcher(String res, Ribbon ribbon) throws Exception {
        String[] densities = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
        double[] scales = {1, 1.5, 2, 3, 4};
        for (int i = 0; i < densities.length; i++) {
            int px = (int) Math.round(48 * scales[i]);
            write(res + "mipmap-" + densities[i] + "/ic_launcher.png", legacy(px, false, ribbon));
            write(res + "mipmap-" + densities[i] + "/ic_launcher_round.png", legacy(px, true, ribbon));
        }
        File foreground = new File(res + "drawable/ic_launcher_foreground.xml");
        foreground.getParentFile().mkdirs();
        Files.writeString(foreground.toPath(), adaptiveForeground(ribbon));
    }

    /**
     * The ribbon across the top-right corner of the [side]-wide square centred on (cx, cy): its band, then its label.
     * The label stays inside the circle that round launcher masks keep.
     */
    static Shape[] sash(Ribbon ribbon, double cx, double cy, double side) {
        double out = side * 0.3, height = side * 0.16; // how far the band's middle sits from the centre, towards the corner
        AffineTransform along = AffineTransform.getTranslateInstance(cx + out / Math.sqrt(2), cy - out / Math.sqrt(2));
        along.rotate(Math.PI / 4);
        Shape band = along.createTransformedShape(new Rectangle2D.Double(-side, -height / 2, 2 * side, height));
        GlyphVector glyphs = poppins.deriveFont(100f).createGlyphVector(new FontRenderContext(null, true, true), ribbon.label());
        Rectangle2D bounds = glyphs.getVisualBounds();
        double scale = Math.min(height * 0.58 / bounds.getHeight(), side * 0.5 / bounds.getWidth());
        along.scale(scale, scale);
        along.translate(-bounds.getCenterX(), -bounds.getCenterY());
        return new Shape[]{band, along.createTransformedShape(glyphs.getOutline())};
    }

    /** The mark as in the app: the rounded gradient tile on a transparent background. */
    static BufferedImage logo(int px) {
        BufferedImage image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas(image);
        double s = px / TILE;
        g.setPaint(new GradientPaint(0, 0, PRIMARY, px, px, PRIMARY_END));
        g.fill(new RoundRectangle2D.Double(0, 0, px, px, 2 * CORNER * s, 2 * CORNER * s));
        grid(g, px / 2.0, px / 2.0, GRID * s);
        g.dispose();
        return image;
    }

    /** iOS and the Play Store round the corners themselves, so their icons are opaque full squares. */
    static BufferedImage fullBleed(int px) {
        BufferedImage image = new BufferedImage(px, px, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas(image);
        g.setPaint(new GradientPaint(0, 0, PRIMARY, px, px, PRIMARY_END));
        g.fillRect(0, 0, px, px);
        grid(g, px / 2.0, px / 2.0, px * GRID / TILE);
        g.dispose();
        return image;
    }

    /** Launcher icons for Android 7 (no adaptive icons): the tile, or a circle, inside a 48dp square with 2dp to spare. */
    static BufferedImage legacy(int px, boolean round, Ribbon ribbon) {
        BufferedImage image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas(image);
        double inset = px * 2 / 48.0, side = px - 2 * inset, radius = CORNER / TILE * side;
        Shape tile = round ? new Ellipse2D.Double(inset, inset, side, side) : new RoundRectangle2D.Double(inset, inset, side, side, 2 * radius, 2 * radius);
        g.setPaint(new GradientPaint((float) inset, (float) inset, PRIMARY, (float) (px - inset), (float) (px - inset), PRIMARY_END));
        g.fill(tile);
        grid(g, px / 2.0, px / 2.0, round ? side * 0.62 : side * GRID / TILE);
        if (ribbon != null) {
            Shape[] sash = sash(ribbon, px / 2.0, px / 2.0, side);
            g.clip(tile);
            g.setColor(ribbon.fill());
            g.fill(sash[0]);
            g.setColor(ribbon.ink());
            g.fill(sash[1]);
        }
        g.dispose();
        return image;
    }

    static Graphics2D canvas(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    /** The 3×3 card, [size] wide, centred on (cx, cy). */
    static void grid(Graphics2D g, double cx, double cy, double size) {
        double s = size / GRID;
        for (int i = 0; i < 9; i++) {
            double x = cx - size / 2 + (i % 3) * (CELL + GAP) * s, y = cy - size / 2 + (i / 3) * (CELL + GAP) * s, c = CELL * s;
            g.setColor(cellColor(i));
            g.fill(new RoundRectangle2D.Double(x, y, c, c, 2 * CELL_CORNER * s, 2 * CELL_CORNER * s));
            g.setColor(Color.WHITE);
            if (i == 4) g.fill(star(x + c / 2, y + c / 2, c));
            if (i % 3 == 0) {
                g.setStroke(new BasicStroke((float) (CHECK_STROKE * c), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(check(x + c / 2, y + c / 2, c));
            }
        }
    }

    static Color cellColor(int i) {
        if (i == 4) return AMBER;
        return new Color(255, 255, 255, i % 2 == 0 ? 77 : 26); // white at 30% and 10%, as in Logo()
    }

    static final double CHECK_STROKE = 0.09;
    static final double[][] CHECK = {{-0.19, 0.0}, {-0.06, 0.13}, {0.2, -0.15}};
    static final double STAR_OUTER = 0.3, STAR_INNER = 0.125;

    static Path2D check(double cx, double cy, double c) {
        Path2D path = new Path2D.Double();
        for (int k = 0; k < CHECK.length; k++) {
            double x = cx + CHECK[k][0] * c, y = cy + CHECK[k][1] * c;
            if (k == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        return path;
    }

    static Shape star(double cx, double cy, double c) {
        Path2D path = new Path2D.Double();
        for (int k = 0; k < 10; k++) {
            double r = (k % 2 == 0 ? STAR_OUTER : STAR_INNER) * c, a = Math.PI / 5 * k - Math.PI / 2;
            double x = cx + r * Math.cos(a), y = cy + 0.02 * c + r * Math.sin(a);
            if (k == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.closePath();
        return path;
    }

    // Android adaptive icon: a 108dp canvas of which the launcher shows the middle 72dp, and a
    // round mask keeps only a 66dp circle for sure. A 48dp grid keeps its corners inside it.
    static final double CANVAS = 108, ADAPTIVE_GRID = 48;

    static String adaptiveBackground() {
        return """
            <?xml version="1.0" encoding="utf-8"?>
            <!-- Generated by branding/Icons.java -->
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                xmlns:aapt="http://schemas.android.com/aapt"
                android:width="108dp"
                android:height="108dp"
                android:viewportWidth="108"
                android:viewportHeight="108">
                <path android:pathData="M0,0h108v108h-108z">
                    <aapt:attr name="android:fillColor">
                        <gradient
                            android:type="linear"
                            android:startX="18"
                            android:startY="18"
                            android:endX="90"
                            android:endY="90"
                            android:startColor="#FF3D5CFF"
                            android:endColor="#FF6B7FFF" />
                    </aapt:attr>
                </path>
            </vector>
            """;
    }

    static String adaptiveForeground(Ribbon ribbon) {
        StringBuilder xml = new StringBuilder("""
            <?xml version="1.0" encoding="utf-8"?>
            <!-- Generated by branding/Icons.java -->
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="108dp"
                android:height="108dp"
                android:viewportWidth="108"
                android:viewportHeight="108">
            """);
        double s = ADAPTIVE_GRID / GRID, c = CELL * s, r = CELL_CORNER * s;
        for (int i = 0; i < 9; i++) {
            double x = CANVAS / 2 - ADAPTIVE_GRID / 2 + (i % 3) * (CELL + GAP) * s;
            double y = CANVAS / 2 - ADAPTIVE_GRID / 2 + (i / 3) * (CELL + GAP) * s;
            Color color = cellColor(i);
            xml.append(String.format(Locale.ROOT, "    <path android:fillColor=\"#%02X%06X\" android:pathData=\"%s\" />%n",
                color.getAlpha(), color.getRGB() & 0xFFFFFF, roundRect(x, y, c, r)));
            if (i == 4) xml.append(String.format(Locale.ROOT, "    <path android:fillColor=\"#FFFFFFFF\" android:pathData=\"%s\" />%n", pathData(star(x + c / 2, y + c / 2, c))));
            if (i % 3 == 0) {
                xml.append(String.format(Locale.ROOT,
                    "    <path android:strokeColor=\"#FFFFFFFF\" android:strokeWidth=\"%.2f\" android:strokeLineCap=\"round\" android:strokeLineJoin=\"round\" android:pathData=\"%s\" />%n",
                    CHECK_STROKE * c, pathData(check(x + c / 2, y + c / 2, c))));
            }
        }
        if (ribbon != null) { // over the 72dp the launcher shows
            Shape[] sash = sash(ribbon, CANVAS / 2, CANVAS / 2, 72);
            xml.append(String.format(Locale.ROOT, "    <path android:fillColor=\"#FF%06X\" android:pathData=\"%s\" />%n", ribbon.fill().getRGB() & 0xFFFFFF, pathData(sash[0])));
            xml.append(String.format(Locale.ROOT, "    <path android:fillColor=\"#FF%06X\" android:pathData=\"%s\" />%n", ribbon.ink().getRGB() & 0xFFFFFF, pathData(sash[1])));
        }
        return xml.append("</vector>\n").toString();
    }

    static String roundRect(double x, double y, double side, double r) {
        return String.format(Locale.ROOT, "M%.2f,%.2fh%.2fa%.2f,%.2f 0,0 1,%.2f,%.2fv%.2fa%.2f,%.2f 0,0 1,%.2f,%.2fh%.2fa%.2f,%.2f 0,0 1,%.2f,%.2fv%.2fa%.2f,%.2f 0,0 1,%.2f,%.2fz",
            x + r, y, side - 2 * r, r, r, r, r, side - 2 * r, r, r, -r, r, -(side - 2 * r), r, r, -r, -r, -(side - 2 * r), r, r, r, -r);
    }

    static String pathData(Shape shape) {
        StringBuilder d = new StringBuilder();
        double[] p = new double[6];
        for (var it = shape.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(p)) {
                case java.awt.geom.PathIterator.SEG_MOVETO -> d.append(String.format(Locale.ROOT, "M%.2f,%.2f", p[0], p[1]));
                case java.awt.geom.PathIterator.SEG_LINETO -> d.append(String.format(Locale.ROOT, "L%.2f,%.2f", p[0], p[1]));
                case java.awt.geom.PathIterator.SEG_QUADTO -> d.append(String.format(Locale.ROOT, "Q%.2f,%.2f %.2f,%.2f", p[0], p[1], p[2], p[3]));
                case java.awt.geom.PathIterator.SEG_CUBICTO -> d.append(String.format(Locale.ROOT, "C%.2f,%.2f %.2f,%.2f %.2f,%.2f", p[0], p[1], p[2], p[3], p[4], p[5]));
                case java.awt.geom.PathIterator.SEG_CLOSE -> d.append("Z");
                default -> throw new IllegalStateException("Unknown path segment");
            }
        }
        return d.toString();
    }

    static void write(String path, BufferedImage image) throws Exception {
        File file = new File(path);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
    }
}
