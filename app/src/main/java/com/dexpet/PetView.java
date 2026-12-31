package com.dexpet;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Karakter chibi orisinal, digambar langsung dengan Canvas (satuan dp). */
public class PetView extends View {
    public enum Pose { SIT, WALK, DRAG, FALL, SLEEP }

    public static final int W = 160, H = 230, SEAT_Y = 170, FEET_Y = 214;

    private static final int HAIR = 0xFF5B4B8A, HAIR_LIGHT = 0xFF7E6BB5, SKIN = 0xFFFFE0CC,
            EYE = 0xFF2E8B83, JACKET = 0xFF2F9E8F, SKIRT = 0xFF33334D, SOCK = 0xFF4A4A68,
            SHOE = 0xFFE86A5C, LINE = 0xFF3A2E4F;

    public Pose pose = Pose.SIT;
    public int direction = 1;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String speech;
    private long speechUntil;

    public PetView(Context context) {
        super(context);
    }

    public void say(String text) {
        speech = text;
        speechUntil = System.currentTimeMillis() + 2500;
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.currentTimeMillis();
        float scale = getWidth() / (float) W;
        c.save();
        c.scale(scale, scale);

        float swing = (float) Math.sin(now / (pose == Pose.WALK ? 110.0 : 400.0));
        float breathe = (float) Math.sin(now / 600.0) * 1.5f;

        // rambut belakang
        fill(HAIR);
        c.drawRoundRect(40, 56 + breathe, 120, 146 + breathe, 36, 36, paint);
        // kuncir samping
        c.drawCircle(122 + swing * 2, 92 + breathe, 15, paint);
        c.drawCircle(128 + swing * 4, 112 + breathe, 10, paint);

        drawLegs(c, swing);

        // rok dan jaket
        fill(SKIRT);
        Path skirt = new Path();
        skirt.moveTo(64, 152);
        skirt.lineTo(96, 152);
        skirt.lineTo(108, 174);
        skirt.lineTo(52, 174);
        skirt.close();
        c.drawPath(skirt, paint);
        fill(JACKET);
        c.drawRoundRect(60, 118 + breathe, 100, 160, 14, 14, paint);
        fill(0xFFFFFFFF);
        c.drawRect(74, 120 + breathe, 86, 150, paint);
        fill(SHOE);
        c.drawCircle(80, 128 + breathe, 4, paint);

        // lengan
        boolean up = pose == Pose.DRAG || pose == Pose.FALL;
        stroke(JACKET, 11);
        c.drawLine(63, 128 + breathe, up ? 40 : 52, up ? 108 : 156, paint);
        c.drawLine(97, 128 + breathe, up ? 120 : 108, up ? 108 : 156, paint);
        fill(SKIN);
        c.drawCircle(up ? 40 : 52, up ? 108 : 157, 6, paint);
        c.drawCircle(up ? 120 : 108, up ? 108 : 157, 6, paint);

        // kepala
        float hy = 88 + breathe + (pose == Pose.SLEEP ? 5 : 0);
        fill(SKIN);
        c.drawCircle(80, hy, 33, paint);
        // poni
        fill(HAIR);
        c.drawArc(44, hy - 38, 116, hy + 22, 180, 180, true, paint);
        Path bangs = new Path();
        bangs.moveTo(46, hy - 10);
        bangs.lineTo(56, hy + 2);
        bangs.lineTo(64, hy - 12);
        bangs.lineTo(76, hy - 2);
        bangs.lineTo(86, hy - 14);
        bangs.lineTo(102, hy);
        bangs.lineTo(114, hy - 10);
        bangs.close();
        c.drawPath(bangs, paint);
        stroke(HAIR_LIGHT, 4);
        c.drawArc(56, hy - 32, 104, hy, 205, 70, false, paint);

        drawFace(c, hy, now);
        c.restore();

        if (speech != null && now < speechUntil) drawBubble(c, scale);
    }

    private void drawLegs(Canvas c, float swing) {
        float leftX, leftY, rightX, rightY;
        if (pose == Pose.WALK) {
            leftX = 70 + swing * 12;
            rightX = 90 - swing * 12;
            leftY = FEET_Y - Math.max(0, swing) * 6;
            rightY = FEET_Y - Math.max(0, -swing) * 6;
        } else {
            float kick = pose == Pose.SLEEP ? 0 : swing * 7;
            leftX = 66 + kick;
            rightX = 94 - kick;
            leftY = rightY = FEET_Y - 4;
        }
        stroke(SOCK, 11);
        c.drawLine(70, 168, leftX, leftY, paint);
        c.drawLine(90, 168, rightX, rightY, paint);
        fill(SHOE);
        c.drawOval(leftX - 9, leftY - 4, leftX + 9, leftY + 8, paint);
        c.drawOval(rightX - 9, rightY - 4, rightX + 9, rightY + 8, paint);
    }

    private void drawFace(Canvas c, float hy, long now) {
        float look = pose == Pose.WALK ? direction * 4 : 0;
        boolean closed = pose == Pose.SLEEP || now % 3500 < 150;
        float ey = hy + 8;
        for (float ex : new float[]{66 + look, 94 + look}) {
            if (closed) {
                stroke(LINE, 2.5f);
                c.drawArc(ex - 7, ey - 6, ex + 7, ey + 4, 20, 140, false, paint);
            } else {
                fill(EYE);
                c.drawOval(ex - 6, ey - 8, ex + 6, ey + 8, paint);
                fill(0xFFFFFFFF);
                c.drawCircle(ex - 2, ey - 3, 2.5f, paint);
            }
        }
        fill(0x66FF7A8A);
        c.drawCircle(56 + look, hy + 19, 5, paint);
        c.drawCircle(104 + look, hy + 19, 5, paint);
        stroke(LINE, 2);
        if (pose == Pose.DRAG) {
            c.drawCircle(80 + look, hy + 22, 4, paint);
        } else {
            c.drawArc(74 + look, hy + 16, 86 + look, hy + 25, 20, 140, false, paint);
        }
    }

    private void drawBubble(Canvas c, float scale) {
        c.save();
        c.scale(scale, scale);
        paint.setTextSize(12);
        paint.setTextAlign(Paint.Align.CENTER);
        float half = Math.min(78, paint.measureText(speech) / 2 + 10);
        fill(0xF2FFFFFF);
        c.drawRoundRect(80 - half, 14, 80 + half, 42, 14, 14, paint);
        fill(LINE);
        c.drawText(speech, 80, 32, paint);
        c.restore();
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void stroke(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(width);
        paint.setColor(color);
    }
}
