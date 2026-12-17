package com.blocks.game;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Vibrator;
import android.view.*;

public class MainActivity extends Activity implements Feedback {

    GameView v;
    SoundPool pool;
    int[] ids = new int[5];
    Vibrator vib;
    SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("blocks", 0);
        pool = new SoundPool(4, AudioManager.STREAM_MUSIC, 0);
        int[] res = { R.raw.rotate, R.raw.drop, R.raw.clear, R.raw.tetris, R.raw.over };
        for (int i = 0; i < 5; i++) ids[i] = pool.load(this, res[i], 1);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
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

    @Override
    public void onBackPressed() {
        if (!v.back()) super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        v.pause();
        pool.autoPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pool.autoResume();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.release();
    }
}
