package com.robotcontrol.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class SplashActivity extends AppCompatActivity {
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        ProgressBar progress = findViewById(R.id.splashProgress);
        TextView search = findViewById(R.id.stepSearchText);
        TextView connect = findViewById(R.id.stepConnectText);
        TextView done = findViewById(R.id.stepDoneText);

        handler.postDelayed(() -> {
            progress.setProgress(38);
            search.setText("● Поиск устройства...");
        }, 350);
        handler.postDelayed(() -> {
            progress.setProgress(72);
            connect.setText("● Подключение...");
            connect.setTextColor(getColorCompat(R.color.ink));
        }, 900);
        handler.postDelayed(() -> {
            progress.setProgress(100);
            done.setText("● Соединение установлено.");
            done.setTextColor(getColorCompat(R.color.green));
        }, 1450);
        handler.postDelayed(() -> {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }, 1900);
    }

    private int getColorCompat(int colorId) {
        return getResources().getColor(colorId, getTheme());
    }
}
