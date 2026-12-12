package musik;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

/**
 * Zeichnet die Anzeigen der Geraete als Bilder (PNG), weil das Spiel keinen Text in der Welt anzeigen kann:
 * - "modern": Wand-Display mit Titel, Interpret, Fortschrittsleiste und Laenge
 * - "lcd":    altmodische Punktmatrix-Anzeige (eigene 5x7-Schrift), lange Texte als Laufschrift (ein Bild je Schritt)
 * - "card":   Titelkarte der Jukebox (Schreibmaschinen-Optik)
 * Benutzt keine Rising-World-API und laesst sich ohne Spiel testen.
 */
final class Display {

    private Display() {
    }

    // ------------------------------------------------------------------ modernes Display

    /** w, h: Groesse der Bildschirmflaeche im Modell (m); bar: {x links, y, Laenge} relativ zur Bildschirmmitte. */
    static byte[] modern(String title, String artist, long durMs, float w, float h, float[] bar) throws Exception {
        int W = 1024, H = Math.max(64, Math.round(1024 * h / Math.max(0.01f, w)));
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            smooth(g);
            g.setPaint(new GradientPaint(0, 0, new Color(10, 18, 38), 0, H, new Color(4, 6, 14)));
            g.fillRect(0, 0, W, H);
            g.setPaint(new RadialGradientPaint(W * 0.25f, H * 0.2f, W * 0.6f, new float[] { 0f, 1f },
                    new Color[] { new Color(40, 80, 160, 90), new Color(0, 0, 0, 0) }));
            g.fillRect(0, 0, W, H);
            float px = W / w;                                   // Pixel je Meter
            int bx0 = bar != null ? Math.round((bar[0] + w / 2) * px) : W / 10;
            int bx1 = bar != null ? Math.round((bar[0] + bar[2] + w / 2) * px) : W * 9 / 10;
            int by = bar != null ? Math.round((h / 2 - bar[1]) * H / h) : H * 4 / 5;
            int left = bx0, right = bx1;

            // Notensymbol
            int iconS = H / 6;
            int iy = H / 9;
            g.setColor(new Color(90, 160, 255));
            drawNote(g, left, iy, iconS);
            // Titel (gross) und Interpret
            String t = title == null || title.isEmpty() ? "?" : title;
            int maxW = right - left;
            Font ft = fit(g, new Font(Font.SANS_SERIF, Font.BOLD, H / 7), t, maxW, H / 14);
            g.setFont(ft);
            FontMetrics fm = g.getFontMetrics();
            String tt = ellipsis(fm, t, maxW);
            int ty = iy + iconS + fm.getAscent() + H / 40;
            g.setColor(Color.WHITE);
            g.drawString(tt, left, ty);
            if (artist != null && !artist.isEmpty()) {
                Font fa = fit(g, new Font(Font.SANS_SERIF, Font.PLAIN, H / 11), artist, maxW, H / 18);
                g.setFont(fa);
                FontMetrics fa2 = g.getFontMetrics();
                g.setColor(new Color(140, 185, 255));
                g.drawString(ellipsis(fa2, artist, maxW), left, ty + fm.getDescent() + fa2.getAscent() + H / 40);
            }
            // Laenge (ohne Fortschrittsleiste: die lief im Spiel nicht genau mit)
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, H / 14));
            FontMetrics fd = g.getFontMetrics();
            g.setColor(new Color(150, 165, 195));
            g.drawString("Duration " + Mp3Info.format(durMs), bx0, by + fd.getAscent() / 2);
        } finally {
            g.dispose();
        }
        return png(img);
    }

    private static void drawNote(Graphics2D g, int x, int y, int s) {
        int r = s / 4;
        g.fillOval(x, y + s - 2 * r, (int) (r * 2.4f), 2 * r);
        g.fillOval(x + s / 2 + r / 2, y + s - 2 * r - s / 6, (int) (r * 2.4f), 2 * r);
        g.setStroke(new BasicStroke(Math.max(2f, s / 14f)));
        int sx1 = x + (int) (r * 2.2f), sx2 = x + s / 2 + r / 2 + (int) (r * 2.2f);
        g.drawLine(sx1, y + s - r, sx1, y + s / 8);
        g.drawLine(sx2, y + s - r - s / 6, sx2, y);
        g.setStroke(new BasicStroke(Math.max(3f, s / 8f)));
        g.drawLine(sx1, y + s / 8, sx2, y);
    }

    // ------------------------------------------------------------------ TV ("Now playing" im Player-Stil)

    /**
     * TV-Bild: Playlist, laufender Titel gross, Interpret, Leiste (der Punkt ist ein bewegtes Teil des Modells),
     * rechts die naechsten Titel. Wird nur beim Titelwechsel neu gezeichnet. next: {Titel, Interpret, Laenge}.
     */
    static byte[] tv(String playlist, String counter, String title, String artist, long durMs, List<String[]> next,
                     float w, float h, float[] bar) throws Exception {
        int W = 1024, H = Math.max(64, Math.round(1024 * h / Math.max(0.01f, w)));
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            smooth(g);
            g.setPaint(new GradientPaint(0, 0, new Color(26, 28, 36), 0, H, new Color(12, 13, 18)));
            g.fillRect(0, 0, W, H);
            Color orange = new Color(217, 140, 51), gold = new Color(217, 191, 140), grey = new Color(160, 165, 175);
            // Orange Linie nicht direkt an der Bildkante: sonst "blutet" sie beim Filtern an den unteren Rand (Kachelung)
            g.setColor(orange);
            g.fillRect(12, 12, W - 24, 5);
            float px = W / w;
            int bx0 = Math.round((bar[0] + w / 2) * px), bx1 = Math.round((bar[0] + bar[2] + w / 2) * px);
            int by = Math.round((h / 2 - bar[1]) * H / h);
            int left = bx0;
            // Kopf: Playlist links, Zaehler rechts
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
            g.setColor(gold);
            g.drawString(ellipsis(g.getFontMetrics(), playlist.toUpperCase(), 520), left, 50);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
            g.setColor(grey);
            if (counter != null && !counter.isEmpty()) g.drawString(counter, W - 40 - g.getFontMetrics().stringWidth(counter), 50);
            // Jetzt laeuft (links, bis zur Liste)
            int listX = 640;
            int maxW = listX - left - 30;
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
            g.setColor(orange);
            g.drawString("NOW PLAYING", left, 112);
            String t = title == null || title.isEmpty() ? "?" : title;
            Font big = new Font(Font.SANS_SERIF, Font.BOLD, 58);
            g.setFont(big);
            FontMetrics fm = g.getFontMetrics();
            List<String> lines = wrap(fm, t, maxW, 2);
            int y = 172;
            g.setColor(Color.WHITE);
            for (String l : lines) {
                g.drawString(l, left, y);
                y += fm.getHeight() - 6;
            }
            if (artist != null && !artist.isEmpty()) {
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 32));
                g.setColor(grey);
                g.drawString(ellipsis(g.getFontMetrics(), artist, maxW), left, y + 18);
            }
            // Laenge (ohne Fortschrittsleiste)
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 24));
            g.setColor(grey);
            g.drawString("Duration " + Mp3Info.format(durMs), left, by + 8);
            // Als naechstes
            if (next != null && !next.isEmpty()) {
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
                g.setColor(orange);
                g.drawString("UP NEXT", listX, 112);
                int ry = 130;
                for (String[] n : next) {
                    if (ry + 56 > H - 20) break;
                    g.setColor(new Color(36, 39, 50));
                    g.fill(new RoundRectangle2D.Float(listX - 12, ry, W - 32 - (listX - 12), 54, 10, 10));
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
                    FontMetrics fd = g.getFontMetrics();
                    int dw = fd.stringWidth(n[2]);
                    g.setColor(grey);
                    g.drawString(n[2], W - 46 - dw, ry + 32);
                    g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 21));
                    g.setColor(new Color(235, 235, 240));
                    g.drawString(ellipsis(g.getFontMetrics(), n[0], W - 46 - dw - listX - 14), listX, ry + 24);
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
                    g.setColor(grey);
                    g.drawString(ellipsis(g.getFontMetrics(), n[1], W - 46 - dw - listX - 14), listX, ry + 46);
                    ry += 62;
                }
            }
        } finally {
            g.dispose();
        }
        return png(img);
    }

    /** Text auf hoechstens maxLines Zeilen umbrechen (letzte Zeile mit "…"). */
    private static List<String> wrap(FontMetrics fm, String s, int maxW, int maxLines) {
        List<String> out = new ArrayList<>();
        String[] words = s.split(" ");
        StringBuilder cur = new StringBuilder();
        int i = 0;
        for (; i < words.length; i++) {
            String tryS = cur.length() == 0 ? words[i] : cur + " " + words[i];
            if (fm.stringWidth(tryS) <= maxW || cur.length() == 0) {
                cur.setLength(0);
                cur.append(tryS);
            } else {
                out.add(cur.toString());
                cur.setLength(0);
                cur.append(words[i]);
                if (out.size() == maxLines - 1) {
                    StringBuilder rest = new StringBuilder(cur);
                    for (int k = i + 1; k < words.length; k++) rest.append(' ').append(words[k]);
                    out.add(ellipsis(fm, rest.toString(), maxW));
                    return out;
                }
            }
        }
        if (cur.length() > 0) out.add(ellipsis(fm, cur.toString(), maxW));
        return out;
    }

    // ------------------------------------------------------------------ Titelkarte (Jukebox)

    static byte[] card(String title, String artist) throws Exception {
        int W = 1024, H = 146;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            smooth(g);
            g.setColor(new Color(245, 236, 208));
            g.fillRect(0, 0, W, H);
            g.setColor(new Color(190, 40, 32));
            g.fillRect(0, 0, W, 8);
            g.fillRect(0, H - 9, W, 9);
            g.fillRect(0, H / 2 - 2, W, 3);
            String t = title == null || title.isEmpty() ? "?" : title;
            String a = artist == null || artist.isEmpty() ? "" : artist;
            Color ink = new Color(30, 28, 40);
            g.setColor(ink);
            Font f1 = fit(g, new Font(Font.MONOSPACED, Font.BOLD, 48), t, W - 60, 22);
            g.setFont(f1);
            FontMetrics m1 = g.getFontMetrics();
            String s1 = ellipsis(m1, t, W - 60);
            g.drawString(s1, (W - m1.stringWidth(s1)) / 2, 8 + (H / 2 - 10 + m1.getAscent() - m1.getDescent()) / 2);
            if (!a.isEmpty()) {
                Font f2 = fit(g, new Font(Font.MONOSPACED, Font.PLAIN, 42), a, W - 60, 20);
                g.setFont(f2);
                FontMetrics m2 = g.getFontMetrics();
                String s2 = ellipsis(m2, a, W - 60);
                g.setColor(new Color(120, 30, 26));
                g.drawString(s2, (W - m2.stringWidth(s2)) / 2, H / 2 + 1 + (H / 2 - 10 + m2.getAscent() - m2.getDescent()) / 2);
            }
        } finally {
            g.dispose();
        }
        return png(img);
    }

    // ------------------------------------------------------------------ LCD (Punktmatrix)

    static final int DOT = 5;               // Pixel je Punkt
    static final int ROWS = 20;             // Punktzeilen: 2 Zeilen zu 7 Punkten + Abstand und Rand

    /** Bilder einer zweizeiligen LCD-Anzeige (Zeile 1 Titel, Zeile 2 Interpret) und die Reihenfolge, in der sie laufen. */
    static final class Lcd {
        final List<byte[]> images = new ArrayList<>();
        int[] seq;
    }

    /**
     * Zeile 1 Titel, Zeile 2 Interpret (ohne Interpret: Laenge). Passt eine Zeile nicht, laeuft sie als Laufschrift
     * durch; erst Zeile 1, dann Zeile 2, mit kurzer Pause am Anfang.
     */
    static Lcd lcd(String title, String artist, long durMs, int chars) throws Exception {
        chars = Math.max(4, chars);
        String l1 = lcdUpper(title == null || title.isBlank() ? "?" : title.trim());
        String l2 = lcdUpper(artist == null || artist.isBlank() ? Mp3Info.format(durMs) : artist.trim());
        Lcd r = new Lcd();
        List<Integer> seq = new ArrayList<>();
        String s1 = fitLine(l1, chars), s2 = fitLine(l2, chars);
        r.images.add(lcdImage(s1, s2, chars));
        int hold = 4;                                    // Schritte Pause am Anfang
        for (int k = 0; k < hold; k++) seq.add(0);
        for (int line = 0; line < 2; line++) {
            String l = line == 0 ? l1 : l2;
            if (l.length() <= chars) continue;
            String loop = l + "    ";
            String twice = loop + loop;
            for (int i = 1; i < loop.length(); i++) {
                String part = twice.substring(i, i + chars);
                r.images.add(line == 0 ? lcdImage(part, s2, chars) : lcdImage(s1, part, chars));
                seq.add(r.images.size() - 1);
            }
            for (int k = 0; k < hold; k++) seq.add(0);
        }
        r.seq = seq.stream().mapToInt(Integer::intValue).toArray();
        return r;
    }

    private static String fitLine(String l, int chars) {
        if (l.length() >= chars) return l.substring(0, chars);
        int pad = (chars - l.length()) / 2;
        return " ".repeat(pad) + l;
    }

    static byte[] lcdImage(String line1, String line2, int chars) throws Exception {
        int cols = chars * 6 + 3;
        int W = cols * DOT, H = ROWS * DOT;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        int bg = rgb(26, 15, 3), off = rgb(48, 30, 7), on = rgb(255, 170, 40);
        boolean[][] lit = new boolean[ROWS][cols];
        String[] lines = { line1, line2 };
        int[] top = { 2, 11 };
        for (int ln = 0; ln < 2; ln++) {
            String s = lines[ln];
            for (int c = 0; c < chars && c < s.length(); c++) {
                int[] gl = glyph(s.charAt(c));
                for (int r = 0; r < 7; r++) {
                    for (int k = 0; k < 5; k++) {
                        if ((gl[r] >> (4 - k) & 1) != 0) lit[top[ln] + r][2 + c * 6 + k] = true;
                    }
                }
            }
        }
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int r = y / DOT, c = x / DOT;
                boolean dot = (x % DOT) < DOT - 1 && (y % DOT) < DOT - 1;
                img.setRGB(x, y, !dot ? bg : (lit[r][c] ? on : off));
            }
        }
        return png(img);
    }

    private static int rgb(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }

    /** Grossbuchstaben fuer die LCD-Schrift; Akzente fallen weg, Umlaute bleiben. */
    static String lcdUpper(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) {
            char u = Character.toUpperCase(ch);
            if (u == 'Ä' || u == 'Ö' || u == 'Ü' || ch == 'ß') {
                b.append(ch == 'ß' ? 'ß' : u);
                continue;
            }
            String n = Normalizer.normalize(String.valueOf(u), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
            char c = n.isEmpty() ? '?' : n.charAt(0);
            b.append(FONT.containsKey(c) ? c : (Character.isWhitespace(c) ? ' ' : '?'));
        }
        return b.toString();
    }

    static int[] glyph(char c) {
        int[] g = FONT.get(c);
        return g != null ? g : FONT.get('?');
    }

    private static final Map<Character, int[]> FONT = new HashMap<>();

    private static void def(char c, String rows) {
        String[] r = rows.split(" ");
        int[] g = new int[7];
        for (int i = 0; i < 7; i++) g[i] = Integer.parseInt(r[i].replace('#', '1').replace('.', '0'), 2);
        FONT.put(c, g);
    }

    static {
        def('A', ".###. #...# #...# ##### #...# #...# #...#");
        def('B', "####. #...# #...# ####. #...# #...# ####.");
        def('C', ".###. #...# #.... #.... #.... #...# .###.");
        def('D', "###.. #..#. #...# #...# #...# #..#. ###..");
        def('E', "##### #.... #.... ####. #.... #.... #####");
        def('F', "##### #.... #.... ####. #.... #.... #....");
        def('G', ".###. #...# #.... #.### #...# #...# .####");
        def('H', "#...# #...# #...# ##### #...# #...# #...#");
        def('I', ".###. ..#.. ..#.. ..#.. ..#.. ..#.. .###.");
        def('J', "..### ...#. ...#. ...#. ...#. #..#. .##..");
        def('K', "#...# #..#. #.#.. ##... #.#.. #..#. #...#");
        def('L', "#.... #.... #.... #.... #.... #.... #####");
        def('M', "#...# ##.## #.#.# #.#.# #...# #...# #...#");
        def('N', "#...# #...# ##..# #.#.# #..## #...# #...#");
        def('O', ".###. #...# #...# #...# #...# #...# .###.");
        def('P', "####. #...# #...# ####. #.... #.... #....");
        def('Q', ".###. #...# #...# #...# #.#.# #..#. .##.#");
        def('R', "####. #...# #...# ####. #.#.. #..#. #...#");
        def('S', ".#### #.... #.... .###. ....# ....# ####.");
        def('T', "##### ..#.. ..#.. ..#.. ..#.. ..#.. ..#..");
        def('U', "#...# #...# #...# #...# #...# #...# .###.");
        def('V', "#...# #...# #...# #...# #...# .#.#. ..#..");
        def('W', "#...# #...# #...# #.#.# #.#.# #.#.# .#.#.");
        def('X', "#...# #...# .#.#. ..#.. .#.#. #...# #...#");
        def('Y', "#...# #...# .#.#. ..#.. ..#.. ..#.. ..#..");
        def('Z', "##### ....# ...#. ..#.. .#... #.... #####");
        def('0', ".###. #...# #..## #.#.# ##..# #...# .###.");
        def('1', "..#.. .##.. ..#.. ..#.. ..#.. ..#.. .###.");
        def('2', ".###. #...# ....# ...#. ..#.. .#... #####");
        def('3', "##### ...#. ..#.. ...#. ....# #...# .###.");
        def('4', "...#. ..##. .#.#. #..#. ##### ...#. ...#.");
        def('5', "##### #.... ####. ....# ....# #...# .###.");
        def('6', "..##. .#... #.... ####. #...# #...# .###.");
        def('7', "##### ....# ...#. ..#.. .#... .#... .#...");
        def('8', ".###. #...# #...# .###. #...# #...# .###.");
        def('9', ".###. #...# #...# .#### ....# ...#. .##..");
        def('Ä', ".#.#. ..... .###. #...# ##### #...# #...#");
        def('Ö', ".#.#. ..... .###. #...# #...# #...# .###.");
        def('Ü', ".#.#. ..... #...# #...# #...# #...# .###.");
        def('ß', ".##.. #..#. #..#. #.##. #...# #...# #.##.");
        def(' ', "..... ..... ..... ..... ..... ..... .....");
        def('.', "..... ..... ..... ..... ..... .##.. .##..");
        def(',', "..... ..... ..... ..... .##.. ..#.. .#...");
        def('-', "..... ..... ..... ##### ..... ..... .....");
        def('_', "..... ..... ..... ..... ..... ..... #####");
        def('\'', "..#.. ..#.. .#... ..... ..... ..... .....");
        def('"', ".#.#. .#.#. ..... ..... ..... ..... .....");
        def('!', "..#.. ..#.. ..#.. ..#.. ..#.. ..... ..#..");
        def('?', ".###. #...# ....# ...#. ..#.. ..... ..#..");
        def(':', "..... .##.. .##.. ..... .##.. .##.. .....");
        def('&', ".##.. #..#. #.#.. .#... #.#.# #..#. .##.#");
        def('(', "...#. ..#.. .#... .#... .#... ..#.. ...#.");
        def(')', ".#... ..#.. ...#. ...#. ...#. ..#.. .#...");
        def('/', "..... ....# ...#. ..#.. .#... #.... .....");
        def('+', "..... ..#.. ..#.. ##### ..#.. ..#.. .....");
        def('#', ".#.#. .#.#. ##### .#.#. ##### .#.#. .#.#.");
        def('*', "..... ..#.. #.#.# .###. #.#.# ..#.. .....");
        def('%', "##... ##..# ...#. ..#.. .#... #..## ...##");
    }

    // ------------------------------------------------------------------ Hilfen

    private static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    /** Schrift verkleinern, bis der Text passt (nicht kleiner als minSize). */
    private static Font fit(Graphics2D g, Font f, String s, int maxW, int minSize) {
        Font cur = f;
        while (cur.getSize() > minSize && g.getFontMetrics(cur).stringWidth(s) > maxW) {
            cur = cur.deriveFont((float) (cur.getSize() - 2));
        }
        return cur;
    }

    private static String ellipsis(FontMetrics fm, String s, int maxW) {
        if (fm.stringWidth(s) <= maxW) return s;
        String e = "…";
        int n = s.length();
        while (n > 1 && fm.stringWidth(s.substring(0, n) + e) > maxW) n--;
        return s.substring(0, n).trim() + e;
    }

    private static byte[] png(BufferedImage img) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
