package com.blocks.game;

import static org.junit.Assert.*;

import java.io.*;
import org.junit.Test;

public class WavTest {

    static final String[] TRACKS = {
        "music",
        "music_irish",
        "music_funk",
        "music_grieg",
        "music_box",
        "music_lofi",
        "music_metal",
        "music_xmas",
        "music_home",
    };

    @Test
    public void everyMusicTrackLoads() throws IOException {
        for (String name : TRACKS) {
            Wav w = Wav.read(new FileInputStream("res/raw/" + name + ".wav"));
            assertTrue(name, w.rate >= 8000);
            assertTrue(name, w.samples.length > w.rate);
        }
    }

    @Test
    public void theLastSampleIsFollowedByTheFirst() throws IOException {
        Wav w = Wav.read(new FileInputStream("res/raw/music.wav"));
        short[] out = new short[w.samples.length + 100];
        w.next(out);
        for (int i = 0; i < out.length; i++) assertEquals(w.samples[i % w.samples.length], out[i]);
    }

    @Test
    public void everyTrackGetsAnEvenBufferSize() throws IOException {
        assertEquals(11026, Wav.bufferBytes(22050, 1000));
        for (String name : TRACKS) {
            int rate = Wav.read(new FileInputStream("res/raw/" + name + ".wav")).rate;
            for (int min = 0; min < 5000; min++) assertEquals(0, Wav.bufferBytes(rate, min) % 2);
        }
    }

    @Test
    public void rewindGoesBackToTheTop() throws IOException {
        Wav w = Wav.read(new FileInputStream("res/raw/music.wav"));
        short[] a = new short[500],
            b = new short[500];
        w.next(a);
        w.rewind();
        w.next(b);
        assertArrayEquals(a, b);
    }
}
