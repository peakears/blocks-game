package com.blocks.game;

import java.util.*;

/**
 * A run in progress, stored as versioned JSON. No Android.
 *
 * <p>Changing what's saved, once a release is out:
 *
 * <ul>
 *   <li>Adding a field: read it with a default. Nothing else to do.
 *   <li>Renaming or restructuring a field: bump VERSION and add a step to migrate().
 *   <li>Every release keeps a sample save in test/fixtures/saves, and SaveTest loads all of them.
 * </ul>
 */
final class Save {

    static final int VERSION = 1;

    /** A Rogue or a Lab. */
    final Object run;
    final boolean mother, gift, intro;

    Save(Object run, boolean mother, boolean gift, boolean intro) {
        this.run = run;
        this.mother = mother;
        this.gift = gift;
        this.intro = intro;
    }

    String encode() {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("version", VERSION);
        if (run instanceof Rogue) {
            m.put("mode", "tower");
            ((Rogue) run).write(m);
        } else {
            m.put("mode", "lab");
            ((Lab) run).write(m);
        }
        m.put("mother", mother);
        m.put("gift", gift);
        m.put("intro", intro);
        return Json.write(m);
    }

    /** Null if there is no save, or it can't be read. */
    static Save decode(String s, Class<?> runType) {
        if (s == null || s.length() == 0) return null;
        try {
            Map<String, Object> m = Read.map(Json.parse(s));
            int version = Read.num(m, "version", -1);
            if (version < 1 || version > VERSION) return null;
            migrate(m, version);
            Object run;
            String mode = Read.str(m, "mode", "");
            if (mode.equals("tower") && runType == Rogue.class) run = Rogue.read(m);
            else if (mode.equals("lab") && runType == Lab.class) run = Lab.read(m);
            else return null;
            return new Save(
                run,
                Read.bool(m, "mother", false),
                Read.bool(m, "gift", false),
                Read.bool(m, "intro", false)
            );
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Brings a save written by an older version up to date, one version at a time. */
    static void migrate(Map<String, Object> m, int from) {
        // Version 1 is the first. When there's a 2: if (from < 2) { ...change m from 1 to 2... }
    }

    /** Typed reads with defaults, plus the few shapes both modes share. */
    static final class Read {

        static final String CELLS = ".IOTSZJLG";

        @SuppressWarnings("unchecked")
        static Map<String, Object> map(Object o) {
            if (!(o instanceof Map)) throw new IllegalArgumentException("expected an object");
            return (Map<String, Object>) o;
        }

        static List<?> list(Map<String, Object> m, String k) {
            Object o = m.get(k);
            if (o == null) return Collections.emptyList();
            return (List<?>) o;
        }

        static int num(Map<String, Object> m, String k, int or) {
            Object o = m.get(k);
            return o == null ? or : ((Number) o).intValue();
        }

        static long big(Map<String, Object> m, String k, long or) {
            Object o = m.get(k);
            return o == null ? or : ((Number) o).longValue();
        }

        static float dec(Map<String, Object> m, String k, float or) {
            Object o = m.get(k);
            return o == null ? or : ((Number) o).floatValue();
        }

        static boolean bool(Map<String, Object> m, String k, boolean or) {
            Object o = m.get(k);
            return o == null ? or : (Boolean) o;
        }

        static String str(Map<String, Object> m, String k, String or) {
            Object o = m.get(k);
            return o == null ? or : (String) o;
        }

        /** The index of a saved name in names, for things saved by name. */
        static int name(String[] names, Map<String, Object> m, String k, int or) {
            Object o = m.get(k);
            if (o == null) return or;
            int i = Arrays.asList(names).indexOf(o);
            if (i < 0) throw new IllegalArgumentException("unknown " + k + ": " + o);
            return i;
        }

        static List<String> board(int[][] b) {
            List<String> rows = new ArrayList<String>();
            for (int[] row : b) {
                StringBuilder s = new StringBuilder();
                for (int v : row) s.append(CELLS.charAt(v));
                rows.add(s.toString());
            }
            return rows;
        }

        static int[][] board(Map<String, Object> m, String k, int h, int w) {
            List<?> rows = list(m, k);
            if (rows.size() != h) throw new IllegalArgumentException(k + " has the wrong height");
            int[][] b = new int[h][w];
            for (int y = 0; y < h; y++) {
                String row = (String) rows.get(y);
                if (row.length() != w) throw new IllegalArgumentException(
                    k + " has the wrong width"
                );
                for (int x = 0; x < w; x++) {
                    b[y][x] = CELLS.indexOf(row.charAt(x));
                    if (b[y][x] < 0) throw new IllegalArgumentException("unknown cell in " + k);
                }
            }
            return b;
        }
    }
}
