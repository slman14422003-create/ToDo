package com.todo.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import java.util.Random;

/** Plays synthesised focus sounds (no audio files): white / pink / brown noise, rain, a fan and a ticking clock. */
public class NoiseService extends Service {
    static final String A_PLAY = "app.todo.action.NOISE_PLAY", A_STOP = "app.todo.action.NOISE_STOP";
    static final String[] NAMES = {"ضجيج أبيض", "ضجيج وردي", "ضجيج بني (عميق)", "مطر", "مروحة", "تكتكة ساعة"};

    private static volatile AudioTrack live;
    private volatile boolean running;
    private Thread worker;

    static void play(Context c, int type) {
        Store.putI(c, "noise_type", type);
        Store.putB(c, "noise_on", true);
        Intent i = new Intent(c, NoiseService.class).setAction(A_PLAY).putExtra("type", type);
        try {
            ContextCompat.startForegroundService(c, i);
        } catch (Throwable t) {
            Store.putB(c, "noise_on", false);
        }
    }

    static void stop(Context c) {
        if (!Store.b(c, "noise_on", false)) return;
        Store.putB(c, "noise_on", false);
        c.stopService(new Intent(c, NoiseService.class));
    }

    static void setVolume(Context c, int percent) {
        Store.putI(c, "noise_vol", percent);
        AudioTrack t = live;
        if (t != null) {
            try {
                t.setVolume(percent / 100f);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        if (in != null && A_STOP.equals(in.getAction())) {
            Store.putB(this, "noise_on", false);
            stopSelf();
            return START_NOT_STICKY;
        }
        int type = in == null ? Store.i(this, "noise_type", 0) : in.getIntExtra("type", 0);
        PendingIntent stop = PendingIntent.getService(this, 3,
                new Intent(this, NoiseService.class).setAction(A_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new NotificationCompat.Builder(this, Notif.CH_NOISE)
                .setSmallIcon(R.drawable.ic_sound)
                .setContentTitle("أصوات التركيز")
                .setContentText(NAMES[Math.max(0, Math.min(NAMES.length - 1, type))])
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(Notif.openTab(this, NavBar.MORE))
                .addAction(0, "إيقاف", stop)
                .build();
        try {
            ServiceCompat.startForeground(this, 11, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } catch (Throwable t) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startWorker(type);
        return START_NOT_STICKY;
    }

    private void startWorker(final int type) {
        running = false;
        if (worker != null) {
            try {
                worker.join(400);
            } catch (InterruptedException ignored) {
            }
        }
        running = true;
        worker = new Thread(() -> generate(type), "noise");
        worker.start();
    }

    private void generate(int type) {
        final int rate = 22050;
        int min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bytes = Math.max(min, 16384);
        AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
        } catch (Throwable t) {
            return;
        }
        live = track;
        track.setVolume(Store.i(this, "noise_vol", 60) / 100f);
        track.play();

        Random rnd = new Random();
        short[] out = new short[2048];
        double b0 = 0, b1 = 0, b2 = 0, b3 = 0, b4 = 0, b5 = 0, b6 = 0, brown = 0, drop = 0, phase = 0;
        long n = 0;
        final int period = rate / 2;
        while (running) {
            for (int i = 0; i < out.length; i++) {
                double white = rnd.nextDouble() * 2.0 - 1.0;
                double s;
                switch (type) {
                    case 1:
                    case 3: {
                        b0 = 0.99886 * b0 + white * 0.0555179;
                        b1 = 0.99332 * b1 + white * 0.0750759;
                        b2 = 0.96900 * b2 + white * 0.1538520;
                        b3 = 0.86650 * b3 + white * 0.3104856;
                        b4 = 0.55000 * b4 + white * 0.5329522;
                        b5 = -0.7616 * b5 - white * 0.0168980;
                        double pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11;
                        b6 = white * 0.115926;
                        if (type == 3) {
                            if (rnd.nextDouble() < 0.0007) drop = 0.5 + 0.5 * rnd.nextDouble();
                            drop *= 0.992;
                            s = pink * 0.9 + white * drop * 0.45;
                        } else {
                            s = pink;
                        }
                        break;
                    }
                    case 2:
                        brown = (brown + 0.02 * white) / 1.02;
                        s = brown * 3.2;
                        break;
                    case 4:
                        brown = (brown + 0.02 * white) / 1.02;
                        phase += 2.0 * Math.PI * 110.0 / rate;
                        if (phase > 2.0 * Math.PI) phase -= 2.0 * Math.PI;
                        s = brown * 2.6 + Math.sin(phase) * 0.035;
                        break;
                    case 5: {
                        long j = n % period;
                        if (j < 320) {
                            double env = Math.exp(-j / 48.0);
                            double f = ((n / period) % 2 == 0) ? 1800.0 : 1350.0;
                            s = (Math.sin(2.0 * Math.PI * f * j / rate) * 0.6 + white * 0.4) * env * 0.75;
                        } else {
                            s = 0;
                        }
                        break;
                    }
                    default:
                        s = white * 0.3;
                        break;
                }
                n++;
                if (s > 1.0) s = 1.0;
                if (s < -1.0) s = -1.0;
                out[i] = (short) (s * 30000);
            }
            if (track.write(out, 0, out.length) < 0) break;
        }
        live = null;
        try {
            track.stop();
        } catch (Throwable ignored) {
        }
        track.release();
    }

    @Override
    public void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
