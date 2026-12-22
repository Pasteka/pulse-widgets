package fr.pulse.widgets;

import android.annotation.TargetApi;
import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.os.health.SystemHealthManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

/**
 * Estimation de l'occupation du processeur.
 *
 * Android interdit aux applis la lecture de /proc/stat depuis la version 8.
 * Trois sources de remplacement, sans permission, testables dans l'appli :
 *  - « veille des cœurs » : temps passé par chaque cœur en sommeil (/sys/.../cpuidle) ;
 *  - « fréquences » : fréquence actuelle de chaque groupe de cœurs par rapport à sa plage ;
 *  - « API Android 16 » : marge CPU estimée par le système (getCpuHeadroom).
 */
final class CpuProbe {
    static final class Result {
        final int pct;
        final String source;

        Result(int pct, String source) {
            this.pct = pct;
            this.source = source;
        }
    }

    private static final String CPU = "/sys/devices/system/cpu/";

    private CpuProbe() {}

    static Result measure(Context c, String method) {
        switch (method) {
            case Prefs.CPU_IDLE:
                return idle();
            case Prefs.CPU_FREQ:
                return freq();
            case Prefs.CPU_HEADROOM:
                return headroom(c);
            default:
                Result r = idle();
                if (r != null) return r;
                r = freq();
                if (r != null) return r;
                return headroom(c);
        }
    }

    // ---------- Veille des cœurs ----------

    /** Temps de veille cumulé (µs) par cœur, ou null si illisible. */
    private static long[] idlePerCore(int n) {
        long[] out = new long[n];
        boolean any = false;
        for (int i = 0; i < n; i++) {
            long total = 0;
            for (int j = 0; j < 16; j++) {
                String p = CPU + "cpu" + i + "/cpuidle/state" + j + "/time";
                if (!new File(p).exists()) break;
                try {
                    total += readLong(p);
                    any = true;
                } catch (Exception e) {
                    return null;
                }
            }
            out[i] = total;
        }
        return any ? out : null;
    }

    static Result idle() {
        int n = cpuCount();
        long[] a = idlePerCore(n);
        long t0 = SystemClock.elapsedRealtimeNanos();
        if (a == null) return null;
        SystemClock.sleep(1000);
        long[] b = idlePerCore(n);
        long t1 = SystemClock.elapsedRealtimeNanos();
        if (b == null) return null;

        double wallUs = (t1 - t0) / 1000.0;
        double busySum = 0;
        for (int i = 0; i < n; i++) {
            long d = b[i] - a[i];
            double busy;
            if (d <= 0) {
                // Le compteur ne bouge qu'à la sortie de veille : un cœur endormi toute la seconde
                // ne montre rien. On regarde sa fréquence pour trancher entre « dort » et « occupé ».
                busy = atMinFreq(i) ? 0 : 1;
            } else {
                busy = 1.0 - Math.min(1.0, d / wallUs);
            }
            busySum += busy;
        }
        return new Result(clamp(busySum / n * 100), "veille des cœurs");
    }

    private static boolean atMinFreq(int cpu) {
        try {
            long cur = readLong(CPU + "cpu" + cpu + "/cpufreq/scaling_cur_freq");
            long min = readLong(CPU + "cpu" + cpu + "/cpufreq/cpuinfo_min_freq");
            return cur <= min * 1.05;
        } catch (Exception e) {
            return true;
        }
    }

    // ---------- Fréquences ----------

    /** Moyenne, pondérée par le nombre de cœurs, de (fréquence − min) / (max − min). */
    private static double freqOnce() throws IOException {
        File dir = new File(CPU + "cpufreq");
        String[] names = dir.list();
        double sum = 0;
        int cores = 0;
        if (names != null) {
            for (String name : names) {
                if (!name.startsWith("policy")) continue;
                String base = CPU + "cpufreq/" + name + "/";
                long cur = readLong(base + "scaling_cur_freq");
                long min = readLong(base + "cpuinfo_min_freq");
                long max = readLong(base + "cpuinfo_max_freq");
                int k = countCpus(readLine(base + "related_cpus"));
                if (max > min) {
                    sum += k * Math.max(0, Math.min(1, (cur - min) / (double) (max - min)));
                    cores += k;
                }
            }
        }
        if (cores == 0) {
            // Répertoire non listable : on lit cœur par cœur.
            int n = cpuCount();
            for (int i = 0; i < n; i++) {
                String base = CPU + "cpu" + i + "/cpufreq/";
                long cur = readLong(base + "scaling_cur_freq");
                long min = readLong(base + "cpuinfo_min_freq");
                long max = readLong(base + "cpuinfo_max_freq");
                if (max > min) {
                    sum += Math.max(0, Math.min(1, (cur - min) / (double) (max - min)));
                    cores++;
                }
            }
        }
        if (cores == 0) throw new IOException("aucune fréquence lisible");
        return sum / cores;
    }

    static Result freq() {
        try {
            double total = 0;
            int samples = 5;
            for (int i = 0; i < samples; i++) {
                total += freqOnce();
                if (i < samples - 1) SystemClock.sleep(200);
            }
            return new Result(clamp(total / samples * 100), "fréquences");
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- Détail par cœur ----------

    static final class Cores {
        final float[] ratios;   // 0..1 par cœur, dans la plage de fréquences du cœur
        final float peakGhz;    // fréquence la plus haute du moment

        Cores(float[] ratios, float peakGhz) {
            this.ratios = ratios;
            this.peakGhz = peakGhz;
        }
    }

    static Cores cores() {
        int n = Math.min(16, cpuCount());
        float[] r = new float[n];
        long peak = 0;
        int ok = 0;
        for (int i = 0; i < n; i++) {
            String base = CPU + "cpu" + i + "/cpufreq/";
            try {
                long cur = readLong(base + "scaling_cur_freq");
                long min = readLong(base + "cpuinfo_min_freq");
                long max = readLong(base + "cpuinfo_max_freq");
                r[i] = max > min ? (float) Math.max(0, Math.min(1, (cur - min) / (double) (max - min))) : 0f;
                peak = Math.max(peak, cur);
                ok++;
            } catch (Exception e) {
                r[i] = 0f;
            }
        }
        return ok == 0 ? null : new Cores(r, peak / 1_000_000f);
    }

    // ---------- API Android 16 ----------

    static Result headroom(Context c) {
        if (Build.VERSION.SDK_INT < 36) return null;
        return headroom36(c);
    }

    @TargetApi(36)
    private static Result headroom36(Context c) {
        try {
            SystemHealthManager shm = c.getSystemService(SystemHealthManager.class);
            if (shm == null) return null;
            float h = shm.getCpuHeadroom(null);
            if (Float.isNaN(h)) return null;
            return new Result(clamp(100 - h), "API Android 16");
        } catch (Throwable t) {
            return null;
        }
    }

    // ---------- Outils ----------

    static int cpuCount() {
        try {
            return countCpus(readLine(CPU + "possible"));
        } catch (Exception e) {
            return Runtime.getRuntime().availableProcessors();
        }
    }

    /** "0-7" → 8 ; "0-3 4 5" ou "0,1,2" → décompte. */
    static int countCpus(String spec) {
        int n = 0;
        for (String part : spec.trim().split("[ ,]+")) {
            if (part.isEmpty()) continue;
            int dash = part.indexOf('-');
            if (dash > 0) {
                n += Integer.parseInt(part.substring(dash + 1)) - Integer.parseInt(part.substring(0, dash)) + 1;
            } else {
                n++;
            }
        }
        return Math.max(1, n);
    }

    static String readLine(String path) throws IOException {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) {
            String l = r.readLine();
            if (l == null) throw new IOException("vide : " + path);
            return l.trim();
        }
    }

    static long readLong(String path) throws IOException {
        return Long.parseLong(readLine(path));
    }

    private static int clamp(double pct) {
        return (int) Math.round(Math.max(0, Math.min(100, pct)));
    }
}
