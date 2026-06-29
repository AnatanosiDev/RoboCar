package com.robotcontrol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class JoystickView extends View {
    public interface OnJoystickMoveListener {
        void onMove(float x, float y, int powerPercent);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();
    private OnJoystickMoveListener listener;
    private float knobX;
    private float knobY;
    private float centerX;
    private float centerY;
    private float radius;
    private float knobRadius;

    public JoystickView(Context context) {
        super(context);
    }

    public JoystickView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setOnJoystickMoveListener(OnJoystickMoveListener listener) {
        this.listener = listener;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        centerX = width / 2f;
        centerY = height / 2f;
        radius = Math.min(width, height) * 0.36f;
        knobRadius = radius * 0.28f;
        knobX = centerX;
        knobY = centerY;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(10));
        paint.setColor(Color.rgb(226, 232, 238));
        canvas.drawCircle(centerX, centerY, radius, paint);

        arcBounds.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(Color.rgb(67, 196, 107));
        canvas.drawArc(arcBounds, -105, 30, false, paint);
        paint.setColor(Color.rgb(227, 87, 87));
        canvas.drawArc(arcBounds, -15, 30, false, paint);
        paint.setColor(Color.rgb(242, 201, 76));
        canvas.drawArc(arcBounds, 75, 30, false, paint);
        paint.setColor(Color.rgb(66, 133, 244));
        canvas.drawArc(arcBounds, 165, 30, false, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);

        paint.setStrokeWidth(dp(2));
        paint.setColor(Color.rgb(184, 194, 204));
        for (int i = 0; i < 8; i++) {
            double angle = Math.toRadians(i * 45 - 90);
            float sx = centerX + (float) Math.cos(angle) * (radius * 0.52f);
            float sy = centerY + (float) Math.sin(angle) * (radius * 0.52f);
            float ex = centerX + (float) Math.cos(angle) * (radius * 1.18f);
            float ey = centerY + (float) Math.sin(angle) * (radius * 1.18f);
            canvas.drawLine(sx, sy, ex, ey, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(dp(12));
        paint.setColor(Color.rgb(23, 33, 43));
        canvas.drawText("ВПЕРЕД", centerX, centerY - radius - dp(22), paint);
        canvas.drawText("НАЗАД", centerX, centerY + radius + dp(34), paint);
        canvas.drawText("ВЛЕВО", centerX - radius - dp(44), centerY + dp(4), paint);
        canvas.drawText("ВПРАВО", centerX + radius + dp(48), centerY + dp(4), paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(255, 255, 255));
        canvas.drawCircle(knobX, knobY, knobRadius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(3));
        paint.setColor(Color.rgb(23, 33, 43));
        canvas.drawCircle(knobX, knobY, knobRadius, paint);
        paint.setStrokeWidth(dp(1));
        paint.setColor(Color.rgb(184, 194, 204));
        canvas.drawCircle(knobX, knobY, knobRadius * 0.68f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                updateKnob(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_MOVE:
                getParent().requestDisallowInterceptTouchEvent(true);
                updateKnob(event.getX(), event.getY());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                knobX = centerX;
                knobY = centerY;
                notifyMove();
                invalidate();
                performClick();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void updateKnob(float x, float y) {
        float dx = x - centerX;
        float dy = y - centerY;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance > radius) {
            dx = dx / distance * radius;
            dy = dy / distance * radius;
        }
        knobX = centerX + dx;
        knobY = centerY + dy;
        notifyMove();
        invalidate();
    }

    private void notifyMove() {
        if (listener == null || radius == 0) {
            return;
        }
        float x = (knobX - centerX) / radius;
        float y = -(knobY - centerY) / radius;
        int power = Math.round(Math.min(1f, (float) Math.sqrt(x * x + y * y)) * 100f);
        listener.onMove(x, y, power);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
