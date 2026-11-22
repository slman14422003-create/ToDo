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
    static final String A_PLAY = "app.todo.action.NOISE_PLAY", A_STOP = "app.todo.action.NOISE_STOP", A_NEXT = "app.todo.action.NOISE_NEXT";
    /** Built-in generated sounds (indexes 0..SYN-1). */
    static final String[] SYN = {"مطر خفيف", "مطر على النافذة", "أمواج هادئة", "نسمة ريح", "جدول ماء", "ليلة هادئة", "نغمات استرخاء", "أجراس تأمل"};
    static final String[] DESC = {"زخّات ناعمة ومريحة", "قطرات هادئة على الزجاج", "مدّ وجزر بطيء", "هواء خفيف بين الأشجار", "ماء جاري بصوت ناعم", "صراصير بعيدة وسكون", "أنغام دافئة طويلة", "رنّات ناعمة تبعث الهدوء"};
    /** Recorded sounds from the Moodist library, stored in assets/sounds (indexes SYN..COUNT-1). */
    static final String[] LIB_NAMES = {"مطر خفيف", "مطر غزير", "مطر على النافذة", "مطر على الأوراق", "مطر على الخيمة", "رعد", "شلال", "نهر", "أمواج", "ريح", "ريح بين الأشجار", "قطرات ماء", "نار مخيّم", "غابة استوائية", "طيور", "صراصير", "ضفادع", "بومة", "حوت", "خرخرة قطة", "وعاء تأمل", "أجراس الريح", "ساعة", "مروحة سقف", "مقهى", "مكتبة", "معبد", "كنيسة", "قرية ليلاً", "تحت الماء", "داخل قطار", "مركب شراعي", "ضجيج بني", "ثيتا · استرخاء", "ألفا · هدوء", "بيتا · تركيز"};
    static final String[] LIB_FILES = {"rain_light_rain.ogg", "rain_heavy_rain.ogg", "rain_rain_on_window.ogg", "rain_rain_on_leaves.ogg", "rain_rain_on_tent.ogg", "rain_thunder.ogg", "nature_waterfall.ogg", "nature_river.ogg", "nature_waves.ogg", "nature_wind.ogg", "nature_wind_in_trees.ogg", "nature_droplets.ogg", "nature_campfire.ogg", "nature_jungle.ogg", "animals_birds.ogg", "animals_crickets.ogg", "animals_frog.ogg", "animals_owl.ogg", "animals_whale.ogg", "animals_cat_purring.ogg", "things_singing_bowl.ogg", "things_wind_chimes.ogg", "things_clock.ogg", "things_ceiling_fan.ogg", "places_cafe.ogg", "places_library.ogg", "places_temple.ogg", "places_church.ogg", "places_night_village.ogg", "places_underwater.ogg", "transport_inside_a_train.ogg", "transport_sailboat.ogg", "noise_brown_noise.ogg", "binaural_binaural_theta.ogg", "binaural_binaural_alpha.ogg", "binaural_binaural_beta.ogg"};
    static final String[] NAMES = join(SYN, LIB_NAMES);
    static final int SYN_COUNT = SYN.length, COUNT = NAMES.length;
    /** Categories: first index of each one (the last entry is COUNT). */
    static final String[] CATS = {"مولّدة وهادئة", "الأمطار", "الطبيعة", "الحيوانات", "أشياء", "أماكن", "مواصلات", "ضجيج", "نبضات ثنائية (بسمّاعات)"};
    static final int[] CAT_START = {0, 8, 14, 22, 28, 32, 38, 40, 41};

    private static String[] join(String[] a, String[] b) {
        String[] o = new String[a.length + b.length];
        System.arraycopy(a, 0, o, 0, a.length);
        System.arraycopy(b, 0, o, a.length, b.length);
        return o;
    }

    static String desc(int i) {
        return i < SYN_COUNT ? DESC[i] : null;
    }

    /** Two-step picker (category, then sound). cb gets the sound index, or -1 for "none" when withNone is true. */
    static void choose(Context c, boolean withNone, String noneLabel, int current, Ui.IntCb cb) {
        final int extra = withNone ? 1 : 0;
        final String[] cats = new String[CATS.length + extra];
        int curCat = -1;
        for (int k = 0; k < CATS.length; k++) {
            cats[k] = CATS[k];
            int hi = k + 1 < CATS.length ? CAT_START[k + 1] : COUNT;
            if (current >= CAT_START[k] && current < hi) curCat = k;
        }
        if (withNone) cats[CATS.length] = noneLabel;
        final int cc = withNone && current < 0 ? CATS.length : curCat;
        Pick.choose(c, "أصوات التركيز", cats, cc, k -> {
            if (k >= CATS.length) {
                cb.on(-1);
                return;
            }
            final int lo = CAT_START[k], hi = k + 1 < CATS.length ? CAT_START[k + 1] : COUNT;
            String[] items = new String[hi - lo];
            for (int i = lo; i < hi; i++) items[i - lo] = NAMES[i];
            Pick.choose(c, CATS[k], items, current >= lo && current < hi ? current - lo : -1, w -> cb.on(lo + w));
        });
    }

    private static volatile AudioTrack live;
    private static volatile android.media.MediaPlayer livePlayer;
    private android.media.MediaPlayer player;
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
        Bus.changed();
    }

    /** Next (dir = 1) or previous (dir = -1) sound in the whole list, wrapping around. */
    static void step(Context c, int dir) {
        int cur = Store.i(c, "noise_type", 0);
        play(c, (cur + dir + COUNT) % COUNT);
    }

    /** Louder / quieter by delta percent points. */
    static void bump(Context c, int delta) {
        setVolume(c, Math.max(0, Math.min(100, Store.i(c, "noise_vol", 60) + delta)));
    }

    static void stop(Context c) {
        if (!Store.b(c, "noise_on", false)) return;
        Store.putB(c, "noise_on", false);
        c.stopService(new Intent(c, NoiseService.class));
        Bus.changed();
    }

    static void setVolume(Context c, int percent) {
        Store.putI(c, "noise_vol", percent);
        android.media.MediaPlayer mp = livePlayer;
        if (mp != null) {
            try {
                mp.setVolume(percent / 100f, percent / 100f);
            } catch (Throwable ignored) {
            }
        }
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
        if (in != null && A_NEXT.equals(in.getAction())) {
            step(this, 1);
            return START_NOT_STICKY;
        }
        int type = in == null ? Store.i(this, "noise_type", 0) : in.getIntExtra("type", 0);
        type = Math.max(0, Math.min(COUNT - 1, type));
        PendingIntent stop = PendingIntent.getService(this, 3,
                new Intent(this, NoiseService.class).setAction(A_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent next = PendingIntent.getService(this, 4,
                new Intent(this, NoiseService.class).setAction(A_NEXT),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new NotificationCompat.Builder(this, Notif.CH_NOISE)
                .setSmallIcon(R.drawable.ic_sound)
                .setContentTitle("أصوات التركيز")
                .setContentText(NAMES[type])
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(Notif.openTab(this, NavBar.MORE))
                .addAction(0, "التالي", next)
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
        releasePlayer();
        if (type >= SYN_COUNT) {
            startPlayer(type - SYN_COUNT);
            return;
        }
        running = true;
        worker = new Thread(() -> generate(type), "noise");
        worker.start();
    }

    private void startPlayer(int idx) {
        try (android.content.res.AssetFileDescriptor afd = getAssets().openFd("sounds/" + LIB_FILES[idx])) {
            final android.media.MediaPlayer m = new android.media.MediaPlayer();
            m.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            m.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            m.setLooping(true);
            float v = Store.i(this, "noise_vol", 60) / 100f;
            m.setVolume(v, v);
            m.setOnPreparedListener(mp -> mp.start());
            m.setOnErrorListener((mp, what, extra) -> {
                Store.putB(this, "noise_on", false);
                stopSelf();
                return true;
            });
            m.prepareAsync();
            player = m;
            livePlayer = m;
        } catch (Throwable t) {
            Store.putB(this, "noise_on", false);
            stopSelf();
        }
    }

    private void releasePlayer() {
        android.media.MediaPlayer m = player;
        player = null;
        livePlayer = null;
        if (m != null) {
            try {
                m.stop();
            } catch (Throwable ignored) {
            }
            try {
                m.release();
            } catch (Throwable ignored) {
            }
        }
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

    /** Three cascaded one-pole low-passes (18 dB/octave): removes the "shhh" of plain noise, leaves only a warm rumble. */
    private static double lp3(double[] st, double x, double a) {
        st[0] += a * (x - st[0]);
        st[1] += a * (st[0] - st[1]);
        st[2] += a * (st[1] - st[2]);
        return st[2];
    }

    /** Soft rain: a very dark, quiet bed of sound and mostly gentle drops. No bright hiss at all. */
    private Voice softRain(final Random rnd) {
        final double a1 = lpCoef(550), a2 = lpCoef(70);
        final double[] s = new double[3];
        final double[] hp = new double[1];
        final Drops d = new Drops(rnd, 46, 520, 1500, 90, 300, 0.06);
        return () -> {
            double w = rnd.nextDouble() * 2 - 1;
            double lo = lp3(s, w, a1);
            hp[0] += a2 * (lo - hp[0]);
            return (lo - hp[0]) * 1.5 + d.next();
        };
    }

    /** Rain on a window: soft round taps with a faint low bed. */
    private Voice windowRain(final Random rnd) {
        final double a1 = lpCoef(420), a2 = lpCoef(70);
        final double[] s = new double[3];
        final double[] hp = new double[1];
        final Drops d = new Drops(rnd, 9, 300, 800, 420, 900, 0.09);
        final Drops d2 = new Drops(rnd, 26, 600, 1400, 90, 220, 0.035);
        return () -> {
            double w = rnd.nextDouble() * 2 - 1;
            double lo = lp3(s, w, a1);
            hp[0] += a2 * (lo - hp[0]);
            return (lo - hp[0]) * 1.1 + d.next() + d2.next();
        };
    }

    /** Waves: deep, slow swell. Only low frequencies, so it breathes instead of hissing. */
    private Voice waves(final Random rnd) {
        final double[] s = new double[3];
        final double[] hp = new double[1];
        final double[] n = {0};
        final double w1 = 2.0 * Math.PI / (RATE * 9.0), w2 = 2.0 * Math.PI / (RATE * 13.7);
        return () -> {
            n[0] += 1;
            double sw = 0.5 + 0.5 * Math.sin(w1 * n[0]);
            double sw2 = 0.5 + 0.5 * Math.sin(w2 * n[0] + 1.3);
            double e = Math.pow(0.6 * sw + 0.4 * sw2, 2.0);
            double lo = lp3(s, rnd.nextDouble() * 2 - 1, lpCoef(140 + 380 * e));
            hp[0] += lpCoef(40) * (lo - hp[0]);
            return (lo - hp[0]) * (0.7 + 3.2 * e);
        };
    }

    /** Breeze: a soft low whoosh that drifts slowly. */
    private Voice breeze(final Random rnd) {
        final double[] s = new double[3];
        final double[] hp = new double[1];
        final double[] n = {0};
        final double w1 = 2.0 * Math.PI / (RATE * 11.0), w2 = 2.0 * Math.PI / (RATE * 7.3), w3 = 2.0 * Math.PI / (RATE * 19.0);
        return () -> {
            n[0] += 1;
            double g = 0.3 + 0.7 * (0.5 + 0.5 * Math.sin(w1 * n[0])) * (0.55 + 0.45 * Math.sin(w3 * n[0] + 0.7));
            double hz = 160 + 220 * (0.5 + 0.5 * Math.sin(w2 * n[0]));
            double lo = lp3(s, rnd.nextDouble() * 2 - 1, lpCoef(hz));
            hp[0] += lpCoef(45) * (lo - hp[0]);
            return (lo - hp[0]) * g * 3.0;
        };
    }

    /** Brook: dark water body and soft rising bubbles. */
    private Voice brook(final Random rnd) {
        final double a1 = lpCoef(480), a2 = lpCoef(90);
        final double[] s = new double[3];
        final double[] hp = new double[1];
        final double[] f = new double[10], amp = new double[10], ph = new double[10];
        return () -> {
            double lo = lp3(s, rnd.nextDouble() * 2 - 1, a1);
            hp[0] += a2 * (lo - hp[0]);
            double base = (lo - hp[0]) * 1.2;
            if (rnd.nextDouble() < 20.0 / RATE) {
                for (int i = 0; i < f.length; i++) {
                    if (amp[i] < 0.001) {
                        f[i] = 380 + 520 * rnd.nextDouble();
                        amp[i] = 0.03 + 0.04 * rnd.nextDouble();
                        ph[i] = 0;
                        break;
                    }
                }
            }
            double b = 0;
            for (int i = 0; i < f.length; i++) {
                if (amp[i] > 0.001) {
                    ph[i] += 2.0 * Math.PI * f[i] / RATE;
                    f[i] *= 1.00022;
                    b += Math.sin(ph[i]) * amp[i];
                    amp[i] *= 0.9992;
                }
            }
            return base + b;
        };
    }

    /** Quiet night: almost silence, a faint low breath and soft distant crickets. */
    private Voice night(final Random rnd) {
        final double[] s = new double[3];
        final double[] hp = new double[1];
        final double[] n = {0};
        final double[] ph = {0, 0};
        return () -> {
            n[0] += 1;
            double lo = lp3(s, rnd.nextDouble() * 2 - 1, lpCoef(180));
            hp[0] += lpCoef(40) * (lo - hp[0]);
            double air = (lo - hp[0]) * 0.9;
            double t = n[0] / RATE;
            double c = 0;
            for (int k = 0; k < 2; k++) {
                double period = k == 0 ? 1.9 : 2.7;
                double pos = (t + k * 0.8) % period;
                double env = 0;
                if (pos < 0.42) {
                    double chirp = (pos * 7.5) % 1.0;
                    env = chirp < 0.55 ? Math.sin(Math.PI * chirp / 0.55) : 0;
                    env *= env;
                }
                ph[k] += 2.0 * Math.PI * (k == 0 ? 3100.0 : 3350.0) / RATE;
                c += Math.sin(ph[k]) * env * 0.02;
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
                smooth += lpCoef(1900) * (s - smooth);  // final dark low-pass: nothing above ~2 kHz reaches the speaker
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
        releasePlayer();
        super.onDestroy();
    }
}
