package com.blocks.game;

/** Where one mode's run is kept: the latest save, plus the one before it as a backup. No Android. */
final class SaveSlot {

    interface Store {
        String get(String key);
        void put(String key, String value);
    }

    private final Store store;
    private final String key;
    private final Class<?> type;
    /** True if the last load found a save and could read neither it nor the backup. */
    boolean broken;

    SaveSlot(Store store, String key, Class<?> type) {
        this.store = store;
        this.key = key;
        this.type = type;
    }

    void write(Save save) {
        String current = store.get(key);
        if (Save.decode(current, type) != null) store.put(key + "_backup", current);
        store.put(key, save.encode());
    }

    /** For a run that's over or abandoned. The backup goes too, or the run would come back. */
    void clear() {
        store.put(key, "");
        store.put(key + "_backup", "");
    }

    Save load() {
        broken = false;
        String latest = store.get(key),
            backup = store.get(key + "_backup");
        Save s = Save.decode(latest, type);
        if (s == null) s = Save.decode(backup, type);
        if (s == null && (latest.length() > 0 || backup.length() > 0)) {
            broken = true;
            // set it aside before a new run writes over it, in case a later version can read it
            store.put(key + "_unreadable", latest.length() > 0 ? latest : backup);
            clear();
        }
        return s;
    }
}
