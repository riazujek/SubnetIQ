package com.example.subnetiq;

import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;

public class HomeActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private TextView tvHeaderTierBadge, tvQuestionsStat, tvAccuracyStat, tvAvgTimeStat;
    private TextView tvTierLevel, tvStreakStatus, tvTopologyProgressSubtitle;
    private ProgressBar pbStreak;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        dbHelper = new DatabaseHelper(this);

        View rootView = findViewById(R.id.homeRoot);
        bottomNav = findViewById(R.id.bottom_navigation);
        WindowInsetsHelper.applyEdgeToEdgeInsets(this, rootView, bottomNav);

        // Bind UI
        tvHeaderTierBadge = findViewById(R.id.tvHeaderTierBadge);
        tvQuestionsStat = findViewById(R.id.tvQuestionsStat);
        tvAccuracyStat = findViewById(R.id.tvAccuracyStat);
        tvAvgTimeStat = findViewById(R.id.tvAvgTimeStat);
        tvTierLevel = findViewById(R.id.tvTierLevel);
        tvStreakStatus = findViewById(R.id.tvStreakStatus);
        tvTopologyProgressSubtitle = findViewById(R.id.tvTopologyProgressSubtitle);
        pbStreak = findViewById(R.id.pbStreak);

        MaterialButton btnStartDrill = findViewById(R.id.btnStartDrill);
        btnStartDrill.setOnClickListener(v -> launchModule(DrillActivity.class));

        View cardModuleStudy = findViewById(R.id.cardModuleStudy);
        cardModuleStudy.setOnClickListener(v -> launchModule(StudyActivity.class));

        View cardModuleTopology = findViewById(R.id.cardModuleTopology);
        cardModuleTopology.setOnClickListener(v -> launchModule(TopologyActivity.class));

        setupBottomNavigation();
    }

    @SuppressWarnings("deprecation")
    private void launchModule(Class<?> targetActivity) {
        Intent intent = new Intent(this, targetActivity);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        WindowInsetsHelper.syncSelectedTab(bottomNav, R.id.nav_home);
        refreshDashboardStats();
    }

    private void refreshDashboardStats() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT total_attempts, total_correct, correct_streak, current_tier, wrong_streak " +
                        "FROM learner_progress WHERE id = 1", null);

        int attempts = 0;
        int correct = 0;
        int streak = 0;
        int tier = SubnetEngine.MIN_TIER;
        int wrongStreak = 0;

        if (cursor.moveToFirst()) {
            attempts = cursor.getInt(0);
            correct = cursor.getInt(1);
            streak = cursor.getInt(2);
            tier = Math.max(SubnetEngine.MIN_TIER, Math.min(SubnetEngine.MAX_TIER, cursor.getInt(3)));
            wrongStreak = cursor.getInt(4);
        }
        cursor.close();

        // Calculate and set metrics
        tvQuestionsStat.setText(String.valueOf(attempts));
        int accuracy = (attempts > 0) ? Math.round(((float) correct / attempts) * 100f) : 0;
        tvAccuracyStat.setText(accuracy + "%");

        int avgSeconds = dbHelper.getAverageDrillSeconds();
        tvAvgTimeStat.setText(avgSeconds >= 0 ? (avgSeconds + "s") : "--s");

        // Adaptive Tier Logic (stored tier; promote every 3 consecutive correct, demote after 2 consecutive fails)
        tvHeaderTierBadge.setText("TIER " + tier);
        tvTierLevel.setText("Tier " + tier + " of " + SubnetEngine.MAX_TIER);

        if (tier >= SubnetEngine.MAX_TIER) {
            pbStreak.setMax(1);
            pbStreak.setProgress(1);
            tvStreakStatus.setText("Current streak: " + streak + " correct (Mastery Level)");
        } else {
            int span = SubnetEngine.PROMOTE_AFTER_CORRECT;
            int tierProgress = streak % span;
            int needed = span - tierProgress;
            pbStreak.setMax(span);
            pbStreak.setProgress(tierProgress);
            String warning = (wrongStreak >= 1 && tier > SubnetEngine.MIN_TIER)
                    ? " · 1 fail from Tier " + (tier - 1)
                    : "";
            tvStreakStatus.setText(
                    "Current streak: " + streak + " correct (" + needed + " more to Tier " + (tier + 1) + ")" + warning);
        }

        int topoSolved = dbHelper.getCompletedTopologyCount();
        tvTopologyProgressSubtitle.setText("Multi-LAN VLSM · " + topoSolved + "/5 scenarios solved");
    }

    private void setupBottomNavigation() {
        WindowInsetsHelper.setupBottomNavigation(this, bottomNav, R.id.nav_home);
    }
}
