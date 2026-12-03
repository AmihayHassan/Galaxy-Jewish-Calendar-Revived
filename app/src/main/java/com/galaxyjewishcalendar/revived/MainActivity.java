package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.Toast;
import com.galaxyjewishcalendar.revived.ui.Colors;
import com.galaxyjewishcalendar.revived.ui.HomeScreen;

/** Single activity: the month screen now, sheets and other screens are added in the next phases. */
public class MainActivity extends Activity implements HomeScreen.Host {
    private HomeScreen home;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setBackgroundColor(Colors.BG);

        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); // Hebrew app: always right to left
        home = new HomeScreen(this, new Prefs(this));
        home.setHost(this);
        root.addView(home, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // edge to edge: keep content clear of the system bars
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        home.refreshToday();
    }

    private void soon(String what) { Toast.makeText(this, what + " - בשלב הבא", Toast.LENGTH_SHORT).show(); }

    @Override public void openTimes() { soon("זמני היום"); }
    @Override public void openEvents() { soon("אירועים"); }
    @Override public void openMenu() { soon("תפריט"); }
    @Override public void openNew() { soon("אירוע חדש"); }
    @Override public void openPicker() { soon("מעבר לתאריך"); }
}
