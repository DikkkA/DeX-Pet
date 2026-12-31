package com.dexpet;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Display;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;

import java.util.Random;

public class PetService extends Service {
    private static final long FRAME_MS = 33;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final String[] lines = {
            "Halo!", "Semangat ngodingnya!", "Jangan lupa minum ya", "Aku temani di sini",
            "Istirahat sebentar yuk", "Hehe, geli!", "Sudah disimpan filenya?"
    };

    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private PetView pet;
    private SharedPreferences prefs;
    private DisplayManager displays;
    private int displayId;
    private float density, x, y, fallSpeed, grabX, grabY;
    private int direction = 1;
    private long nextDecision;
    private boolean dragging;

    private final DisplayManager.DisplayListener listener = new DisplayManager.DisplayListener() {
        public void onDisplayAdded(int id) { }
        public void onDisplayChanged(int id) { }
        public void onDisplayRemoved(int id) {
            if (id == displayId) stopSelf();
        }
    };

    private final Runnable loop = new Runnable() {
        public void run() {
            step();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "pet", "DeX Pet", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "pet")
                .setSmallIcon(android.R.drawable.star_big_on)
                .setContentTitle("DeX Pet aktif")
                .build());

        removePet();
        prefs = getSharedPreferences("pet", MODE_PRIVATE);
        displays = getSystemService(DisplayManager.class);
        displayId = intent.getIntExtra("display", Display.DEFAULT_DISPLAY);
        Display display = displays.getDisplay(displayId);
        if (display == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        // Window context supaya overlay muncul di layar DeX, bukan di layar HP
        Context ctx = createDisplayContext(display).createWindowContext(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        wm = ctx.getSystemService(WindowManager.class);
        density = ctx.getResources().getDisplayMetrics().density;
        pet = new PetView(ctx);

        lp = new WindowManager.LayoutParams(
                px(PetView.W), px(PetView.H),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.setFitInsetsTypes(0);

        Rect screen = screen();
        x = screen.width() * 0.7f;
        y = floor() - px(PetView.SEAT_Y);
        lp.x = (int) x;
        lp.y = (int) y;
        setupTouch(ctx);
        wm.addView(pet, lp);

        displays.registerDisplayListener(listener, handler);
        nextDecision = System.currentTimeMillis() + 5000;
        handler.post(loop);
        return START_NOT_STICKY;
    }

    private void setupTouch(Context ctx) {
        GestureDetector gestures = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            public boolean onDown(MotionEvent e) {
                return true;
            }
            public boolean onSingleTapConfirmed(MotionEvent e) {
                pet.say(lines[random.nextInt(lines.length)]);
                nextDecision = System.currentTimeMillis() + 4000;
                if (pet.pose == PetView.Pose.SLEEP) pet.pose = PetView.Pose.SIT;
                return true;
            }
            public boolean onDoubleTap(MotionEvent e) {
                pet.say("Yeay!");
                pet.pose = PetView.Pose.FALL;
                fallSpeed = -px(14);
                return true;
            }
            public void onLongPress(MotionEvent e) {
                if (dragging) return;
                boolean asleep = pet.pose == PetView.Pose.SLEEP;
                pet.pose = asleep ? PetView.Pose.SIT : PetView.Pose.SLEEP;
                pet.say(asleep ? "Sudah bangun!" : "Zzz...");
            }
        });

        pet.setOnTouchListener((v, e) -> {
            gestures.onTouchEvent(e);
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                grabX = e.getRawX() - x;
                grabY = e.getRawY() - y;
            } else if (action == MotionEvent.ACTION_MOVE) {
                float dx = e.getRawX() - grabX;
                float dy = e.getRawY() - grabY;
                if (dragging || Math.hypot(dx - x, dy - y) > px(8)) {
                    dragging = true;
                    pet.pose = PetView.Pose.DRAG;
                    x = dx;
                    y = dy;
                    move();
                }
            } else if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && dragging) {
                dragging = false;
                pet.pose = PetView.Pose.FALL;
                fallSpeed = 0;
            }
            return true;
        });
    }

    private void step() {
        long now = System.currentTimeMillis();
        Rect screen = screen();
        float maxX = Math.max(0, screen.width() - px(PetView.W));

        if (pet.pose == PetView.Pose.FALL) {
            fallSpeed += px(2);
            y += fallSpeed;
            float ground = floor() - px(PetView.SEAT_Y);
            if (y >= ground && fallSpeed > 0) {
                y = ground;
                pet.pose = PetView.Pose.SIT;
                nextDecision = now + 4000;
            }
        } else if (pet.pose == PetView.Pose.WALK) {
            x += direction * px(2);
            if (x <= 0) direction = 1;
            if (x >= maxX) direction = -1;
            pet.direction = direction;
            y = floor() - px(PetView.FEET_Y);
            if (now > nextDecision) {
                pet.pose = PetView.Pose.SIT;
                nextDecision = now + 8000 + random.nextInt(12000);
            }
        } else if (pet.pose == PetView.Pose.SIT) {
            y = floor() - px(PetView.SEAT_Y);
            if (now > nextDecision) {
                pet.pose = PetView.Pose.WALK;
                direction = random.nextBoolean() ? 1 : -1;
                nextDecision = now + 3000 + random.nextInt(4000);
            }
        }

        if (!dragging) x = Math.max(0, Math.min(x, maxX));
        move();
        pet.invalidate();
    }

    private void move() {
        if (lp.x == (int) x && lp.y == (int) y) return;
        lp.x = (int) x;
        lp.y = (int) y;
        wm.updateViewLayout(pet, lp);
    }

    private Rect screen() {
        return wm.getMaximumWindowMetrics().getBounds();
    }

    private float floor() {
        return screen().height() - px(prefs.getInt("bar", 56));
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }

    private void removePet() {
        handler.removeCallbacks(loop);
        if (displays != null) displays.unregisterDisplayListener(listener);
        if (pet != null && pet.isAttachedToWindow()) wm.removeViewImmediate(pet);
        pet = null;
    }

    @Override
    public void onDestroy() {
        removePet();
        super.onDestroy();
    }
}
