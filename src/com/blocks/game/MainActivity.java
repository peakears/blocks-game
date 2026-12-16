package com.blocks.game;

import android.app.Activity;
import android.os.Bundle;
import android.view.*;

public class MainActivity extends Activity {
    GameView v;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        v = new GameView(this);
        v.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View view, WindowInsets in) {
                v.padTop = in.getSystemWindowInsetTop();
                v.padBottom = in.getSystemWindowInsetBottom();
                return in;
            }
        });
        setContentView(v);
    }
    @Override protected void onPause() { super.onPause(); v.pause(); }
}
