package com.example.subnetiq;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import java.util.Random;

public class DrillActivity extends AppCompatActivity {

    private static final int TOTAL_QUESTIONS = 10;
    private static final long DRILL_DURATION_MS = 60_000L;

    private DatabaseHelper dbHelper;
    private ScrollView drillScrollView;
    private BottomNavigationView bottomNav;

    private TextView tvTimer, tvQuestionCount, tvCurrentStreak, tvTargetIp, tvDrillTierPill;
    private TextView tvMaskFeedback, tvBlockFeedback, tvNetworkFeedback;
    private TextView tvFirstHostFeedback, tvLastHostFeedback, tvBroadcastFeedback;
    private EditText etSubnetMask, etBlockSize, etNetworkId, etFirstHost, etLastHost, etBroadcastIp;

    private MaterialCardView cardStreakBadge;
    private MaterialCardView cardTargetedHint;
    private TextView tvTargetedHintTitle, tvTargetedHintBody, btnSkipQuestion;
    private MaterialButton btnKeySubmit;

    private EditText[] allInputs;
    private MaterialCardView[] allRowCards;
    private TextView[] allFeedbackViews;
    private final String[] fieldKeys = {"mask", "block", "network", "first", "last", "broadcast"};

    private CountDownTimer timer;
    private final Random random = new Random();

    private String currentIp = "192.168.10.50";
    private int currentCidr = 26;
    private int questionCount = 0;
    private int sessionCorrect = 0;
    private int sessionAnswered = 0;
    private int sessionTotalTime = 0;
    private int secondsRemaining = 60;
    private long remainingMillis = DRILL_DURATION_MS;
    private boolean timerPaused = false;
    private boolean questionLogged = false;
    private boolean questionSolved = false;
    private boolean sessionFinished = false;
    private AlertDialog sessionDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_drill);

        dbHelper = new DatabaseHelper(this);

        View rootView = findViewById(R.id.drillRoot);
        bottomNav = findViewById(R.id.bottom_navigation);
        WindowInsetsHelper.applyEdgeToEdgeInsets(this, rootView, bottomNav);

        bindViews();
        configureInputs();
        initializeCustomKeypad();
        setupBottomNavigation();
        loadNextQuestion();
    }

    @Override
    protected void onResume() {
        super.onResume();
        WindowInsetsHelper.syncSelectedTab(bottomNav, R.id.nav_drill);
        if (timerPaused && !questionSolved && !sessionFinished && remainingMillis > 0) {
            timerPaused = false;
            startCountdown(remainingMillis);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (timer != null && !questionSolved) {
            timer.cancel();
            timer = null;
            timerPaused = true;
        }
    }

    private void bindViews() {
        drillScrollView = findViewById(R.id.drillScrollView);
        tvTimer = findViewById(R.id.tvTimer);
        tvQuestionCount = findViewById(R.id.tvQuestionCount);
        cardStreakBadge = findViewById(R.id.cardStreakBadge);
        tvCurrentStreak = findViewById(R.id.tvCurrentStreak);
        tvTargetIp = findViewById(R.id.tvTargetIp);
        tvDrillTierPill = findViewById(R.id.tvDrillTierPill);

        etSubnetMask = findViewById(R.id.etSubnetMask);
        etBlockSize = findViewById(R.id.etBlockSize);
        etNetworkId = findViewById(R.id.etNetworkId);
        etFirstHost = findViewById(R.id.etFirstHost);
        etLastHost = findViewById(R.id.etLastHost);
        etBroadcastIp = findViewById(R.id.etBroadcastIp);

        tvMaskFeedback = findViewById(R.id.tvMaskFeedback);
        tvBlockFeedback = findViewById(R.id.tvBlockFeedback);
        tvNetworkFeedback = findViewById(R.id.tvNetworkFeedback);
        tvFirstHostFeedback = findViewById(R.id.tvFirstHostFeedback);
        tvLastHostFeedback = findViewById(R.id.tvLastHostFeedback);
        tvBroadcastFeedback = findViewById(R.id.tvBroadcastFeedback);

        cardTargetedHint = findViewById(R.id.cardTargetedHint);
        tvTargetedHintTitle = findViewById(R.id.tvTargetedHintTitle);
        tvTargetedHintBody = findViewById(R.id.tvTargetedHintBody);
        btnSkipQuestion = findViewById(R.id.btnSkipQuestion);
        btnKeySubmit = findViewById(R.id.btnKeySubmit);

        allInputs = new EditText[]{
                etSubnetMask, etBlockSize, etNetworkId, etFirstHost, etLastHost, etBroadcastIp
        };
        allRowCards = new MaterialCardView[]{
                findViewById(R.id.cardMaskRow),
                findViewById(R.id.cardBlockRow),
                findViewById(R.id.cardNetworkRow),
                findViewById(R.id.cardFirstHostRow),
                findViewById(R.id.cardLastHostRow),
                findViewById(R.id.cardBroadcastRow)
        };
        allFeedbackViews = new TextView[]{
                tvMaskFeedback, tvBlockFeedback, tvNetworkFeedback,
                tvFirstHostFeedback, tvLastHostFeedback, tvBroadcastFeedback
        };

        btnSkipQuestion.setOnClickListener(v -> advanceOrShowSummary());
    }

    private void configureInputs() {
        for (int i = 0; i < allInputs.length; i++) {
            final int index = i;
            EditText et = allInputs[i];
            // Core Constraint: Programmatically disable default Android soft keyboard on all 6 fields
            et.setShowSoftInputOnFocus(false);

            et.setOnFocusChangeListener((v, hasFocus) -> updateRowFocusBorders());
            allRowCards[i].setOnClickListener(v -> {
                et.requestFocus();
                et.setSelection(et.getText().length());
                updateRowFocusBorders();
            });
        }
        etSubnetMask.requestFocus();
    }

    private void updateRowFocusBorders() {
        int cyan = ContextCompat.getColor(this, R.color.accent_cyan);
        int grayBorder = ContextCompat.getColor(this, R.color.stroke_grid_gray);
        int green = ContextCompat.getColor(this, R.color.status_correct_green);
        int red = ContextCompat.getColor(this, R.color.status_error_red);

        for (int i = 0; i < allInputs.length; i++) {
            String fb = allFeedbackViews[i].getText().toString();
            if ("\u2715".equals(fb)) {
                allRowCards[i].setStrokeColor(red);
            } else if (allInputs[i].hasFocus()) {
                allRowCards[i].setStrokeColor(cyan);
            } else if ("\u2713".equals(fb)) {
                allRowCards[i].setStrokeColor(green);
            } else {
                allRowCards[i].setStrokeColor(grayBorder);
            }
        }
    }

    private void initializeCustomKeypad() {
        // Dynamically bind 0-9 keys to avoid boilerplate
        for (int i = 0; i <= 9; i++) {
            int resId = getResources().getIdentifier("btnKey" + i, "id", getPackageName());
            if (resId != 0) {
                final String val = String.valueOf(i);
                findViewById(resId).setOnClickListener(v -> appendToActiveInput(val));
            }
        }

        View btnDot = findViewById(R.id.btnKeyDot);
        if (btnDot != null) btnDot.setOnClickListener(v -> appendToActiveInput("."));

        View btnBackspace = findViewById(R.id.btnKeyBackspace);
        if (btnBackspace != null) {
            btnBackspace.setOnClickListener(v -> backspaceActiveInput());
            btnBackspace.setOnLongClickListener(v -> {
                clearActiveInput();
                return true;
            });
        }

        if (btnKeySubmit != null) {
            btnKeySubmit.setOnClickListener(v -> {
                if (questionSolved) {
                    advanceOrShowSummary();
                } else {
                    verifyUserSubmission();
                }
            });
        }
    }

    private EditText getActiveEditText() {
        View focused = getCurrentFocus();
        if (focused instanceof EditText) {
            return (EditText) focused;
        }
        etSubnetMask.requestFocus();
        return etSubnetMask;
    }

    private void clearFieldFeedback(EditText target) {
        int inputBg = ContextCompat.getColor(this, R.color.surface_input);
        int cyan = ContextCompat.getColor(this, R.color.accent_cyan);
        for (int i = 0; i < allInputs.length; i++) {
            if (allInputs[i] == target) {
                allFeedbackViews[i].setText("");
                allRowCards[i].setCardBackgroundColor(inputBg);
                allRowCards[i].setStrokeColor(cyan);
                break;
            }
        }
    }

    private void appendToActiveInput(String value) {
        if (questionSolved || sessionFinished) return;
        EditText et = getActiveEditText();
        clearFieldFeedback(et);
        int start = Math.max(et.getSelectionStart(), 0);
        int end = Math.max(et.getSelectionEnd(), 0);
        et.getText().replace(Math.min(start, end), Math.max(start, end), value, 0, value.length());
    }

    private void backspaceActiveInput() {
        if (questionSolved || sessionFinished) return;
        EditText et = getActiveEditText();
        clearFieldFeedback(et);
        int start = Math.max(et.getSelectionStart(), 0);
        int end = Math.max(et.getSelectionEnd(), 0);
        if (start != end) {
            et.getText().delete(Math.min(start, end), Math.max(start, end));
        } else if (start > 0) {
            et.getText().delete(start - 1, start);
        }
    }

    private void clearActiveInput() {
        if (questionSolved || sessionFinished) return;
        EditText et = getActiveEditText();
        clearFieldFeedback(et);
        et.setText("");
    }

    private void advanceOrShowSummary() {
        if (questionCount >= TOTAL_QUESTIONS) {
            showSessionSummaryDialog();
        } else {
            loadNextQuestion();
        }
    }

    private void resetSessionAndRestart() {
        questionCount = 0;
        sessionCorrect = 0;
        sessionAnswered = 0;
        sessionTotalTime = 0;
        sessionFinished = false;
        loadNextQuestion();
    }

    private void loadNextQuestion() {
        if (questionCount >= TOTAL_QUESTIONS) {
            showSessionSummaryDialog();
            return;
        }
        questionCount++;
        questionLogged = false;
        questionSolved = false;
        timerPaused = false;
        secondsRemaining = 60;
        remainingMillis = DRILL_DURATION_MS;

        tvQuestionCount.setText("QUESTION " + questionCount + "/" + TOTAL_QUESTIONS);
        tvTimer.setText("60");

        int streak = dbHelper.getCorrectStreak();
        int tier = dbHelper.getCurrentTier();
        updateStreakBadge(streak, false);
        tvDrillTierPill.setText("TIER " + tier);

        // Adaptive generation based on stored difficulty tier (strictly /24 through /30; realistic 1..254 host octet)
        currentIp = "192.168." + random.nextInt(256) + "." + (1 + random.nextInt(254));
        int generatedCidr = SubnetEngine.getCidrForTier(tier);
        currentCidr = Math.max(SubnetEngine.DRILL_MIN_CIDR, Math.min(SubnetEngine.DRILL_MAX_CIDR, generatedCidr));
        tvTargetIp.setText(currentIp + " /" + currentCidr);

        // Reset all 6 fields and feedback states
        int inputBg = ContextCompat.getColor(this, R.color.surface_input);
        int grayBorder = ContextCompat.getColor(this, R.color.stroke_grid_gray);
        for (int i = 0; i < allInputs.length; i++) {
            allInputs[i].setText("");
            allFeedbackViews[i].setText("");
            allRowCards[i].setCardBackgroundColor(inputBg);
            allRowCards[i].setStrokeColor(grayBorder);
        }

        cardTargetedHint.setVisibility(View.GONE);
        btnSkipQuestion.setText(questionCount >= TOTAL_QUESTIONS ? "SUMMARY \u2192" : "NEXT \u2192");
        btnKeySubmit.setText("SUBMIT");

        etSubnetMask.requestFocus();
        updateRowFocusBorders();
        drillScrollView.post(() -> drillScrollView.scrollTo(0, 0));

        start60sTimer();
    }

    private void start60sTimer() {
        remainingMillis = DRILL_DURATION_MS;
        startCountdown(remainingMillis);
    }

    private void startCountdown(long durationMs) {
        if (timer != null) timer.cancel();
        tvTimer.setTextColor(ContextCompat.getColor(
                this, durationMs <= 10_000L ? R.color.status_error_red : R.color.accent_cyan));
        timer = new CountDownTimer(durationMs, 1000) {
            public void onTick(long millisUntilFinished) {
                remainingMillis = millisUntilFinished;
                secondsRemaining = (int) Math.ceil(millisUntilFinished / 1000.0);
                tvTimer.setText(String.valueOf(secondsRemaining));
                if (secondsRemaining <= 10) {
                    tvTimer.setTextColor(ContextCompat.getColor(DrillActivity.this, R.color.status_error_red));
                }
            }

            public void onFinish() {
                timer = null;
                remainingMillis = 0;
                secondsRemaining = 0;
                tvTimer.setText("0");
                tvTimer.setTextColor(ContextCompat.getColor(DrillActivity.this, R.color.status_error_red));
                if (!questionSolved) {
                    if (!questionLogged) {
                        processTimeoutOrErrors(true);
                    } else {
                        tvTargetedHintTitle.setText("TIME EXPIRED · AI HINT");
                    }
                }
            }
        }.start();
    }

    private void verifyUserSubmission() {
        processTimeoutOrErrors(false);
    }

    private void processTimeoutOrErrors(boolean isTimeout) {
        String[] expected = {
                SubnetEngine.getSubnetMask(currentCidr),
                String.valueOf(SubnetEngine.getBlockSize(currentCidr)),
                SubnetEngine.getNetworkId(currentIp, currentCidr),
                SubnetEngine.getFirstHost(currentIp, currentCidr),
                SubnetEngine.getLastHost(currentIp, currentCidr),
                SubnetEngine.getBroadcastIp(currentIp, currentCidr)
        };

        int green = ContextCompat.getColor(this, R.color.status_correct_green);
        int greenBg = ContextCompat.getColor(this, R.color.status_correct_bg);
        int red = ContextCompat.getColor(this, R.color.status_error_red);
        int redBg = ContextCompat.getColor(this, R.color.status_error_bg);
        int cyan = ContextCompat.getColor(this, R.color.accent_cyan);
        int cyanDim = ContextCompat.getColor(this, R.color.accent_cyan_dim);

        int firstErrorIdx = -1;
        for (int i = 0; i < allInputs.length; i++) {
            String userVal = allInputs[i].getText().toString().trim();
            boolean ok = userVal.equals(expected[i]);
            if (ok) {
                allFeedbackViews[i].setText("\u2713");
                allFeedbackViews[i].setTextColor(green);
                allRowCards[i].setStrokeColor(green);
                allRowCards[i].setCardBackgroundColor(greenBg);
            } else {
                if (firstErrorIdx == -1) firstErrorIdx = i;
                allFeedbackViews[i].setText("\u2715");
                allFeedbackViews[i].setTextColor(red);
                allRowCards[i].setStrokeColor(red);
                allRowCards[i].setCardBackgroundColor(redBg);
            }
        }

        if (firstErrorIdx == -1 && !isTimeout) {
            // All 6 fields correct!
            if (timer != null) {
                timer.cancel();
                timer = null;
            }
            questionSolved = true;

            int previousTier = dbHelper.getCurrentTier();
            int elapsed = Math.max(1, 60 - secondsRemaining);
            boolean firstAttemptWin = !questionLogged;
            if (firstAttemptWin) {
                dbHelper.updateProgress(true, elapsed);
                questionLogged = true;
                sessionAnswered++;
                sessionCorrect++;
                sessionTotalTime += elapsed;
            }

            int updatedStreak = dbHelper.getCorrectStreak();
            int updatedTier = dbHelper.getCurrentTier();
            updateStreakBadge(updatedStreak, false);
            tvDrillTierPill.setText("TIER " + updatedTier);

            boolean isFinalQuestion = (questionCount >= TOTAL_QUESTIONS);
            cardTargetedHint.setVisibility(View.VISIBLE);
            cardTargetedHint.setCardBackgroundColor(greenBg);
            cardTargetedHint.setStrokeColor(green);
            if (firstAttemptWin && updatedTier > previousTier) {
                tvTargetedHintTitle.setText("\u2713 PROMOTED TO TIER " + updatedTier + " (" + elapsed + "s)");
                tvTargetedHintBody.setText(isFinalQuestion
                        ? "3 consecutive wins! Tap VIEW SUMMARY below to see your session score."
                        : "3 consecutive wins! Difficulty escalated—tap NEXT QUESTION below.");
            } else {
                tvTargetedHintTitle.setText(firstAttemptWin
                        ? "\u2713 ALL 6 PARAMETERS VERIFIED (" + elapsed + "s)"
                        : "\u2713 ALL 6 PARAMETERS CORRECT (RETRY)");
                if (isFinalQuestion) {
                    tvTargetedHintBody.setText(firstAttemptWin
                            ? "Session complete! Tap VIEW SUMMARY below to see your results."
                            : "Fixed! Tap VIEW SUMMARY below to see your session results.");
                } else {
                    tvTargetedHintBody.setText(firstAttemptWin
                            ? "Great work! Tap NEXT QUESTION below to advance."
                            : "Fixed! Tap NEXT QUESTION below to start a new streak.");
                }
            }
            tvTargetedHintTitle.setTextColor(green);
            btnSkipQuestion.setVisibility(View.GONE);
            btnKeySubmit.setText(isFinalQuestion ? "VIEW SUMMARY \u2192" : "NEXT QUESTION \u2192");
        } else {
            // Error or Timeout -> immediately reset streak to 0 ✓ STREAK and update adaptive tier
            int previousTier = dbHelper.getCurrentTier();
            if (!questionLogged) {
                int elapsed = isTimeout ? 60 : Math.max(1, 60 - secondsRemaining);
                dbHelper.updateProgress(false, elapsed);
                questionLogged = true;
                sessionAnswered++;
                sessionTotalTime += elapsed;
            } else {
                dbHelper.resetStreak();
            }
            int updatedTier = dbHelper.getCurrentTier();
            updateStreakBadge(0, true);
            tvDrillTierPill.setText("TIER " + updatedTier);

            String hintText;
            if (isTimeout && firstErrorIdx == -1) {
                hintText = questionCount >= TOTAL_QUESTIONS
                        ? "Time expired before you tapped SUBMIT — all 6 values were right! Tap SUMMARY \u2192 to view your results."
                        : "Time expired before you tapped SUBMIT — all 6 values were right! Tap NEXT \u2192 to continue.";
            } else {
                int hintIdx = (firstErrorIdx != -1) ? firstErrorIdx : 0;
                hintText = SubnetEngine.getTargetedHint(fieldKeys[hintIdx], currentIp, currentCidr);
                if (isTimeout) {
                    hintText = "Time expired! " + hintText;
                }
                // Focus the first incorrect field so user can fix it directly with the keypad
                allInputs[hintIdx].requestFocus();
                allInputs[hintIdx].setSelection(allInputs[hintIdx].getText().length());
            }

            if (updatedTier < previousTier) {
                hintText += "\n(2 consecutive misses \u2192 Demoted to Tier " + updatedTier + ")";
            }

            cardTargetedHint.setVisibility(View.VISIBLE);
            cardTargetedHint.setCardBackgroundColor(cyanDim);
            cardTargetedHint.setStrokeColor(cyan);
            tvTargetedHintTitle.setText(isTimeout ? "TIME EXPIRED · AI HINT" : "TARGETED AI HINT");
            tvTargetedHintTitle.setTextColor(cyan);
            tvTargetedHintBody.setText(hintText);
            btnSkipQuestion.setText(questionCount >= TOTAL_QUESTIONS ? "SUMMARY \u2192" : "NEXT \u2192");
            btnSkipQuestion.setVisibility(View.VISIBLE);
        }

        // NOTE: fullScroll() also moves focus to the last visible EditText, which would make the
        // keypad type into the wrong field. smoothScrollTo() scrolls without stealing focus.
        drillScrollView.post(() -> drillScrollView.smoothScrollTo(0, cardTargetedHint.getBottom()));
    }

    private void updateStreakBadge(int streak, boolean resetError) {
        tvCurrentStreak.setText(streak + " \u2713 STREAK");
        if (resetError) {
            int red = ContextCompat.getColor(this, R.color.status_error_red);
            int redBg = ContextCompat.getColor(this, R.color.status_error_bg);
            tvCurrentStreak.setTextColor(red);
            cardStreakBadge.setStrokeColor(red);
            cardStreakBadge.setCardBackgroundColor(redBg);
        } else if (streak > 0) {
            int green = ContextCompat.getColor(this, R.color.status_correct_green);
            int greenBg = ContextCompat.getColor(this, R.color.status_correct_bg);
            tvCurrentStreak.setTextColor(green);
            cardStreakBadge.setStrokeColor(green);
            cardStreakBadge.setCardBackgroundColor(greenBg);
        } else {
            int gray = ContextCompat.getColor(this, R.color.text_secondary_gray);
            int strokeGray = ContextCompat.getColor(this, R.color.stroke_grid_gray);
            int cardBg = ContextCompat.getColor(this, R.color.surface_card);
            tvCurrentStreak.setTextColor(gray);
            cardStreakBadge.setStrokeColor(strokeGray);
            cardStreakBadge.setCardBackgroundColor(cardBg);
        }
    }

    @SuppressWarnings("deprecation")
    private void showSessionSummaryDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
        sessionFinished = true;

        if (sessionDialog != null && sessionDialog.isShowing()) {
            sessionDialog.dismiss();
        }

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_drill_summary, null);
        TextView tvSummaryTier = dialogView.findViewById(R.id.tvSummaryTier);
        TextView tvSummaryScore = dialogView.findViewById(R.id.tvSummaryScore);
        TextView tvSummaryAccuracy = dialogView.findViewById(R.id.tvSummaryAccuracy);
        TextView tvSummaryAvgTime = dialogView.findViewById(R.id.tvSummaryAvgTime);
        MaterialButton btnHome = dialogView.findViewById(R.id.btnSummaryHome);
        MaterialButton btnPlayAgain = dialogView.findViewById(R.id.btnSummaryPlayAgain);

        int denom = Math.max(1, sessionAnswered);
        int accuracy = (sessionAnswered > 0) ? Math.round((sessionCorrect * 100f) / denom) : 0;
        int avgTime = (sessionAnswered > 0) ? Math.round((float) sessionTotalTime / denom) : -1;
        int currentTier = dbHelper.getCurrentTier();

        tvSummaryTier.setText("TIER " + currentTier);
        tvSummaryScore.setText(sessionCorrect + "/" + TOTAL_QUESTIONS);
        tvSummaryAccuracy.setText(accuracy + "%");
        tvSummaryAvgTime.setText(avgTime >= 0 ? (avgTime + "s") : "--s");

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        btnHome.setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(this, HomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
            overridePendingTransition(0, 0);
        });

        btnPlayAgain.setOnClickListener(v -> {
            dialog.dismiss();
            resetSessionAndRestart();
        });

        sessionDialog = dialog;
        dialog.show();
    }

    private void setupBottomNavigation() {
        WindowInsetsHelper.setupBottomNavigation(this, bottomNav, R.id.nav_drill);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) timer.cancel();
        if (sessionDialog != null && sessionDialog.isShowing()) {
            sessionDialog.dismiss();
        }
    }
}
