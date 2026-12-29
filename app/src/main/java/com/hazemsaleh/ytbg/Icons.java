package com.hazemsaleh.ytbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

public class Icons extends View {

    public static final int HOME = 1, SEARCH = 2, LIB = 3, SET = 4, PLAY = 5, PAUSE = 6, NEXT = 7,
            PREV = 8, HEART = 9, HEART_FILL = 10, BACK = 11, DOTS = 12, DOWN = 13, CHECK = 14, WAVE = 15;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int type;
    private float size;

    public Icons(Context c, int type, float sizeDp, int color) {
        super(c);
        this.type = type;
        this.size = sizeDp;
        p.setColor(color);
        p.setStrokeWidth(sizeDp * 0.085f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setType(int t, int color) { type = t; p.setColor(color); invalidate(); }

    @Override
    protected void onMeasure(int w, int h) {
        int px = Math.round(size * getResources().getDisplayMetrics().density);
        setMeasuredDimension(px, px);
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = getWidth();
        float k = s / 24f;
        c.save();
        c.scale(k, k);
        Path path = new Path();
        switch (type) {
            case HOME:
                path.moveTo(3, 10.5f); path.lineTo(12, 3); path.lineTo(21, 10.5f);
                path.moveTo(5.5f, 9.5f); path.lineTo(5.5f, 20); path.lineTo(18.5f, 20); path.lineTo(18.5f, 9.5f);
                c.drawPath(path, p);
                break;
            case SEARCH:
                c.drawCircle(11, 11, 7, p);
                path.moveTo(16.5f, 16.5f); path.lineTo(21, 21);
                c.drawPath(path, p);
                break;
            case LIB:
                path.moveTo(4, 4.8f); path.lineTo(20, 4.8f);
                path.moveTo(4, 12); path.lineTo(20, 12);
                path.moveTo(4, 19.2f); path.lineTo(20, 19.2f);
                c.drawPath(path, p);
                break;
            case SET:
                path.moveTo(4, 7); path.lineTo(20, 7);
                path.moveTo(4, 12); path.lineTo(20, 12);
                path.moveTo(4, 17); path.lineTo(20, 17);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(9, 7, 2.1f, p);
                c.drawCircle(15, 12, 2.1f, p);
                c.drawCircle(9, 17, 2.1f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case PLAY:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(8, 5.5f); path.lineTo(19, 12); path.lineTo(8, 18.5f); path.close();
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case PAUSE:
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(7.5f, 6, 10.6f, 18), 1.4f, 1.4f, p);
                c.drawRoundRect(new RectF(13.4f, 6, 16.5f, 18), 1.4f, 1.4f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case NEXT:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(6, 6); path.lineTo(16, 12); path.lineTo(6, 18); path.close();
                c.drawPath(path, p);
                c.drawRoundRect(new RectF(17.4f, 6, 19.4f, 18), 1f, 1f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case PREV:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(18, 6); path.lineTo(8, 12); path.lineTo(18, 18); path.close();
                c.drawPath(path, p);
                c.drawRoundRect(new RectF(4.6f, 6, 6.6f, 18), 1f, 1f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case HEART:
            case HEART_FILL:
                path.moveTo(12, 20);
                path.cubicTo(4, 15, 4, 9.4f, 7.4f, 7.6f);
                path.cubicTo(9.6f, 6.4f, 11.4f, 7.6f, 12, 8.8f);
                path.cubicTo(12.6f, 7.6f, 14.4f, 6.4f, 16.6f, 7.6f);
                path.cubicTo(20, 9.4f, 20, 15, 12, 20);
                path.close();
                if (type == HEART_FILL) { p.setStyle(Paint.Style.FILL); c.drawPath(path, p); p.setStyle(Paint.Style.STROKE); }
                else c.drawPath(path, p);
                break;
            case BACK:
                path.moveTo(15, 5); path.lineTo(8, 12); path.lineTo(15, 19);
                c.drawPath(path, p);
                break;
            case DOTS:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(5, 12, 1.7f, p); c.drawCircle(12, 12, 1.7f, p); c.drawCircle(19, 12, 1.7f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case DOWN:
                path.moveTo(12, 4); path.lineTo(12, 15);
                path.moveTo(7.5f, 10.5f); path.lineTo(12, 15); path.lineTo(16.5f, 10.5f);
                path.moveTo(5, 19); path.lineTo(19, 19);
                c.drawPath(path, p);
                break;
            case CHECK:
                path.moveTo(4, 12.5f); path.lineTo(9.5f, 18); path.lineTo(20, 6.5f);
                c.drawPath(path, p);
                break;
            case WAVE:
                path.moveTo(3, 12); path.lineTo(5, 12);
                path.moveTo(8, 8); path.lineTo(8, 16);
                path.moveTo(12, 5); path.lineTo(12, 19);
                path.moveTo(16, 9); path.lineTo(16, 15);
                path.moveTo(19.5f, 11); path.lineTo(21, 11);
                c.drawPath(path, p);
                break;
        }
        c.restore();
    }
}
