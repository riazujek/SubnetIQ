package com.example.subnetiq;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.Window;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public final class WindowInsetsHelper {

    private WindowInsetsHelper() {
    }

    /**
     * Applies safe top status-bar / display-cutout insets and bottom navigation / IME insets
     * so headers never overlap the status bar on API 35-37 edge-to-edge emulators.
     */
    public static void applyEdgeToEdgeInsets(Activity activity, View rootView, View bottomNav) {
        Window window = activity.getWindow();
        if (window != null) {
            WindowInsetsControllerCompat controller =
                    WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                controller.setAppearanceLightStatusBars(false);
                controller.setAppearanceLightNavigationBars(false);
            }
        }

        final int rootInitLeft = rootView.getPaddingLeft();
        final int rootInitTop = rootView.getPaddingTop();
        final int rootInitRight = rootView.getPaddingRight();
        final int rootInitBottom = rootView.getPaddingBottom();

        final int navInitLeft = bottomNav != null ? bottomNav.getPaddingLeft() : 0;
        final int navInitTop = bottomNav != null ? bottomNav.getPaddingTop() : 0;
        final int navInitRight = bottomNav != null ? bottomNav.getPaddingRight() : 0;
        final int navInitBottom = bottomNav != null ? bottomNav.getPaddingBottom() : 0;

        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            boolean imeVisible = windowInsets.isVisible(WindowInsetsCompat.Type.ime()) && ime.bottom > 0;

            if (bottomNav != null) {
                v.setPadding(
                        rootInitLeft + bars.left,
                        rootInitTop + bars.top,
                        rootInitRight + bars.right,
                        rootInitBottom + (imeVisible ? ime.bottom : 0));
                bottomNav.setPadding(
                        navInitLeft,
                        navInitTop,
                        navInitRight,
                        navInitBottom + (imeVisible ? 0 : bars.bottom));
            } else {
                v.setPadding(
                        rootInitLeft + bars.left,
                        rootInitTop + bars.top,
                        rootInitRight + bars.right,
                        rootInitBottom + Math.max(bars.bottom, ime.bottom));
            }
            return WindowInsetsCompat.CONSUMED;
        });

        ViewCompat.requestApplyInsets(rootView);
    }

    /**
     * Wires all 4 bottom navigation tabs cleanly across Home, Study, Drill, and Topology.
     */
    @SuppressWarnings("deprecation")
    public static void setupBottomNavigation(Activity activity, BottomNavigationView bottomNav, int activeItemId) {
        bottomNav.setSelectedItemId(activeItemId);
        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == activeItemId) {
                return true;
            }

            Class<?> targetActivity = null;
            if (itemId == R.id.nav_home) {
                targetActivity = HomeActivity.class;
            } else if (itemId == R.id.nav_study) {
                targetActivity = StudyActivity.class;
            } else if (itemId == R.id.nav_drill) {
                targetActivity = DrillActivity.class;
            } else if (itemId == R.id.nav_topology) {
                targetActivity = TopologyActivity.class;
            }

            if (targetActivity == null) {
                return false;
            }

            Intent intent = new Intent(activity, targetActivity);
            if (targetActivity == HomeActivity.class) {
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            } else {
                intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            }
            activity.startActivity(intent);
            if (!(activity instanceof HomeActivity)) {
                activity.finish();
            }
            activity.overridePendingTransition(0, 0);
            return true;
        });
    }

    public static void syncSelectedTab(BottomNavigationView bottomNav, int activeItemId) {
        if (bottomNav != null && bottomNav.getMenu().findItem(activeItemId) != null) {
            bottomNav.getMenu().findItem(activeItemId).setChecked(true);
        }
    }
}
