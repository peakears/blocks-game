package com.blocks.game;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.SoundPool;
import android.media.audiofx.Equalizer;
import android.os.Bundle;
import android.os.Vibrator;
import android.view.*;

public class MainActivity extends Activity implements Feedback {

    GameView v;
    SoundPool pool;
    int[] ids = new int[9];
    MediaPlayer[] players = new MediaPlayer[9];
    Equalizer[] eq = new Equalizer[9];
    boolean muffled;
    int currentTrack;
    float musicSpeed = 1;
    boolean resumed;
    Vibrator vib;
    SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("blocks", 0);
        pool = new SoundPool(4, AudioManager.STREAM_MUSIC, 0);
        int[] res = {
            R.raw.rotate,
            R.raw.drop,
            R.raw.clear,
            R.raw.tetris,
            R.raw.over,
            R.raw.beep,
            R.raw.go,
            R.raw.fanfare,
            R.raw.jingle,
        };
        for (int i = 0; i < res.length; i++) ids[i] = pool.load(this, res[i], 1);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        int[] tracks = {
            R.raw.music,
            R.raw.music_irish,
            R.raw.music_funk,
            R.raw.music_grieg,
            R.raw.music_box,
            R.raw.music_lofi,
            R.raw.music_metal,
            R.raw.music_xmas,
            R.raw.music_home,
        };
        for (int i = 0; i < tracks.length; i++) {
            players[i] = MediaPlayer.create(this, tracks[i]);
            if (players[i] != null) {
                players[i].setLooping(true);
                players[i].setVolume(0.55f, 0.55f);
            }
        }
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        v = new GameView(this, this);
        v.setOnApplyWindowInsetsListener(
            new View.OnApplyWindowInsetsListener() {
                public WindowInsets onApplyWindowInsets(View view, WindowInsets in) {
                    v.padTop = in.getSystemWindowInsetTop();
                    v.padBottom = in.getSystemWindowInsetBottom();
                    return in;
                }
            }
        );
        setContentView(v);
    }

    public void sound(int id) {
        if (prefs.getBoolean("sound", true)) pool.play(ids[id], 1, 1, 1, 0, 1);
    }

    public void sound(int id, float rate) {
        if (prefs.getBoolean("sound", true)) pool.play(ids[id], 1, 1, 1, 0, rate);
    }

    public void muffle(boolean on) {
        muffled = on;
    }

    void applyMuffle(int track) {
        float vol = muffled ? 0.25f : 0.55f;
        players[track].setVolume(vol, vol);
        try {
            if (eq[track] == null) {
                if (!muffled) return;
                eq[track] = new Equalizer(0, players[track].getAudioSessionId());
                short low = eq[track].getBandLevelRange()[0];
                for (short b = 0; b < eq[track].getNumberOfBands(); b++) eq[track].setBandLevel(
                    b,
                    eq[track].getCenterFreq(b) > 700000 ? low : 0
                );
            }
            eq[track].setEnabled(muffled);
        } catch (RuntimeException e) {
            // no equalizer on this device; the volume drop still happens
        }
    }

    public void vibrate(int ms) {
        if (vib != null && prefs.getBoolean("vibration", true)) vib.vibrate(ms);
    }

    public void music(int track, boolean playing, float speed) {
        // the home and in-game themes are whichever songs are picked in the jukebox
        boolean theme = track == KOROBEINIKI || track == HOME;
        if (theme) track = playerFor(
            track == HOME ? prefs.getInt("home_song", Notes.CLIMB) : prefs.getInt("song", 0)
        );
        if (track != currentTrack) {
            MediaPlayer old = players[currentTrack];
            if (old != null && old.isPlaying()) old.pause();
            // powerup songs always start from the top
            if (!theme && players[track] != null) players[track].seekTo(0);
            currentTrack = track;
            musicSpeed = -1;
        }
        MediaPlayer player = players[track];
        if (player == null) return;
        playing = playing && resumed && prefs.getBoolean("music", true);
        if (!playing) {
            if (player.isPlaying()) player.pause();
            return;
        }
        applyMuffle(track);
        boolean wasPlaying = player.isPlaying();
        if (!wasPlaying) player.start();
        if (!wasPlaying || Math.abs(speed - musicSpeed) > 0.01f) {
            musicSpeed = speed;
            try {
                player.setPlaybackParams(new PlaybackParams().setSpeed(speed).setPitch(1));
            } catch (RuntimeException e) {
                // some devices reject speed changes; keep playing at the current speed
            }
        }
    }

    int playerFor(int song) {
        if (song == Notes.CLIMB) return 8;
        return song > 0 && song < Notes.CLIMB ? song + 3 : KOROBEINIKI;
    }

    @Override
    public void onBackPressed() {
        if (!v.back()) super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        v.pause();
        resumed = false;
        for (MediaPlayer m : players) if (m != null && m.isPlaying()) m.pause();
        pool.autoPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pool.autoResume();
        resumed = true;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.release();
        for (Equalizer e : eq) if (e != null) e.release();
        for (int i = 0; i < players.length; i++) {
            if (players[i] != null) players[i].release();
            players[i] = null;
        }
    }
}
