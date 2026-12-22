package musik;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Takt-Analyse einer MP3-Datei fuer die Lichtshow (Discokugel), ohne die Datei zu dekodieren.
 *
 * Jeder MP3-Rahmen traegt in seinen Kopfdaten ("Side Info") je Granule (576 Samples, ~13 ms) eine grobe
 * Lautstaerkeangabe (global_gain, 1,5-dB-Stufen) und die Anzahl Bits (part2_3_length). Daraus entstehen:
 *  - eine Anschlagskurve (Anstieg der Lautstaerke, plus etwas "Bitbedarf" fuer Anschlaege),
 *  - das Tempo (Autokorrelation, bevorzugt um 120 BPM),
 *  - die Lage der Schlaege (Schlagverfolgung nach Ellis 2007: folgt dem Tempo und rastet auf Anschlaege ein),
 *  - ein Lautstaerkeverlauf in 0,25-s-Schritten (0..1) fuer die Helligkeit.
 * Getestet gegen eine volle Analyse mit dekodiertem Ton: Rock/Pop/Dance 90-99 % Treffer (+-70 ms).
 * Benutzt keine Rising-World-API.
 */
public final class Beat {

    static final int VERSION = 1;
    /** Feste Verzoegerung der Methode gegenueber dem Ton (MP3-Kodierung), wird abgezogen. */
    static final double OFFSET_S = 0.028;
    /** Schritt des Lautstaerkeverlaufs in Sekunden. */
    static final double LOUD_STEP_S = 0.25;

    public final float bpm;
    public final float confidence;     // ~1,5 = kein klarer Takt, ab ~2,5 brauchbar, 4+ sehr klar
    public final int[] beatsMs;        // Zeitpunkte der Schlaege im Titel (ms)
    public final byte[] loud;          // Lautstaerke 0..100 je LOUD_STEP_S

    Beat(float bpm, float confidence, int[] beatsMs, byte[] loud) {
        this.bpm = bpm;
        this.confidence = confidence;
        this.beatsMs = beatsMs;
        this.loud = loud;
    }

    /** Takt brauchbar fuer "Im Takt" (sonst nur Lautstaerke)? */
    boolean clear() {
        return confidence >= 2.5f && beatsMs.length > 8;
    }

    /** Index des letzten Schlags bis posMs (-1 = noch keiner). */
    int beatIndexAt(long posMs) {
        int lo = 0, hi = beatsMs.length - 1, r = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (beatsMs[mid] <= posMs) {
                r = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return r;
    }

    /** Lautstaerke 0..1 an der Stelle posMs. */
    float loudAt(long posMs) {
        if (loud.length == 0) return 0.6f;
        int i = (int) Math.max(0, Math.min(loud.length - 1, posMs / (LOUD_STEP_S * 1000)));
        return loud[i] / 100f;
    }

    // ------------------------------------------------------------------ Analyse

    public static Beat analyze(File f) throws IOException {
        byte[] d = Files.readAllBytes(f.toPath());
        return analyze(d);
    }

    public static Beat analyze(byte[] b) throws IOException {
        List<double[]> gr = new ArrayList<>();          // je Granule {gain, bits}
        int sr = readGranules(b, gr);
        if (gr.size() < 200 || sr <= 0) throw new IOException("zu kurz oder keine MP3");
        int n = gr.size();
        double rate = sr / 576.0;
        double[] g = new double[n], p = new double[n];
        for (int i = 0; i < n; i++) {
            g[i] = gr.get(i)[0];
            p[i] = gr.get(i)[1];
        }
        // Anschlagskurve: Anstieg der (leicht geglaetteten) Lautstaerke + 0,2 * normierter Anstieg des Bitbedarfs
        double[] gs = movavg(g, 5);
        double[] dp = new double[n];
        for (int i = 0; i < n; i++) dp[i] = p[i] - p[Math.max(0, i - 1)];
        double[] dpn = sub(dp, movavg(dp, 64));
        double sd = std(dpn) + 1e-9;
        double[] env = new double[n];
        for (int i = 0; i < n; i++) {
            double dg = gs[i] - gs[Math.max(0, i - 1)];
            env[i] = Math.max(0, dg) + 0.2 * Math.max(0, dpn[i] / sd);
        }
        double[] tc = tempo(env, rate);
        double period = tc[0];
        int[] beats = track(env, rate, period);
        int[] ms = new int[beats.length];
        int k = 0;
        for (int bi : beats) {
            double t = bi / rate - OFFSET_S;
            if (t >= 0) ms[k++] = (int) Math.round(t * 1000);
        }
        int[] beatsMs = java.util.Arrays.copyOf(ms, k);
        // Lautstaerkeverlauf: global_gain je 0,25 s gemittelt, auf 5.-95. Perzentil normiert
        int per = (int) Math.max(1, Math.round(rate * LOUD_STEP_S));
        int steps = n / per;
        double[] lv = new double[steps];
        for (int s = 0; s < steps; s++) {
            double sum = 0;
            for (int i = s * per; i < (s + 1) * per; i++) sum += g[i];
            lv[s] = sum / per;
        }
        double[] sorted = lv.clone();
        java.util.Arrays.sort(sorted);
        double lo = steps > 0 ? sorted[(int) (steps * 0.05)] : 0, hi = steps > 0 ? sorted[Math.min(steps - 1, (int) (steps * 0.95))] : 1;
        byte[] loud = new byte[steps];
        for (int s = 0; s < steps; s++) {
            double v = hi > lo ? (lv[s] - lo) / (hi - lo) : 0.6;
            loud[s] = (byte) Math.round(Math.max(0, Math.min(1, v)) * 100);
        }
        return new Beat((float) (60.0 / period), (float) tc[1], beatsMs, loud);
    }

    private static final int[][] BR = {
            { 0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320 },
            { 0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160 } };
    private static final int[][] SR = { { 11025, 12000, 8000 }, null, { 22050, 24000, 16000 }, { 44100, 48000, 32000 } };

    /** Liest je Granule global_gain und part2_3_length (Mittel ueber die Kanaele). Liefert die Abtastrate. */
    static int readGranules(byte[] b, List<double[]> out) {
        int i = 0, rate = 0;
        if (b.length > 10 && b[0] == 'I' && b[1] == 'D' && b[2] == '3') {
            i = 10 + (((b[6] & 0x7f) << 21) | ((b[7] & 0x7f) << 14) | ((b[8] & 0x7f) << 7) | (b[9] & 0x7f));
        }
        while (i + 40 < b.length) {
            if ((b[i] & 0xFF) != 0xFF || (b[i + 1] & 0xE0) != 0xE0) {
                i++;
                continue;
            }
            int ver = (b[i + 1] >> 3) & 3, lay = (b[i + 1] >> 1) & 3, prot = b[i + 1] & 1;
            int bri = (b[i + 2] >> 4) & 15, sri = (b[i + 2] >> 2) & 3, pad = (b[i + 2] >> 1) & 1, mode = (b[i + 3] >> 6) & 3;
            if (ver == 1 || lay != 1 || bri == 0 || bri == 15 || sri == 3) {
                i++;
                continue;
            }
            boolean mpeg1 = ver == 3;
            int sr = SR[ver][sri];
            int br = BR[mpeg1 ? 0 : 1][bri] * 1000;
            int flen = (mpeg1 ? 144 * br / sr : 72 * br / sr) + pad;
            if (flen < 24) {
                i++;
                continue;
            }
            if (rate == 0) rate = sr;
            int nch = mode == 3 ? 1 : 2, ngr = mpeg1 ? 2 : 1;
            Bits bs = new Bits(b, i + 4 + (prot == 0 ? 2 : 0));
            if (mpeg1) {
                bs.r(9);
                bs.r(nch == 1 ? 5 : 3);
                bs.r(4 * nch);
            } else {
                bs.r(8);
                bs.r(nch == 1 ? 1 : 2);
            }
            for (int gi = 0; gi < ngr; gi++) {
                double gg = 0, pp = 0;
                for (int c = 0; c < nch; c++) {
                    int a = bs.r(12);
                    bs.r(9);
                    int gl = bs.r(8);
                    bs.r(mpeg1 ? 4 : 9);
                    if (bs.r(1) == 1) {
                        bs.r(2);
                        bs.r(1);
                        bs.r(10);
                        bs.r(9);
                    } else {
                        bs.r(15);
                        bs.r(7);
                    }
                    bs.r(mpeg1 ? 3 : 2);
                    gg += gl;
                    pp += a;
                }
                out.add(new double[] { gg / nch, pp / nch });
            }
            i += flen;
        }
        return rate;
    }

    private static final class Bits {
        final byte[] b;
        int p;

        Bits(byte[] b, int pos) {
            this.b = b;
            this.p = pos * 8;
        }

        int r(int n) {
            int v = 0;
            for (int k = 0; k < n; k++) {
                int byteIdx = p >> 3;
                int bit = byteIdx < b.length ? (b[byteIdx] >> (7 - (p & 7))) & 1 : 0;
                v = (v << 1) | bit;
                p++;
            }
            return v;
        }
    }

    /** Gleitender Mittelwert wie numpy.convolve(v, ones(N)/N, 'same') (Rand mit Nullen). */
    static double[] movavg(double[] v, int nWin) {
        int n = v.length;
        double[] out = new double[n];
        int before = nWin / 2, after = (nWin - 1) / 2;
        double[] pre = new double[n + 1];
        for (int i = 0; i < n; i++) pre[i + 1] = pre[i] + v[i];
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - before), e = Math.min(n - 1, i + after);
            out[i] = (pre[e + 1] - pre[a]) / nWin;
        }
        return out;
    }

    private static double[] sub(double[] a, double[] b) {
        double[] r = new double[a.length];
        for (int i = 0; i < a.length; i++) r[i] = a[i] - b[i];
        return r;
    }

    private static double std(double[] v) {
        double m = 0;
        for (double x : v) m += x;
        m /= v.length;
        double s = 0;
        for (double x : v) s += (x - m) * (x - m);
        return Math.sqrt(s / v.length);
    }

    private static double[] detrend(double[] env, double rate) {
        double[] e = sub(env, movavg(env, (int) rate));
        for (int i = 0; i < e.length; i++) e[i] = Math.max(0, e[i]);
        return e;
    }

    /** Tempo per Autokorrelation (60-190 BPM, Bevorzugung um 120). Liefert {Periode in s, Sicherheit}. */
    static double[] tempo(double[] env, double rate) {
        double[] e = detrend(env, rate);
        int n = e.length;
        int maxLag = (int) Math.ceil(rate * 60 / 60.0) + 2;
        double[] ac = new double[maxLag + 1];
        for (int lag = 0; lag <= maxLag; lag++) {
            double s = 0;
            for (int t = 0; t + lag < n; t++) s += e[t] * e[t + lag];
            ac[lag] = s;
        }
        double[] score = new double[maxLag + 1];
        int best = -1;
        for (int lag = 1; lag <= maxLag; lag++) {
            double bpm = 60 * rate / lag;
            if (bpm < 60 || bpm > 190) continue;
            double l2 = Math.log(bpm / 120) / Math.log(2);
            score[lag] = ac[lag] * Math.exp(-0.5 * l2 * l2);
            if (best < 0 || score[lag] > score[best]) best = lag;
        }
        if (best < 0) return new double[] { 0.5, 0 };
        double lf = best;
        if (best >= 1 && best < maxLag) {
            double a = score[best - 1], bb = score[best], c = score[best + 1];
            double den = a - 2 * bb + c;
            if (Math.abs(den) > 1e-12) lf = best + 0.5 * (a - c) / den;
        }
        // Sicherheit: wie deutlich ragt die Autokorrelation beim Tempo aus dem Bereich 60-190 BPM heraus
        int lo = (int) (rate * 60 / 190), hi = (int) (rate * 60 / 60);
        double[] seg = new double[Math.max(1, hi - lo)];
        for (int i = 0; i < seg.length; i++) seg[i] = ac[Math.min(maxLag, lo + i)] / (ac[0] + 1e-12);
        double[] ss = seg.clone();
        java.util.Arrays.sort(ss);
        double med = ss[ss.length / 2];
        double conf = (ac[Math.min(maxLag, (int) Math.round(lf))] / (ac[0] + 1e-12) - med) / (std(seg) + 1e-9);
        return new double[] { lf / rate, conf };
    }

    /** Schlagverfolgung (dynamische Programmierung, Ellis 2007). Liefert Granule-Indizes der Schlaege. */
    static int[] track(double[] env, double rate, double period) {
        double[] e = detrend(env, rate);
        double sd = std(e) + 1e-9;
        for (int i = 0; i < e.length; i++) e[i] /= sd;
        int n = e.length;
        double pp = period * rate;
        int lo = (int) Math.round(-2 * pp), hi = (int) Math.round(-pp / 2);
        int no = hi - lo + 1;
        double[] pen = new double[no];
        for (int k = 0; k < no; k++) {
            double r = Math.log(-(lo + k) / pp);
            pen[k] = -100.0 * r * r;
        }
        double[] score = e.clone();
        int[] back = new int[n];
        java.util.Arrays.fill(back, -1);
        for (int i = 0; i < n; i++) {
            double bestV = Double.NEGATIVE_INFINITY;
            int bestJ = -1;
            for (int k = 0; k < no; k++) {
                int j = i + lo + k;
                if (j < 0) continue;
                double v = score[j] + pen[k];
                if (v > bestV) {
                    bestV = v;
                    bestJ = j;
                }
            }
            if (bestJ >= 0) {
                score[i] = e[i] + bestV;
                back[i] = bestJ;
            }
        }
        int last = Math.max(1, (int) pp);
        int i = n - 1;
        double bv = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < last && n - 1 - k >= 0; k++) {
            if (score[n - 1 - k] > bv) {
                bv = score[n - 1 - k];
                i = n - 1 - k;
            }
        }
        List<Integer> bl = new ArrayList<>();
        while (i >= 0) {
            bl.add(i);
            i = back[i];
        }
        int[] r = new int[bl.size()];
        for (int k = 0; k < r.length; k++) r[k] = bl.get(r.length - 1 - k);
        return r;
    }

    // ------------------------------------------------------------------ Speichern

    String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append(VERSION).append('|').append(bpm).append('|').append(confidence).append('\n');
        for (int k = 0; k < beatsMs.length; k++) sb.append(k == 0 ? "" : ",").append(beatsMs[k]);
        sb.append('\n');
        for (int k = 0; k < loud.length; k++) sb.append(k == 0 ? "" : ",").append(loud[k]);
        sb.append('\n');
        return sb.toString();
    }

    static Beat parse(String s) {
        try {
            String[] l = s.split("\n", -1);
            String[] h = l[0].split("\\|");
            if (Integer.parseInt(h[0].trim()) != VERSION) return null;
            int[] beats = l[1].isEmpty() ? new int[0] : java.util.Arrays.stream(l[1].split(",")).mapToInt(Integer::parseInt).toArray();
            String[] ls = l[2].isEmpty() ? new String[0] : l[2].split(",");
            byte[] loud = new byte[ls.length];
            for (int k = 0; k < ls.length; k++) loud[k] = Byte.parseByte(ls[k].trim());
            return new Beat(Float.parseFloat(h[1]), Float.parseFloat(h[2]), beats, loud);
        } catch (Exception e) {
            return null;
        }
    }

    void save(File f) throws IOException {
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), serialize().getBytes(StandardCharsets.US_ASCII));
    }

    static Beat load(File f) {
        try {
            return f.isFile() ? parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.US_ASCII)) : null;
        } catch (IOException e) {
            return null;
        }
    }
}
