package com.medicarelk.app.ui;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

final class LoadingCard extends View {
    private final Ui u;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator shimmer;
    private float position;

    LoadingCard(Ui ui) {
        super(ui.c);
        u = ui;
        setContentDescription(ui.c.getString(com.medicarelk.app.R.string.loading));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!u.s.motion()) return;
        shimmer = ValueAnimator.ofFloat(-.35f, 1.35f);
        shimmer.setDuration(1150);
        shimmer.setRepeatCount(ValueAnimator.INFINITE);
        shimmer.addUpdateListener(animation -> {
            position = (float) animation.getAnimatedValue();
            invalidate();
        });
        shimmer.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (shimmer != null) shimmer.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        paint.setShader(null);
        paint.setColor(u.white);
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), u.dp(20), u.dp(20), paint);
        paint.setColor(u.lavender);
        if (shimmer != null) {
            float mid = getWidth() * position;
            float stripe = Math.max(1, getWidth() * .25f);
            paint.setShader(new LinearGradient(mid - stripe, 0, mid + stripe, 0,
                    new int[]{u.lavender, u.fade, u.lavender}, null, Shader.TileMode.CLAMP));
        }
        float x = u.dp(15), y = u.dp(16);
        canvas.drawRoundRect(x, y, x + u.dp(41), y + u.dp(41), u.dp(12), u.dp(12), paint);
        float start = x + u.dp(55);
        float remaining = Math.max(0, getWidth() - start - x);
        canvas.drawRoundRect(start, y + u.dp(3), start + remaining * .74f, y + u.dp(15), u.dp(6), u.dp(6), paint);
        canvas.drawRoundRect(start, y + u.dp(25), start + remaining * .54f, y + u.dp(34), u.dp(5), u.dp(5), paint);
        canvas.drawRoundRect(x, y + u.dp(53), x + Math.max(0, getWidth() - x * 2), y + u.dp(61), u.dp(4), u.dp(4), paint);
    }
}
