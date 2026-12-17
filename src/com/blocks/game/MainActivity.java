package com.blocks.game;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.SoundPool;
import android.media.audiofx.Equalizer;
import android.os.Bundle;
import android.os.Vibrator;
import android.view.*;

public class MainActivity extends Activity implements Feedback {

    GameView v;
    SoundPool pool;
    int[] ids = new int[9];
    Loop[] players = new Loop[9];
    int[] tracks;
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

        // With our music on, effects are game audio on the media volume. With it off the player is
        // probably listening to something else, and media sounds can pause it, so they go out as
        // UI sounds instead (which follow the ringer).
        pool = makePool(android.media.AudioAttributes.USAGE_GAME);
        quietPool = makePool(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION);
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
        quietIds = new int[ids.length];
        for (int i = 0; i < res.length; i++) {
            ids[i] = pool.load(this, res[i], 1);
            quietIds[i] = quietPool.load(this, res[i], 1);
        }
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        tracks = new int[] {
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

        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        v = new GameView(this, this);
        try {
            v.version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            // no label then
        }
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

    SoundPool quietPool;
    int[] quietIds;

    SoundPool makePool(int usage) {
        return new SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                new android.media.AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build();
    }

    public void sound(int id) {
        sound(id, 1f);
    }

    public void sound(int id, float rate) {
        float vol = volume("sound") / 100f;
        if (vol <= 0) return;
        if (volume("music") > 0) pool.play(ids[id], vol, vol, 1, 0, rate);
        else quietPool.play(quietIds[id], vol, vol, 1, 0, rate);
    }

    int volume(String kind) {
        return prefs.getInt(kind + "_vol", prefs.getBoolean(kind, true) ? 100 : 0);
    }

    public void muffle(boolean on) {
        muffled = on;
    }

    void applyMuffle(int track) {
        float vol = ((muffled ? 0.25f : 0.55f) * volume("music")) / 100f;
        players[track].setVolume(vol);
        try {
            if (eq[track] == null) {
                if (!muffled) return;
                eq[track] = new Equalizer(0, players[track].session());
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
            Loop old = players[currentTrack];
            if (old != null && old.isPlaying()) old.pause();
            // powerup songs always start from the top
            if (!theme && players[track] != null) players[track].rewind();
            currentTrack = track;
            musicSpeed = -1;
        }
        // with music off we never open a player at all
        if (players[track] == null && volume("music") == 0) return;
        // songs are loaded the first time they're needed
        if (players[track] == null) players[track] = Loop.create(this, tracks[track]);
        Loop player = players[track];
        if (player == null) return;
        playing = playing && resumed && volume("music") > 0;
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
                player.setSpeed(speed);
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
        for (Loop m : players) if (m != null && m.isPlaying()) m.pause();
        pool.autoPause();
        quietPool.autoPause();
    }

    @Override
    protected void onResume() {
        super.onResume();

        pool.autoResume();
        quietPool.autoResume();
        resumed = true;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.release();
        quietPool.release();
        for (Equalizer e : eq) if (e != null) e.release();
        for (int i = 0; i < players.length; i++) {
            if (players[i] != null) players[i].release();
            players[i] = null;
        }
    }
}
