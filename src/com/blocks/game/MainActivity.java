package com.blocks.game;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Vibrator;
import android.view.*;

public class MainActivity extends Activity implements Feedback {

    GameView v;
    SoundPool pool;
    int[] ids = new int[7];
    MediaPlayer player;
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
        };
        for (int i = 0; i < res.length; i++) ids[i] = pool.load(this, res[i], 1);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        player = MediaPlayer.create(this, R.raw.music);
        if (player != null) {
            player.setLooping(true);
            player.setVolume(0.55f, 0.55f);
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

    public void vibrate(int ms) {
        if (vib != null && prefs.getBoolean("vibration", true)) vib.vibrate(ms);
    }

    public void music(boolean playing, float speed) {
        if (player == null) return;
        playing = playing && resumed && prefs.getBoolean("music", true);
        if (!playing) {
            if (player.isPlaying()) player.pause();
            return;
        }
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

    @Override
    public void onBackPressed() {
        if (!v.back()) super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        v.pause();
        resumed = false;
        music(false, 1);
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
        if (player != null) player.release();
        player = null;
    }
}
