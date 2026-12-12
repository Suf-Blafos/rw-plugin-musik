package musik;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Liest die Laenge einer MP3-Datei, indem alle MPEG-Audio-Frames gezaehlt werden (funktioniert fuer CBR und VBR).
 * Dient auch als Pruefung beim Upload: Eine Datei ohne gueltige Frames ist keine MP3.
 * Benutzt keine Rising-World-API.
 */
public final class Mp3Info {

    public final long durationMs;
    public final int frames;
    public final int sampleRate;
    public final int bitrateKbps;   // Durchschnitt

    private Mp3Info(long durationMs, int frames, int sampleRate, int bitrateKbps) {
        this.durationMs = durationMs;
        this.frames = frames;
        this.sampleRate = sampleRate;
        this.bitrateKbps = bitrateKbps;
    }

    private static final int[][] BITRATES = {
            // MPEG1 Layer III
            { 0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, -1 },
            // MPEG2/2.5 Layer III
            { 0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, -1 },
            // MPEG1 Layer II
            { 0, 32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384, -1 },
    };
    private static final int[][] RATES = { { 44100, 48000, 32000 }, { 22050, 24000, 16000 }, { 11025, 12000, 8000 } };

    /** Liest die Datei. Wirft IOException, wenn sie keine brauchbare MP3 ist. */
    public static Mp3Info read(File f) throws IOException {
        long len = f.length();
        if (len < 1024) {
            throw new IOException("Datei zu klein");
        }
        byte[] data;
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            if (len > 200L * 1024 * 1024) {
                throw new IOException("Datei zu gross");
            }
            data = in.readAllBytes();
        }
        return parse(data);
    }

    public static Mp3Info parse(byte[] d) throws IOException {
        int pos = 0;
        // ID3v2-Tag ueberspringen (evtl. mehrere)
        while (pos + 10 <= d.length && d[pos] == 'I' && d[pos + 1] == 'D' && d[pos + 2] == '3') {
            int size = ((d[pos + 6] & 0x7f) << 21) | ((d[pos + 7] & 0x7f) << 14) | ((d[pos + 8] & 0x7f) << 7) | (d[pos + 9] & 0x7f);
            boolean footer = (d[pos + 5] & 0x10) != 0;
            pos += 10 + size + (footer ? 10 : 0);
        }
        int end = d.length;
        if (end >= 128 && d[end - 128] == 'T' && d[end - 127] == 'A' && d[end - 126] == 'G') {
            end -= 128;   // ID3v1
        }
        long samples = 0;
        long bits = 0;
        int frames = 0;
        int rate = 0;
        int misses = 0;
        while (pos + 4 <= end) {
            int h = ((d[pos] & 0xff) << 24) | ((d[pos + 1] & 0xff) << 16) | ((d[pos + 2] & 0xff) << 8) | (d[pos + 3] & 0xff);
            int flen = frameLength(h);
            if (flen <= 0 || pos + flen > end + 4) {
                pos++;
                if (frames == 0 && ++misses > 64 * 1024) {
                    break;                         // am Anfang zu lange nichts gefunden
                }
                continue;
            }
            // Bei den ersten Frames den naechsten Header pruefen (gegen Zufallstreffer)
            if (frames < 3 && pos + flen + 4 <= end) {
                int h2 = ((d[pos + flen] & 0xff) << 24) | ((d[pos + flen + 1] & 0xff) << 16);
                if ((h2 & 0xffe00000) != 0xffe00000) {
                    pos++;
                    continue;
                }
            }
            int ver = (h >> 19) & 3;          // 3 = MPEG1, 2 = MPEG2, 0 = MPEG2.5
            int layer = (h >> 17) & 3;        // 1 = Layer III, 2 = Layer II
            int sr = sampleRate(h);
            int spf = layer == 1 ? (ver == 3 ? 1152 : 576) : 1152;
            if (frames == 0 && isXingOrInfo(d, pos, h, flen)) {
                // Der erste Frame ist ein Info-Frame (enthaelt keine Musik)
                pos += flen;
                continue;
            }
            samples += spf;
            bits += (long) flen * 8;
            rate = sr;
            frames++;
            pos += flen;
        }
        if (frames < 10 || rate == 0) {
            throw new IOException("keine gueltigen MP3-Daten gefunden");
        }
        long ms = samples * 1000L / rate;
        int kbps = (int) (bits / Math.max(1, ms));
        return new Mp3Info(ms, frames, rate, kbps);
    }

    private static boolean isXingOrInfo(byte[] d, int pos, int h, int flen) {
        int lim = Math.min(d.length - 4, pos + Math.min(flen, 64));
        for (int i = pos + 4; i < lim; i++) {
            if ((d[i] == 'X' && d[i + 1] == 'i' && d[i + 2] == 'n' && d[i + 3] == 'g')
                    || (d[i] == 'I' && d[i + 1] == 'n' && d[i + 2] == 'f' && d[i + 3] == 'o')
                    || (d[i] == 'V' && d[i + 1] == 'B' && d[i + 2] == 'R' && d[i + 3] == 'I')) {
                return true;
            }
        }
        return false;
    }

    private static int sampleRate(int h) {
        int ver = (h >> 19) & 3;
        int idx = (h >> 10) & 3;
        if (idx == 3 || ver == 1) {
            return 0;
        }
        int row = ver == 3 ? 0 : (ver == 2 ? 1 : 2);
        return RATES[row][idx];
    }

    /** Laenge eines Frames in Bytes, oder 0, wenn h kein gueltiger Header (Layer II/III) ist. */
    static int frameLength(int h) {
        if ((h & 0xffe00000) != 0xffe00000) {
            return 0;
        }
        int ver = (h >> 19) & 3;
        int layer = (h >> 17) & 3;
        int bri = (h >> 12) & 15;
        int pad = (h >> 9) & 1;
        if (ver == 1 || layer == 0 || layer == 3 || bri == 0 || bri == 15) {
            return 0;              // reserviert, Layer I oder "free format" nicht unterstuetzt
        }
        int sr = sampleRate(h);
        if (sr == 0) {
            return 0;
        }
        int br;
        if (layer == 1) {          // Layer III
            br = BITRATES[ver == 3 ? 0 : 1][bri] * 1000;
            return (ver == 3 ? 144 : 72) * br / sr + pad;
        }
        // Layer II
        br = (ver == 3 ? BITRATES[2][bri] : BITRATES[1][bri]) * 1000;
        return 144 * br / sr + pad;
    }

    /** Titel und Interpret aus den ID3-Tags (v2.2/2.3/2.4, sonst v1). Leere Werte, wenn nichts da ist. */
    public static String[] readTags(File f) {
        String[] r = { "", "" };
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
            byte[] h = new byte[10];
            if (raf.length() >= 10) {
                raf.readFully(h);
                if (h[0] == 'I' && h[1] == 'D' && h[2] == '3') {
                    int ver = h[3];
                    int size = ((h[6] & 0x7f) << 21) | ((h[7] & 0x7f) << 14) | ((h[8] & 0x7f) << 7) | (h[9] & 0x7f);
                    size = (int) Math.min(size, Math.min(raf.length() - 10, 4L * 1024 * 1024));
                    byte[] d = new byte[size];
                    raf.readFully(d);
                    int p = 0;
                    if ((h[5] & 0x40) != 0 && ver >= 3 && size >= 4) {          // erweiterter Header
                        int ext = ver == 4 ? syncsafe(d, 0) : be32(d, 0) + 4;
                        p = Math.max(0, Math.min(size, ext));
                    }
                    while (p + (ver == 2 ? 6 : 10) <= size) {
                        String id;
                        int len;
                        int hl;
                        if (ver == 2) {
                            id = new String(d, p, 3, StandardCharsets.ISO_8859_1);
                            len = ((d[p + 3] & 0xff) << 16) | ((d[p + 4] & 0xff) << 8) | (d[p + 5] & 0xff);
                            hl = 6;
                        } else {
                            id = new String(d, p, 4, StandardCharsets.ISO_8859_1);
                            len = ver == 4 ? syncsafe(d, p + 4) : be32(d, p + 4);
                            hl = 10;
                        }
                        if (id.charAt(0) == 0 || len <= 0 || p + hl + len > size) break;
                        if (id.equals("TIT2") || id.equals("TT2")) r[0] = text(d, p + hl, len);
                        if (id.equals("TPE1") || id.equals("TP1")) r[1] = text(d, p + hl, len);
                        p += hl + len;
                    }
                }
            }
            if ((r[0].isEmpty() || r[1].isEmpty()) && raf.length() >= 128) {    // ID3v1 am Ende
                byte[] t = new byte[128];
                raf.seek(raf.length() - 128);
                raf.readFully(t);
                if (t[0] == 'T' && t[1] == 'A' && t[2] == 'G') {
                    if (r[0].isEmpty()) r[0] = new String(t, 3, 30, StandardCharsets.ISO_8859_1).replace("\0", "").trim();
                    if (r[1].isEmpty()) r[1] = new String(t, 33, 30, StandardCharsets.ISO_8859_1).replace("\0", "").trim();
                }
            }
        } catch (Exception e) {
            // keine Tags
        }
        return r;
    }

    private static int syncsafe(byte[] d, int p) {
        return ((d[p] & 0x7f) << 21) | ((d[p + 1] & 0x7f) << 14) | ((d[p + 2] & 0x7f) << 7) | (d[p + 3] & 0x7f);
    }

    private static int be32(byte[] d, int p) {
        return ((d[p] & 0xff) << 24) | ((d[p + 1] & 0xff) << 16) | ((d[p + 2] & 0xff) << 8) | (d[p + 3] & 0xff);
    }

    private static String text(byte[] d, int p, int len) {
        if (len < 1) return "";
        int enc = d[p];
        java.nio.charset.Charset cs;
        switch (enc) {
            case 1: cs = StandardCharsets.UTF_16; break;
            case 2: cs = StandardCharsets.UTF_16BE; break;
            case 3: cs = StandardCharsets.UTF_8; break;
            default: cs = StandardCharsets.ISO_8859_1; break;
        }
        String s = new String(d, p + 1, len - 1, cs);
        int z = s.indexOf('\0');
        if (z >= 0) s = s.substring(0, z);
        return s.trim();
    }

    public static String format(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }
}
