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
import android.speech.tts.TextToSpeech;
import android.view.Display;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;

import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

public class PetService extends Service {
    private static final long FRAME_MS = 33;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final String[] lines = {
            "Halo!", "Lagi mengerjakan apa?", "Semangat ngodingnya!", "Jangan lupa minum ya", "Aku temani di sini",
            "Istirahat sebentar yuk", "Hehe, geli!", "Sudah disimpan filenya?"
    };

    private final String[] pats = {"Hehe, enak dielus", "Aku senang!", "Lagi dong"};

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
    private float baseDensity;
    private TextToSpeech voice;
    private long nextReminder;
    private int lastAlarmDay = -1;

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
        baseDensity = ctx.getResources().getDisplayMetrics().density;
        density = baseDensity * (50 + prefs.getInt("size", 50)) / 100f;
        if (voice == null) voice = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                voice.setLanguage(new Locale("id", "ID"));
                voice.setPitch(1.6f);
            }
        });
        nextReminder = System.currentTimeMillis() + 30 * 60 * 1000;
        pet = new PetView(ctx);

        lp = new WindowManager.LayoutParams(
                px(PetView.W), px(PetView.H),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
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

    private void act(PetView.Pose pose, long millis, String text) {
        pet.pose = pose;
        nextDecision = System.currentTimeMillis() + millis;
        talk(text);
    }

    private void talk(String text) {
        pet.say(text);
        if (voice != null && prefs.getBoolean("voice", true)) {
            voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pet");
        }
    }

    private String greeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String part = hour < 11 ? "pagi" : hour < 15 ? "siang" : hour < 18 ? "sore" : "malam";
        return "Selamat " + part + "!";
    }

    private void checkTimers(long now) {
        if (dragging) return;
        Calendar c = Calendar.getInstance();
        int minute = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        if (minute == prefs.getInt("alarm", -1) && lastAlarmDay != c.get(Calendar.DAY_OF_YEAR)) {
            lastAlarmDay = c.get(Calendar.DAY_OF_YEAR);
            act(PetView.Pose.DANCE, 15000, "Alarm! Sudah waktunya!");
        } else if (now > nextReminder) {
            nextReminder = now + 30 * 60 * 1000;
            act(PetView.Pose.WAVE, 4000, "Waktunya minum air ya");
        }
    }

    private void setupTouch(Context ctx) {
        // kursor mouse DeX di atas karakter: dia menoleh mengikutinya
        pet.setOnHoverListener((v, e) -> {
            pet.look(e.getX() / v.getWidth() * 2 - 1);
            return false;
        });

        GestureDetector gestures = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            public boolean onDown(MotionEvent e) {
                return true;
            }
            public boolean onSingleTapConfirmed(MotionEvent e) {
                // bagian atas = kepala (elus), bawah = badan (ngobrol)
                if (e.getY() / pet.getHeight() * PetView.H < 130) {
                    act(PetView.Pose.PAT, 2500, pats[random.nextInt(pats.length)]);
                } else {
                    act(PetView.Pose.SIT, 4000, lines[random.nextInt(lines.length)]);
                }
                return true;
            }
            public boolean onDoubleTap(MotionEvent e) {
                if (random.nextBoolean()) act(PetView.Pose.DANCE, 6000, "Ayo menari!");
                else act(PetView.Pose.WAVE, 3000, greeting());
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

        checkTimers(now);

        if (pet.pose == PetView.Pose.WAVE || pet.pose == PetView.Pose.DANCE) {
            y = floor() - px(PetView.FEET_Y);
            if (now > nextDecision) {
                pet.pose = PetView.Pose.SIT;
                nextDecision = now + 8000;
            }
        } else if (pet.pose == PetView.Pose.PAT) {
            y = floor() - px(PetView.SEAT_Y);
            if (now > nextDecision) {
                pet.pose = PetView.Pose.SIT;
                nextDecision = now + 6000;
            }
        } else if (pet.pose == PetView.Pose.FALL) {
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
        pet.sync();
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
        return screen().height() - Math.round(prefs.getInt("bar", 56) * baseDensity);
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }

    private void removePet() {
        handler.removeCallbacks(loop);
        if (displays != null) displays.unregisterDisplayListener(listener);
        if (pet != null) {
            if (pet.isAttachedToWindow()) wm.removeViewImmediate(pet);
            pet.destroy();
        }
        pet = null;
    }

    @Override
    public void onDestroy() {
        if (voice != null) voice.shutdown();
        removePet();
        super.onDestroy();
    }
}
