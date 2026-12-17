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
    boolean resumed, haveFocus;
    AudioManager audio;
    AudioGate gate;
    /** When our own music last went quiet because we left the screen. */
    long leftAt = -10000;

    void rememberGate() {
        prefs.edit().putBoolean("other_audio", gate.otherAudio()).apply();
    }

    final AudioManager.OnAudioFocusChangeListener focus =
        new AudioManager.OnAudioFocusChangeListener() {
            public void onAudioFocusChange(int change) {
                if (change == AudioManager.AUDIOFOCUS_GAIN) gate.regained();
                else if (change == AudioManager.AUDIOFOCUS_LOSS) {
                    gate.lost(true);
                    rememberGate();
                    haveFocus = false;
                } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) gate.lost(false);
                // for notification pings Android lowers our volume by itself
            }
        };

    /** True if our music may sound right now. Takes audio focus the first time it may. */
    boolean mayPlayMusic() {
        if (!gate.allowed()) return false;
        if (!haveFocus) haveFocus =
            audio.requestAudioFocus(
                focus,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        return haveFocus;
    }

    Vibrator vib;
    SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("blocks", 0);
        gate = new AudioGate(prefs.getBoolean("other_audio", false));
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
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

    public void sound(int id) {
        sound(id, 1f);
    }

    public void sound(int id, float rate) {
        float vol = volume("sound") / 100f;
        if (vol > 0) pool.play(ids[id], vol, vol, 1, 0, rate);
    }

    int volume(String kind) {
        return prefs.getInt(kind + "_vol", prefs.getBoolean(kind, true) ? 100 : 0);
    }

    public void claimMusic() {
        gate.claimed();
        rememberGate();
    }

    public boolean ownMusic() {
        return gate.otherAudio();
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
        // songs are loaded the first time they're needed
        if (players[track] == null) players[track] = Loop.create(this, tracks[track]);
        Loop player = players[track];
        if (player == null) return;
        playing = playing && resumed && volume("music") > 0 && mayPlayMusic();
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
        for (Loop m : players)
            if (m != null && m.isPlaying()) leftAt = android.os.SystemClock.uptimeMillis();
        for (Loop m : players) if (m != null && m.isPlaying()) m.pause();
        pool.autoPause();
        audio.abandonAudioFocus(focus);
        haveFocus = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // right after we leave, "music is playing" can still be the tail of our own song
        boolean justUs = android.os.SystemClock.uptimeMillis() - leftAt < 2500;
        gate.opened(!justUs && audio.isMusicActive());
        rememberGate();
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
