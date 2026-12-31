package com.dexpet;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences prefs = getSharedPreferences("pet", MODE_PRIVATE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 48, 48, 48);

        text(box, "Buka aplikasi ini DI LAYAR DeX, lalu tekan Munculkan.\n"
                + "Ketuk = bicara, ketuk 2x = lompat, seret = pindah, tahan = tidur/bangun.");

        button(box, "1. Izinkan tampil di atas aplikasi lain", () -> startActivity(
                new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));

        button(box, "2. Munculkan karakter di layar ini", () -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Izinkan dulu lewat tombol 1", Toast.LENGTH_LONG).show();
                return;
            }
            Intent i = new Intent(this, PetService.class);
            i.putExtra("display", getDisplay().getDisplayId());
            startForegroundService(i);
        });

        button(box, "Sembunyikan", () -> stopService(new Intent(this, PetService.class)));

        text(box, "Tinggi bar DeX (geser sampai karakter pas duduk di atasnya):");
        SeekBar bar = new SeekBar(this);
        bar.setMax(160);
        bar.setProgress(prefs.getInt("bar", 56));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                prefs.edit().putInt("bar", value).apply();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(bar);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void text(LinearLayout box, String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setPadding(0, 16, 0, 16);
        box.addView(t);
    }

    private void button(LinearLayout box, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
    }
}
