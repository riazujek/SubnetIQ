package com.example.subnetiq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {

    private SplashIntroView splashIntroView;
    private boolean navigated = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        View rootView = findViewById(R.id.splashRoot);
        WindowInsetsHelper.applyEdgeToEdgeInsets(this, rootView, null);

        splashIntroView = findViewById(R.id.splashIntroView);

        // Allow tapping anywhere to skip directly into the dashboard
        rootView.setOnClickListener(v -> navigateToHome());

        splashIntroView.post(() -> {
            if (!isFinishing() && !navigated) {
                splashIntroView.startIntroAnimation(this::navigateToHome);
            }
        });
    }

    @SuppressWarnings("deprecation")
    private void navigateToHome() {
        if (navigated || isFinishing()) return;
        navigated = true;
        if (splashIntroView != null) {
            splashIntroView.cancelAnimation();
        }
        startActivity(new Intent(this, HomeActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (splashIntroView != null) {
            splashIntroView.cancelAnimation();
        }
    }
}
