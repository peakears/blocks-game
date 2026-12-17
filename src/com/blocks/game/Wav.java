package com.blocks.game;

import java.io.*;

/** A 16-bit mono WAV file held in memory, readable as an endless loop. No Android. */
final class Wav {

    final int rate;
    final short[] samples;
    private int pos;

    private Wav(int rate, short[] samples) {
        this.rate = rate;
        this.samples = samples;
    }

    static Wav read(InputStream raw) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
        try {
            in.skipBytes(12);
            int rate = 0;
            while (true) {
                byte[] id = new byte[4];
                in.readFully(id);
                int size = Integer.reverseBytes(in.readInt());
                String name = new String(id, "US-ASCII");
                if (name.equals("data")) {
                    byte[] data = new byte[size];
                    in.readFully(data);
                    short[] out = new short[size / 2];
                    for (int i = 0; i < out.length; i++) out[i] = (short) ((data[2 * i] & 255) |
                        (data[2 * i + 1] << 8));
                    if (rate == 0 || out.length == 0) throw new IOException("bad wav");
                    return new Wav(rate, out);
                }
                byte[] chunk = new byte[size + (size & 1)];
                in.readFully(chunk);
                if (name.equals("fmt ")) rate =
                    (chunk[4] & 255) |
                    ((chunk[5] & 255) << 8) |
                    ((chunk[6] & 255) << 16) |
                    (chunk[7] << 24);
            }
        } finally {
            in.close();
        }
    }

    /** Fills out from the current position, wrapping from the last sample straight to the first. */
    void next(short[] out) {
        for (int done = 0; done < out.length; ) {
            int n = Math.min(out.length - done, samples.length - pos);
            System.arraycopy(samples, pos, out, done, n);
            done += n;
            pos = (pos + n) % samples.length;
        }
    }

    /**
     * Playback buffer size: at least a quarter second, and always a whole number of 16-bit samples
     * (AudioTrack rejects an odd byte count).
     */
    static int bufferBytes(int rate, int min) {
        int bytes = Math.max(min * 3, rate / 2);
        return bytes + (bytes & 1);
    }

    void rewind() {
        pos = 0;
    }
}
