package com.dexpet;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences prefs = getSharedPreferences("pet", MODE_PRIVATE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 48, 48, 48);

        text(box, "Buka aplikasi ini DI LAYAR DeX, lalu tekan Munculkan.\n"
                + "Ketuk kepala = elus, ketuk badan = ngobrol, ketuk 2x = menari/melambai, seret = pindah, tahan = tidur/bangun.");

        button(box, "1. Izinkan tampil di atas aplikasi lain", () -> startActivity(
                new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()))));

        button(box, "2. Pilih karakter (file .vrm)", () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("*/*");
            startActivityForResult(pick, 1);
        });

        button(box, "3. Munculkan karakter di layar ini", () -> {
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

        text(box, "Ukuran karakter (berlaku saat dimunculkan lagi):");
        SeekBar size = new SeekBar(this);
        size.setMax(150);
        size.setProgress(prefs.getInt("size", 50));
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                prefs.edit().putInt("size", value).apply();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(size);

        CheckBox sound = new CheckBox(this);
        sound.setText("Karakter bersuara");
        sound.setChecked(prefs.getBoolean("voice", true));
        sound.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean("voice", on).apply());
        box.addView(sound);

        button(box, "Atur alarm (aktif selama karakter tampil)", () -> new TimePickerDialog(this,
                (v, hour, minute) -> {
                    prefs.edit().putInt("alarm", hour * 60 + minute).apply();
                    Toast.makeText(this, "Alarm disimpan", Toast.LENGTH_SHORT).show();
                }, 7, 0, true).show());
        button(box, "Matikan alarm", () -> prefs.edit().remove("alarm").apply());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != 1 || result != RESULT_OK || data == null) return;
        // tutup karakter lama supaya model baru dimuat saat dimunculkan lagi
        stopService(new Intent(this, PetService.class));
        try (InputStream in = getContentResolver().openInputStream(data.getData());
             OutputStream out = new FileOutputStream(new File(getFilesDir(), "model.vrm"))) {
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            Toast.makeText(this, "Karakter tersimpan. Tekan Munculkan.", Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            Toast.makeText(this, "Gagal membaca file", Toast.LENGTH_LONG).show();
        }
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
