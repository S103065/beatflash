package com.example.beatflash;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class BeatService extends Service {

    public static volatile boolean running = false;
    public static volatile int sensitivity = 60;
    public static volatile long lastBeat = 0;

    private static final String CHANNEL_ID = "beatflash";
    private static final int SAMPLE_RATE = 44100;
    private static final int FRAME = 1024;
    private static final long FLASH_MS = 70;
    private static final long MIN_BEAT_GAP_MS = 180;

    private final Handler main = new Handler(Looper.getMainLooper());
    private CameraManager cameraManager;
    private String torchId;
    private Thread worker;

    private final Runnable torchOff = new Runnable() {
        @Override
        public void run() {
            setTorch(false);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        cameraManager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        torchId = findTorchCamera();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startAsForeground();
        if (!running) {
            running = true;
            worker = new Thread(this::listenLoop, "beat-listener");
            worker.start();
        }
        return START_NOT_STICKY;
    }

    private void startAsForeground() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "節拍閃光燈", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
            b = new Notification.Builder(this, CHANNEL_ID);
        } else {
            b = new Notification.Builder(this);
        }
        PendingIntent open = PendingIntent.getActivity(
                this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification n = b.setContentTitle("節拍閃光燈運作中")
                .setContentText("點一下回到 App 可以關閉")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, n);
        }
    }

    private void listenLoop() {
        int minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord rec;
        try {
            rec = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minBuf, FRAME * 4));
        } catch (SecurityException e) {
            running = false;
            stopSelf();
            return;
        }
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            running = false;
            stopSelf();
            return;
        }

        rec.startRecording();

        short[] buf = new short[FRAME];
        double[] hist = new double[43];
        int hi = 0, filled = 0;
        double sum = 0;
        float lp = 0f;
        final float alpha = 0.0277f;
        long lastFlash = 0;

        while (running) {
            int n = rec.read(buf, 0, FRAME);
            if (n <= 0) continue;

            double e = 0;
            for (int i = 0; i < n; i++) {
                lp += alpha * (buf[i] - lp);
                e += (double) lp * lp;
            }
            e /= n;

            double avg = filled > 0 ? sum / filled : e;
            sum -= hist[hi];
            hist[hi] = e;
            sum += e;
            hi = (hi + 1) % hist.length;
            if (filled < hist.length) filled++;

            double rms = Math.sqrt(e);
            double factor = 2.2 - 1.05 * (sensitivity / 100.0);
            double floor = 600 - 4.0 * sensitivity;
            long now = System.currentTimeMillis();

            if (filled >= 10 && rms > floor && Math.sqrt(avg) > floor * 0.4
                    && e > avg * factor
                    && now - lastFlash > MIN_BEAT_GAP_MS) {
                lastFlash = now;
                lastBeat = now;
                main.post(() -> {
                    setTorch(true);
                    main.removeCallbacks(torchOff);
                    main.postDelayed(torchOff, FLASH_MS);
                });
            }
        }

        try {
            rec.stop();
        } catch (IllegalStateException ignored) {
        }
        rec.release();
    }

    private String findTorchCamera() {
        try {
            for (String id : cameraManager.getCameraIdList()) {
                CameraCharacteristics c = cameraManager.getCameraCharacteristics(id);
                Boolean flash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash) return id;
            }
        } catch (CameraAccessException ignored) {
        }
        return null;
    }

    private void setTorch(boolean on) {
        if (torchId == null) return;
        try {
            cameraManager.setTorchMode(torchId, on);
        } catch (CameraAccessException | IllegalArgumentException ignored) {
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        if (worker != null) {
            try {
                worker.join(500);
            } catch (InterruptedException ignored) {
            }
        }
        main.removeCallbacks(torchOff);
        setTorch(false);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
