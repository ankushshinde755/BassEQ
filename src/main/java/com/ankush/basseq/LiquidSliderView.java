package com.ankush.basseq;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

public class LiquidSliderView extends View {

    public interface OnProgressChangedListener {
        void onProgressChanged(int progress, boolean fromUser);
    }

    private final int accentStartColor;
    private final int accentEndColor;

    private int progress = 0;
    private boolean isSliderEnabled = true;
    private boolean isDpadFocused = false;
    private float wavePhase = 0f;

    private OnProgressChangedListener listener;

    private final Path wavePath = new Path();
    private final Path clipPath = new Path();
    private final RectF trackRect = new RectF();

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint focusBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint liquidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickInactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickActivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final ValueAnimator waveAnimator;

    public LiquidSliderView(Context context, int accentStartColor, int accentEndColor) {
        super(context);
        this.accentStartColor = accentStartColor;
        this.accentEndColor = accentEndColor;

        setFocusable(true);
        setFocusableInTouchMode(false);

        trackPaint.setColor(Color.parseColor("#111B2E"));
        trackPaint.setStyle(Paint.Style.FILL);

        borderPaint.setColor(Color.parseColor("#233554"));
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(1.2f));

        focusBorderPaint.setColor(Color.parseColor("#38BDF8"));
        focusBorderPaint.setStyle(Paint.Style.STROKE);
        focusBorderPaint.setStrokeWidth(dp(2.5f));

        liquidPaint.setStyle(Paint.Style.FILL);

        tickInactivePaint.setColor(Color.argb(95, 148, 163, 184));
        tickInactivePaint.setStyle(Paint.Style.FILL);

        tickActivePaint.setColor(Color.argb(170, 255, 255, 255));
        tickActivePaint.setStyle(Paint.Style.FILL);

        thumbPillPaint.setColor(Color.WHITE);
        thumbPillPaint.setStyle(Paint.Style.FILL);

        thumbGlowPaint.setColor(accentEndColor);
        thumbGlowPaint.setStyle(Paint.Style.FILL);

        waveAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
        waveAnimator.setDuration(2200L);
        waveAnimator.setRepeatCount(ValueAnimator.INFINITE);
        waveAnimator.setInterpolator(new LinearInterpolator());
        waveAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                wavePhase = (Float) animation.getAnimatedValue();
                if (isSliderEnabled && progress > 0) {
                    invalidate();
                }
            }
        });
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int value) {
        int clamped = Math.max(0, Math.min(100, value));
        if (this.progress != clamped) {
            this.progress = clamped;
            invalidate();
        }
    }

    public void setSliderEnabled(boolean enabled) {
        this.isSliderEnabled = enabled;
        setFocusable(enabled);
        setAlpha(enabled ? 1.0f : 0.40f);
        invalidate();
    }

    public void setOnProgressChangedListener(OnProgressChangedListener listener) {
        this.listener = listener;
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        isDpadFocused = gainFocus;
        invalidate();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!isSliderEnabled) {
            return super.onKeyDown(keyCode, event);
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_MINUS) {
            int next = Math.max(0, Math.min(100, progress - 5));
            if (next != progress) {
                setProgress(next);
                if (listener != null) listener.onProgressChanged(next, true);
            }
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_PLUS) {
            int next = Math.max(0, Math.min(100, progress + 5));
            if (next != progress) {
                setProgress(next);
                if (listener != null) listener.onProgressChanged(next, true);
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!waveAnimator.isStarted()) {
            waveAnimator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        waveAnimator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        liquidPaint.setShader(new LinearGradient(
            0f, 0f, (float) w, 0f,
            accentStartColor,
            accentEndColor,
            Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f) return;

        float padX = dp(8f);
        float trackHeight = dp(20f);
        float top = (h - trackHeight) / 2f;
        float bottom = top + trackHeight;
        float radius = dp(8f);

        trackRect.set(padX, top, w - padX, bottom);

        // 1. Glass track container
        canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

        // 2. Clipped animated liquid fill
        float usableWidth = trackRect.width();
        float fillX = trackRect.left + (usableWidth * (progress / 100f));

        if (progress > 0) {
            canvas.save();
            clipPath.reset();
            clipPath.addRoundRect(trackRect, radius, radius, Path.Direction.CW);
            canvas.clipPath(clipPath);

            wavePath.reset();
            wavePath.moveTo(trackRect.left, top);

            float waveAmp = (progress >= 3 && progress <= 97 && isSliderEnabled) ? dp(2.4f) : 0f;
            int steps = 14;
            for (int i = 0; i <= steps; i++) {
                float t = i / (float) steps;
                float y = top + t * trackHeight;
                float offsetX = (float) Math.sin(t * Math.PI * 2.0 + wavePhase) * waveAmp;
                float clampedX = Math.max(trackRect.left, Math.min(trackRect.right, fillX + offsetX));
                wavePath.lineTo(clampedX, y);
            }

            wavePath.lineTo(trackRect.left, bottom);
            wavePath.close();
            canvas.drawPath(wavePath, liquidPaint);
            canvas.restore();
        }

        // 3. Precision LED step dots inside the track (15 steps like hardware DSP)
        int dots = 15;
        float centerY = h / 2f;
        float dotRadius = dp(1.8f);
        for (int i = 1; i < dots; i++) {
            float dotX = trackRect.left + (usableWidth * (i / (float) dots));
            Paint dotPaint = (dotX <= fillX && progress > 0) ? tickActivePaint : tickInactivePaint;
            canvas.drawCircle(dotX, centerY, dotRadius, dotPaint);
        }

        // 4. Track border
        canvas.drawRoundRect(
            trackRect,
            radius,
            radius,
            isDpadFocused ? focusBorderPaint : borderPaint
        );

        // 5. Sleek vertical capsule fader handle (inspired by studio EQ & reference screenshot)
        float handleHalfW = dp(3.2f);
        float handleHalfH = dp(14.5f);
        float handleX = Math.max(trackRect.left + handleHalfW, Math.min(trackRect.right - handleHalfW, fillX));

        RectF handleRect = new RectF(
            handleX - handleHalfW,
            centerY - handleHalfH,
            handleX + handleHalfW,
            centerY + handleHalfH
        );
        canvas.drawRoundRect(handleRect, dp(3f), dp(3f), thumbPillPaint);

        // Accent core strip inside handle
        RectF coreRect = new RectF(
            handleX - dp(1.1f),
            centerY - dp(8f),
            handleX + dp(1.1f),
            centerY + dp(8f)
        );
        canvas.drawRoundRect(coreRect, dp(1f), dp(1f), thumbGlowPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isSliderEnabled) return false;
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            updateFromTouch(event.getX());
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
            updateFromTouch(event.getX());
            performClick();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void updateFromTouch(float touchX) {
        float padX = dp(8f);
        float usableWidth = Math.max(1f, getWidth() - padX * 2f);
        float ratio = Math.max(0f, Math.min(1f, (touchX - padX) / usableWidth));
        int newProgress = (int) (ratio * 100f);
        if (newProgress != progress) {
            setProgress(newProgress);
            if (listener != null) {
                listener.onProgressChanged(newProgress, true);
            }
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
