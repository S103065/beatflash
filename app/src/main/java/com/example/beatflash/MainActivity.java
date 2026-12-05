package com.example.beatflash;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_PERMS = 1;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private Button toggle;
    private View indicator;
    private GradientDrawable indicatorBg;
    private TextView status;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            boolean on = BeatService.running;
            toggle.setText(on ? "停止" : "開始");
            status.setText(on ? "聆聽中…請用另一個 App 播放音樂，手機音量開大一點"
                    : "按下「開始」後，再去播放音樂");
            boolean hit = System.currentTimeMillis() - BeatService.lastBeat < 90;
            indicatorBg.setColor(hit ? Color.parseColor("#FFD54F") : Color.parseColor("#37474F"));
            ui.postDelayed(this, 40);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        int pad = dp(24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(pad, dp(48), pad, pad);

        TextView title = new TextView(this);
        title.setText("節拍閃光燈");
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        indicator = new View(this);
        indicatorBg = new GradientDrawable();
        indicatorBg.setShape(GradientDrawable.OVAL);
        indicatorBg.setColor(Color.parseColor("#37474F"));
        indicator.setBackground(indicatorBg);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(140), dp(140));
        ip.topMargin = dp(32);
        ip.bottomMargin = dp(32);
        root.addView(indicator, ip);

        toggle = new Button(this);
        toggle.setTextSize(22);
        toggle.setText("開始");
        toggle.setOnClickListener(v -> onToggle());
        root.addView(toggle, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(64)));

        TextView sensLabel = new TextView(this);
        sensLabel.setText("靈敏度（閃不夠就往右，閃太多就往左）");
        sensLabel.setPadding(0, dp(32), 0, dp(8));
        root.addView(sensLabel);

        SeekBar sens = new SeekBar(this);
        sens.setMax(100);
        sens.setProgress(BeatService.sensitivity);
        sens.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                BeatService.sensitivity = p;
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        root.addView(sens);

        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(24), 0, 0);
        root.addView(status);

        setContentView(root);
    }

    private void onToggle() {
        if (BeatService.running) {
            stopService(new Intent(this, BeatService.class));
            BeatService.running = false;
            return;
        }
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)) {
            Toast.makeText(this, "這支手機沒有閃光燈", Toast.LENGTH_LONG).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.POST_NOTIFICATIONS}, REQ_PERMS);
            } else {
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_PERMS);
            }
            return;
        }
        startBeat();
    }

    private void startBeat() {
        Intent i = new Intent(this, BeatService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(i);
        } else {
            startService(i);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_PERMS) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startBeat();
        } else {
            Toast.makeText(this, "需要麥克風權限才能聽音樂節拍", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.post(poll);
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(poll);
        super.onPause();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
