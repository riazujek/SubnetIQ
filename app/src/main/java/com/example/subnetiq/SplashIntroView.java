package com.example.subnetiq;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

/**
 * Custom Swiss-Grid launch intro view:
 * 1) The bold cyan "S" emerges cleanly at center screen.
 * 2) "S" glides left while a glowing cyan swipe beam reveals "ubnetIQ" -> "SubnetIQ".
 * 3) A cyan underline sweeps across and the monospace tagline fades in.
 */
public class SplashIntroView extends View {

    private static final String LETTER_S = "S";
    private static final String FULL_WORD = "SubnetIQ";
    private static final String TAGLINE = "IPV4 ADAPTIVE TRAINER";

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wordPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint beamHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rulePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint taglinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int colorCyan;
    private int colorMutedGray;

    private float sPopProgress = 0f;
    private float swipeProgress = 0f;
    private float taglineProgress = 0f;
    private AnimatorSet activeAnimatorSet;

    public SplashIntroView(Context context) {
        super(context);
        init(context);
    }

    public SplashIntroView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SplashIntroView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        colorCyan = ContextCompat.getColor(context, R.color.accent_cyan);
        colorMutedGray = ContextCompat.getColor(context, R.color.text_secondary_gray);
        float d = getResources().getDisplayMetrics().density;

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(0.75f * d);
        gridPaint.setColor(0x182B2F36);

        wordPaint.setColor(colorCyan);
        wordPaint.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        wordPaint.setTextAlign(Paint.Align.LEFT);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeWidth(1.5f * d);
        glowPaint.setColor(colorCyan);

        beamPaint.setStyle(Paint.Style.FILL);
        beamPaint.setColor(colorCyan);

        beamHaloPaint.setStyle(Paint.Style.FILL);
        beamHaloPaint.setColor(colorCyan);

        rulePaint.setStyle(Paint.Style.FILL);
        rulePaint.setColor(colorCyan);

        taglinePaint.setColor(colorMutedGray);
        taglinePaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        taglinePaint.setTextAlign(Paint.Align.CENTER);
        taglinePaint.setLetterSpacing(0.18f);
    }

    public void startIntroAnimation(Runnable onFinished) {
        cancelAnimation();

        // Phase 1: "S" emerges cleanly in center
        ValueAnimator sPopAnim = ValueAnimator.ofFloat(0f, 1f);
        sPopAnim.setDuration(460L);
        sPopAnim.setInterpolator(new OvershootInterpolator(1.25f));
        sPopAnim.addUpdateListener(anim -> {
            sPopProgress = (float) anim.getAnimatedValue();
            invalidate();
        });

        // Phase 2: "S" glides left & horizontal swipe reveals "SubnetIQ"
        ValueAnimator swipeAnim = ValueAnimator.ofFloat(0f, 1f);
        swipeAnim.setStartDelay(130L);
        swipeAnim.setDuration(680L);
        swipeAnim.setInterpolator(new PathInterpolator(0.22f, 1f, 0.36f, 1f));
        swipeAnim.addUpdateListener(anim -> {
            swipeProgress = (float) anim.getAnimatedValue();
            invalidate();
        });

        // Phase 3: Monospace tagline fades up beneath the revealed wordmark
        ValueAnimator taglineAnim = ValueAnimator.ofFloat(0f, 1f);
        taglineAnim.setDuration(340L);
        taglineAnim.setInterpolator(new DecelerateInterpolator());
        taglineAnim.addUpdateListener(anim -> {
            taglineProgress = (float) anim.getAnimatedValue();
            invalidate();
        });

        // Brief hold before transitioning to HomeActivity
        ValueAnimator holdAnim = ValueAnimator.ofFloat(0f, 1f);
        holdAnim.setDuration(380L);

        activeAnimatorSet = new AnimatorSet();
        activeAnimatorSet.playSequentially(sPopAnim, swipeAnim, taglineAnim, holdAnim);
        activeAnimatorSet.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!cancelled && onFinished != null) {
                    onFinished.run();
                }
            }
        });
        activeAnimatorSet.start();
    }

    public void cancelAnimation() {
        if (activeAnimatorSet != null) {
            activeAnimatorSet.cancel();
            activeAnimatorSet = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = getResources().getDisplayMetrics().density;

        // Subtle Swiss Grid backdrop
        float gridStep = 28f * d;
        for (float gx = gridStep; gx < w; gx += gridStep) {
            canvas.drawLine(gx, 0, gx, h, gridPaint);
        }
        for (float gy = gridStep; gy < h; gy += gridStep) {
            canvas.drawLine(0, gy, w, gy, gridPaint);
        }

        // Fit "SubnetIQ" cleanly across all phone widths
        float baseTextSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, 46f, getResources().getDisplayMetrics());
        wordPaint.setTextSize(baseTextSize);
        float maxWordWidth = w * 0.78f;
        float measuredFull = wordPaint.measureText(FULL_WORD);
        if (measuredFull > maxWordWidth && measuredFull > 0f) {
            wordPaint.setTextSize(baseTextSize * (maxWordWidth / measuredFull));
            measuredFull = wordPaint.measureText(FULL_WORD);
        }

        float sWidth = wordPaint.measureText(LETTER_S);
        float restWidth = Math.max(0f, measuredFull - sWidth);

        Paint.FontMetrics fm = wordPaint.getFontMetrics();
        float textHeight = fm.descent - fm.ascent;
        float centerY = h * 0.48f;
        float baselineY = centerY - (fm.ascent + fm.descent) / 2f;

        // "S" starts centered, then slides smoothly to the left edge of centered "SubnetIQ"
        float startSX = (w - sWidth) / 2f;
        float endSX = (w - measuredFull) / 2f;
        float currentSX = startSX + (endSX - startSX) * swipeProgress;

        // Phase 1 emergence transform for "S"
        float clampedPop = Math.max(0f, Math.min(1f, sPopProgress));
        float popScale = 0.42f + 0.58f * sPopProgress; // allows subtle overshoot > 1.0
        float popOffsetY = (1f - clampedPop) * 20f * d;
        int popAlpha = (int) (255 * clampedPop);

        // Subtle expanding cyan pulse ring behind "S" during pop-in
        if (sPopProgress > 0f && swipeProgress < 0.65f) {
            float ringAlphaFactor = (1f - Math.min(1f, swipeProgress / 0.65f)) * clampedPop;
            glowPaint.setAlpha((int) (90 * ringAlphaFactor));
            float ringRadius = (26f + 16f * clampedPop) * d;
            canvas.drawCircle(currentSX + sWidth / 2f, centerY + popOffsetY, ringRadius, glowPaint);
        }

        // Draw emerging "S"
        canvas.save();
        canvas.translate(currentSX + sWidth / 2f, centerY + popOffsetY);
        canvas.scale(popScale, popScale);
        wordPaint.setAlpha(popAlpha);
        canvas.drawText(LETTER_S, -sWidth / 2f, -(fm.ascent + fm.descent) / 2f, wordPaint);
        canvas.restore();

        // Phase 2: Swipe reveal of "ubnetIQ" seamlessly right beside "S"
        if (swipeProgress > 0f) {
            float revealLeft = currentSX + sWidth - (1f * d);
            float extraRightPad = (swipeProgress >= 0.99f) ? (4f * d) : 0f;
            float revealRight = (currentSX + sWidth) + (restWidth * swipeProgress) + extraRightPad;
            float clipTop = baselineY + fm.ascent - 6f * d;
            float clipBottom = baselineY + fm.descent + 6f * d;

            canvas.save();
            canvas.clipRect(revealLeft, clipTop, revealRight, clipBottom);
            wordPaint.setAlpha(255);
            canvas.drawText(FULL_WORD, currentSX, baselineY, wordPaint);
            canvas.restore();

            // Glowing vertical cyan swipe cursor at the reveal edge
            float beamAlphaFactor = swipeProgress < 0.85f
                    ? 1f
                    : Math.max(0f, (1f - swipeProgress) / 0.15f);
            if (beamAlphaFactor > 0.01f) {
                float beamHeight = textHeight * 0.92f;
                float beamTop = centerY - beamHeight / 2f;
                float beamBottom = centerY + beamHeight / 2f;

                beamHaloPaint.setAlpha((int) (55 * beamAlphaFactor));
                canvas.drawRect(revealRight - 6f * d, beamTop, revealRight + 6f * d, beamBottom, beamHaloPaint);

                beamPaint.setAlpha((int) (245 * beamAlphaFactor));
                canvas.drawRect(revealRight - 1.4f * d, beamTop, revealRight + 1.4f * d, beamBottom, beamPaint);
            }

            // Crisp cyan Swiss accent rule sweeping beneath "SubnetIQ"
            float ruleY = baselineY + fm.descent + 10f * d;
            float ruleLeft = currentSX;
            float ruleRight = currentSX + (measuredFull * swipeProgress);
            rulePaint.setAlpha((int) (180 * Math.min(1f, swipeProgress * 1.4f)));
            canvas.drawRect(ruleLeft, ruleY, ruleRight, ruleY + 2f * d, rulePaint);
        }

        // Phase 3: Monospace tagline fades up cleanly beneath accent rule
        if (taglineProgress > 0f) {
            float tagY = baselineY + fm.descent + 34f * d + (1f - taglineProgress) * 8f * d;
            taglinePaint.setTextSize(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 11f, getResources().getDisplayMetrics()));
            taglinePaint.setAlpha((int) (255 * taglineProgress));
            canvas.drawText(TAGLINE, w / 2f, tagY, taglinePaint);
        }
    }
}
