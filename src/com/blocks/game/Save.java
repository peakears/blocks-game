package com.blocks.game;

import java.io.*;

/** A run in progress, as a string that fits in SharedPreferences. No Android. */
final class Save implements Serializable {

    private static final long serialVersionUID = 1;

    final Serializable run;
    final boolean mother, gift, intro;

    Save(Serializable run, boolean mother, boolean gift, boolean intro) {
        this.run = run;
        this.mother = mother;
        this.gift = gift;
        this.intro = intro;
    }

    String encode() {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ObjectOutputStream out = new ObjectOutputStream(bytes);
            out.writeObject(this);
            out.close();
            StringBuilder s = new StringBuilder();
            for (byte b : bytes.toByteArray())
                s.append(Character.forDigit((b >> 4) & 15, 16)).append(
                    Character.forDigit(b & 15, 16)
                );
            return s.toString();
        } catch (IOException e) {
            return null;
        }
    }

    /** Null if there is no save, or it can't be read (corrupt, or from an incompatible version). */
    static Save decode(String s, Class<?> runType) {
        if (s == null || s.length() == 0 || s.length() % 2 != 0) return null;
        try {
            byte[] bytes = new byte[s.length() / 2];
            for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) ((Character.digit(
                s.charAt(2 * i),
                16
            ) <<
                4) |
                Character.digit(s.charAt(2 * i + 1), 16));
            Object o = new ObjectInputStream(new ByteArrayInputStream(bytes)).readObject();
            if (!(o instanceof Save)) return null;
            Save save = (Save) o;
            return runType.isInstance(save.run) ? save : null;
        } catch (IOException e) {
            return null;
        } catch (ClassNotFoundException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
