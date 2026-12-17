package com.blocks.game;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.PlaybackParams;
import java.io.IOException;

/**
 * Gapless looping music. MediaPlayer pauses audibly each time it loops, so this streams the samples
 * into an AudioTrack and wraps around itself; the audio device never sees the song end.
 */
final class Loop {

    private final Wav wav;
    private final AudioTrack track;
    private final Thread feeder;
    private volatile boolean playing, released;

    static Loop create(Context c, int res) {
        try {
            return new Loop(Wav.read(c.getResources().openRawResource(res)));
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private Loop(Wav wav) {
        this.wav = wav;
        int min = AudioTrack.getMinBufferSize(
            wav.rate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        );
        // room for a quarter second, so speeding the song up doesn't starve it
        int bytes = Math.max(min * 3, wav.rate / 2);
        track = new AudioTrack(
            AudioManager.STREAM_MUSIC,
            wav.rate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bytes,
            AudioTrack.MODE_STREAM
        );
        feeder = new Thread() {
            public void run() {
                feed();
            }
        };
        feeder.start();
    }

    private void feed() {
        short[] chunk = new short[1024];
        int off = chunk.length;
        while (!released) {
            int wrote = 0;
            synchronized (this) {
                if (released) return;
                if (playing) {
                    if (off == chunk.length) {
                        wav.next(chunk);
                        off = 0;
                    }
                    wrote = track.write(
                        chunk,
                        off,
                        chunk.length - off,
                        AudioTrack.WRITE_NON_BLOCKING
                    );
                    if (wrote > 0) off += wrote;
                }
            }
            if (wrote <= 0) {
                try {
                    Thread.sleep(8);
                } catch (InterruptedException e) {
                    // woken up to play or to shut down
                }
            }
        }
    }

    boolean isPlaying() {
        return playing;
    }

    synchronized void start() {
        if (released) return;
        track.play();
        playing = true;
        feeder.interrupt();
    }

    synchronized void pause() {
        if (released || !playing) return;
        playing = false;
        track.pause();
    }

    /** Back to the top of the song. Only call while paused. */
    synchronized void rewind() {
        if (released || playing) return;
        track.flush();
        wav.rewind();
    }

    void setVolume(float v) {
        if (!released) track.setVolume(v);
    }

    void setSpeed(float speed) {
        if (!released) track.setPlaybackParams(new PlaybackParams().setSpeed(speed).setPitch(1));
    }

    int session() {
        return track.getAudioSessionId();
    }

    synchronized void release() {
        released = true;
        playing = false;
        track.release();
        feeder.interrupt();
    }
}
