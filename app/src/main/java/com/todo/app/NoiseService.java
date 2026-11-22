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

/**
 * Plays calm, synthesised ambience (no audio files, no internet): soft rain, rain on a window, gentle waves,
 * a breeze, a brook, a quiet night, a warm relaxing pad and meditation bells. Everything is low-pass filtered
 * and slowly modulated so nothing hisses or sounds harsh, and every sound fades in softly.
 */
public class NoiseService extends Service {
    static final String A_PLAY = "app.todo.action.NOISE_PLAY", A_STOP = "app.todo.action.NOISE_STOP";
    static final String[] NAMES = {"مطر خفيف", "مطر على النافذة", "أمواج هادئة", "نسمة ريح", "جدول ماء", "ليلة هادئة", "نغمات استرخاء", "أجراس تأمل"};
    static final String[] DESC = {"زخّات ناعمة ومريحة", "قطرات هادئة على الزجاج", "مدّ وجزر بطيء", "هواء خفيف بين الأشجار", "ماء جاري بصوت ناعم", "صراصير بعيدة وسكون", "أنغام دافئة طويلة", "رنّات ناعمة تبعث الهدوء"};
    static final int COUNT = NAMES.length;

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

    static String name(Context c) {
        return NAMES[Math.max(0, Math.min(COUNT - 1, Store.i(c, "noise_type", 0)))];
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
        type = Math.max(0, Math.min(COUNT - 1, type));
        PendingIntent stop = PendingIntent.getService(this, 3,
                new Intent(this, NoiseService.class).setAction(A_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new NotificationCompat.Builder(this, Notif.CH_NOISE)
                .setSmallIcon(R.drawable.ic_sound)
                .setContentTitle("أصوات التركيز")
                .setContentText(NAMES[type])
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
                worker.join(600);
            } catch (InterruptedException ignored) {
            }
        }
        running = true;
        worker = new Thread(() -> generate(type), "noise");
        worker.start();
    }

    // ------------------------------------------------------------------ synthesis

    private static final int RATE = 22050;

    /** One-pole low-pass: cutoff in Hz. */
    private static double lpCoef(double hz) {
        return 1.0 - Math.exp(-2.0 * Math.PI * hz / RATE);
    }

    /** A source of one mono sample at a time, values roughly in -1..1 and already soft. */
    private interface Voice {
        double next();
    }

    private static final class Drops {
        // a small pool of short sine "plinks" or soft thuds that make rain drops
        final double[] f = new double[28], a = new double[28], ph = new double[28], dec = new double[28];
        final Random rnd;
        final double rate, loF, hiF, loD, hiD, amp;

        Drops(Random rnd, double perSecond, double loF, double hiF, double loD, double hiD, double amp) {
            this.rnd = rnd;
            this.rate = perSecond / RATE;
            this.loF = loF;
            this.hiF = hiF;
            this.loD = loD;
            this.hiD = hiD;
            this.amp = amp;
        }

        double next() {
            if (rnd.nextDouble() < rate) {
                for (int i = 0; i < f.length; i++) {
                    if (a[i] < 0.0005) {
                        f[i] = loF + (hiF - loF) * rnd.nextDouble();
                        a[i] = amp * (0.25 + 0.75 * rnd.nextDouble());
                        ph[i] = 0;
                        dec[i] = Math.exp(-1.0 / (loD + (hiD - loD) * rnd.nextDouble()));
                        break;
                    }
                }
            }
            double s = 0;
            for (int i = 0; i < f.length; i++) {
                if (a[i] > 0.0005) {
                    ph[i] += 2.0 * Math.PI * f[i] / RATE;
                    f[i] *= 1.00006; // tiny upward glide, like a real drop
                    s += Math.sin(ph[i]) * a[i];
                    a[i] *= dec[i];
                }
            }
            return s;
        }
    }

    private Voice makeVoice(int type, Random rnd) {
        switch (type) {
            case 1:
                return windowRain(rnd);
            case 2:
                return waves(rnd);
            case 3:
                return breeze(rnd);
            case 4:
                return brook(rnd);
            case 5:
                return night(rnd);
            case 6:
                return pad(rnd);
            case 7:
                return bells(rnd);
            default:
                return softRain(rnd);
        }
    }

    /** Soft rain: warm filtered hiss plus very gentle drops. */
    private Voice softRain(final Random rnd) {
        final double a1 = lpCoef(2600), a2 = lpCoef(90), a3 = lpCoef(0.15);
        final double[] s = new double[4];
        final Drops d = new Drops(rnd, 38, 1400, 3200, 90, 260, 0.05);
        return () -> {
            double w = rnd.nextDouble() * 2 - 1;
            s[0] += a1 * (w - s[0]);
            s[1] += a2 * (s[0] - s[1]);
            double band = s[0] - s[1];           // remove rumble
            s[2] += a3 * ((rnd.nextDouble() * 2 - 1) - s[2]); // very slow intensity drift
            double swell = 0.85 + 0.6 * s[2];
            return band * 0.55 * swell + d.next();
        };
    }

    /** Rain on a window: darker hiss with rounder, lower drops. */
    private Voice windowRain(final Random rnd) {
        final double a1 = lpCoef(1500), a2 = lpCoef(120);
        final double[] s = new double[2];
        final Drops d = new Drops(rnd, 11, 420, 1100, 380, 900, 0.085);
        final Drops d2 = new Drops(rnd, 30, 1600, 3000, 90, 200, 0.03);
        return () -> {
            double w = rnd.nextDouble() * 2 - 1;
            s[0] += a1 * (w - s[0]);
            s[1] += a2 * (s[0] - s[1]);
            return (s[0] - s[1]) * 0.32 + d.next() + d2.next();
        };
    }

    /** Waves: noise whose loudness and brightness swell slowly, with a soft foam tail. */
    private Voice waves(final Random rnd) {
        final double[] s = new double[3];
        final double[] n = {0};
        final double w1 = 2.0 * Math.PI / (RATE * 9.0), w2 = 2.0 * Math.PI / (RATE * 13.7);
        return () -> {
            n[0] += 1;
            double sw = 0.5 + 0.5 * Math.sin(w1 * n[0]);
            double sw2 = 0.5 + 0.5 * Math.sin(w2 * n[0] + 1.3);
            double e = Math.pow(0.6 * sw + 0.4 * sw2, 2.0);          // slow swell
            double cutoff = 280 + 1100 * e;                         // brighter as it breaks
            double a = lpCoef(cutoff);
            double w = rnd.nextDouble() * 2 - 1;
            s[0] += a * (w - s[0]);
            s[1] += a * (s[0] - s[1]);
            s[2] += lpCoef(60) * (s[1] - s[2]);
            return (s[1] - s[2]) * (0.25 + 1.5 * e);
        };
    }

    /** Breeze: band of air with a slowly wandering centre and strength. */
    private Voice breeze(final Random rnd) {
        final double[] s = new double[4];
        final double[] n = {0};
        final double w1 = 2.0 * Math.PI / (RATE * 11.0), w2 = 2.0 * Math.PI / (RATE * 7.3), w3 = 2.0 * Math.PI / (RATE * 19.0);
        return () -> {
            n[0] += 1;
            double g = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(w1 * n[0])) * (0.55 + 0.45 * Math.sin(w3 * n[0] + 0.7));
            double hz = 350 + 450 * (0.5 + 0.5 * Math.sin(w2 * n[0]));
            double a = lpCoef(hz);
            double w = rnd.nextDouble() * 2 - 1;
            s[0] += a * (w - s[0]);
            s[1] += a * (s[0] - s[1]);
            s[2] += lpCoef(70) * (s[1] - s[2]);
            return (s[1] - s[2]) * g * 1.6;
        };
    }

    /** Brook: smooth water body plus little rising "bubble" tones. */
    private Voice brook(final Random rnd) {
        final double a1 = lpCoef(1800), a2 = lpCoef(260);
        final double[] s = new double[3];
        final double[] f = new double[10], amp = new double[10], ph = new double[10];
        return () -> {
            double w = rnd.nextDouble() * 2 - 1;
            s[0] += a1 * (w - s[0]);
            s[1] += a2 * (s[0] - s[1]);
            double base = (s[0] - s[1]) * 0.34;
            if (rnd.nextDouble() < 22.0 / RATE) {
                for (int i = 0; i < f.length; i++) {
                    if (amp[i] < 0.001) {
                        f[i] = 500 + 900 * rnd.nextDouble();
                        amp[i] = 0.025 + 0.04 * rnd.nextDouble();
                        ph[i] = 0;
                        break;
                    }
                }
            }
            double b = 0;
            for (int i = 0; i < f.length; i++) {
                if (amp[i] > 0.001) {
                    ph[i] += 2.0 * Math.PI * f[i] / RATE;
                    f[i] *= 1.00028; // bubbles glide upward
                    b += Math.sin(ph[i]) * amp[i];
                    amp[i] *= 0.9993;
                }
            }
            return base + b;
        };
    }

    /** Quiet night: faint wind plus distant, soft cricket chirps. */
    private Voice night(final Random rnd) {
        final double a1 = lpCoef(420);
        final double[] s = new double[2];
        final double[] n = {0};
        final double[] ph = {0, 0};
        return () -> {
            n[0] += 1;
            double w = rnd.nextDouble() * 2 - 1;
            s[0] += a1 * (w - s[0]);
            s[1] += lpCoef(50) * (s[0] - s[1]);
            double air = (s[0] - s[1]) * 0.22;
            // two crickets with slightly different pitch and rhythm: bursts of three quick chirps
            double t = n[0] / RATE;
            double c = 0;
            for (int k = 0; k < 2; k++) {
                double period = k == 0 ? 1.9 : 2.7;
                double pos = (t + k * 0.8) % period;
                double env = 0;
                if (pos < 0.42) {
                    double chirp = (pos * 7.5) % 1.0;           // 3 chirps in ~0.4 s
                    env = chirp < 0.55 ? Math.sin(Math.PI * chirp / 0.55) : 0;
                    env *= env;
                }
                ph[k] += 2.0 * Math.PI * (k == 0 ? 4300.0 : 4650.0) / RATE;
                c += Math.sin(ph[k]) * env * 0.022;
            }
            return air + c;
        };
    }

    /** Relaxing pad: a slow, warm chord of sine tones that gently breathe. */
    private Voice pad(final Random rnd) {
        final double[] hz = {110.0, 164.81, 220.0, 277.18, 329.63, 440.0};
        final double[] gain = {0.34, 0.22, 0.2, 0.12, 0.1, 0.05};
        final double[] ph = new double[hz.length];
        final double[] n = {0};
        return () -> {
            n[0] += 1;
            double s = 0;
            for (int i = 0; i < hz.length; i++) {
                double breathe = 0.6 + 0.4 * Math.sin(2.0 * Math.PI * (n[0] / RATE) / (7.0 + i * 2.3) + i);
                double detune = 1.0 + 0.0012 * Math.sin(2.0 * Math.PI * (n[0] / RATE) / (11.0 + i));
                ph[i] += 2.0 * Math.PI * hz[i] * detune / RATE;
                s += Math.sin(ph[i]) * gain[i] * breathe;
            }
            return s * 0.42;
        };
    }

    /** Meditation bells: a soft struck bowl every few seconds, long natural decay. */
    private Voice bells(final Random rnd) {
        final double[] notes = {196.0, 220.0, 261.63, 293.66, 329.63};
        final double[] ratio = {1.0, 2.76, 5.4};
        final double[] mix = {1.0, 0.35, 0.12};
        final double[] dec = {0.99998, 0.99993, 0.99985};
        final int voices = 4;
        final double[][] ph = new double[voices][3];
        final double[][] amp = new double[voices][3];
        final double[] base = new double[voices];
        final long[] next = {RATE / 2};
        final long[] n = {0};
        final double[] s2 = {0};
        return () -> {
            n[0] += 1;
            if (n[0] >= next[0]) {
                int v = 0;
                for (int i = 0; i < voices; i++) if (amp[i][0] < amp[v][0]) v = i;
                base[v] = notes[rnd.nextInt(notes.length)];
                for (int k = 0; k < 3; k++) {
                    amp[v][k] = 0.2 * mix[k];
                    ph[v][k] = 0;
                }
                next[0] = n[0] + (long) (RATE * (5.5 + 4.5 * rnd.nextDouble()));
            }
            double s = 0;
            for (int v = 0; v < voices; v++) {
                if (amp[v][0] < 0.0003) continue;
                for (int k = 0; k < 3; k++) {
                    ph[v][k] += 2.0 * Math.PI * base[v] * ratio[k] / RATE;
                    s += Math.sin(ph[v][k]) * amp[v][k];
                    amp[v][k] *= dec[k];
                }
            }
            s2[0] += lpCoef(2500) * (s - s2[0]); // keep the strike soft
            return s2[0];
        };
    }

    private void generate(int type) {
        int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bytes = Math.max(min, 32768);
        AudioTrack track;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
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
        Voice voice = makeVoice(type, rnd);
        short[] out = new short[2048];
        long n = 0;
        final long fadeIn = RATE * 3L;   // 3 seconds soft fade-in
        double smooth = 0;
        while (running) {
            for (int i = 0; i < out.length; i++) {
                double s = voice.next();
                double g = n < fadeIn ? (double) n / fadeIn : 1.0;
                g *= g;
                n++;
                s = Math.tanh(s * 1.1) * g;            // soft limiter: never harsh or clipped
                smooth += 0.55 * (s - smooth);          // last gentle smoothing of any sharp edge
                out[i] = (short) (smooth * 22000);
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
