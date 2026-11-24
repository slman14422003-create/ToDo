package com.todo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

/** The study buddy on the Timer tab: a character inside a progress ring, with a speech bubble and a few gestures. */
final class RobotView extends View {
    static final int CHAR_ROBOT = RobotArt.CHAR_ROBOT, CHAR_CAT = RobotArt.CHAR_CAT, CHAR_ASTRONAUT = RobotArt.CHAR_OWL;
    static final int IDLE = RobotArt.IDLE, FOCUS = RobotArt.FOCUS, BREAK = RobotArt.BREAK, DONE = RobotArt.DONE,
            OVERDUE = RobotArt.OVERDUE, PAUSED = RobotArt.PAUSED, STRICT = RobotArt.STRICT;
    private static final String[] STATE_NAMES = {"جالس", "يركّز معك", "في استراحة", "أنهى الجلسة", "قلقان من التأخير", "نعسان", "جدّي"};
    private static final String[] CHAR_NAMES = RobotArt.NAMES;

    interface Action {
        void run();
    }

    private final RobotArt art;
    private final Paint ringBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubbleFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint bubbleText = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ringRect = new RectF();
    private final RectF bubbleRect = new RectF();
    private final GestureDetector gestures;

    private int state = IDLE;
    private int character;
    private int streak;
    private int accessories;
    private float progress;
    private String phrase = "";
    private String pendingPhrase;
    private StaticLayout layout;
    private float bubbleAlpha;
    private float react;
    private long t0 = SystemClock.uptimeMillis();
    private long lastFrame;
    private boolean looping;
    private Action onToggle, onMenu;

    private final Runnable loop = new Runnable() {
        @Override
        public void run() {
            looping = false;
            tickFrame();
            invalidate();
            schedule();
        }
    };

    RobotView(Context c) {
        super(c);
        art = new RobotArt(c);
        character = RobotArt.clamp(Store.i(c, "robot_char", 0));
        accessories = Store.i(c, "accessories", 0);
        ringBg.setStyle(Paint.Style.STROKE);
        ringBg.setStrokeCap(Paint.Cap.ROUND);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        bubbleFill.setStyle(Paint.Style.FILL);
        bubbleText.setTextSize(Ui.dpf(c, 13f));
        applyColors();
        setFocusable(true);
        setClickable(true);
        setContentDescription(c.getString(R.string.cd_robot));
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                float s = Math.min(getWidth(), getHeight());
                float u = s * 0.62f / 100f;
                float lx = (e.getX() - getWidth() / 2f) / u;
                float ly = (e.getY() - (getHeight() * 0.56f)) / u;
                if (RobotArt.onFace(lx, ly)) {
                    react = 1f;
                    wake();
                }
                performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                if (onToggle != null) onToggle.run();
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                if (onMenu != null) onMenu.run();
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (Math.abs(vx) > Math.abs(vy) * 1.5f && Math.abs(vx) > 600f) {
                    int dir = vx < 0 ? 1 : -1;
                    setCharacter((character + dir + RobotArt.COUNT) % RobotArt.COUNT);
                    Store.putI(getContext(), "robot_char", character);
                    react = 1f;
                    wake();
                    return true;
                }
                return false;
            }
        });
        updateDescription();
    }

    private void applyColors() {
        Context c = getContext();
        ringBg.setColor(Ui.alpha(Ui.color(c, R.color.text_hint), 0x55));
        ring.setColor(Ui.color(c, R.color.accent));
        bubbleFill.setColor(Ui.color(c, R.color.surface));
        bubbleText.setColor(Ui.color(c, R.color.text_primary));
        art.refreshColors(c);
    }

    void setOnToggle(Action a) {
        onToggle = a;
    }

    void setOnMenu(Action a) {
        onMenu = a;
    }

    void setState(int s) {
        if (s == state) return;
        state = s;
        updateDescription();
        wake();
    }

    void setProgress(float p) {
        progress = Math.max(0f, Math.min(1f, p));
        if (!looping) invalidate();
    }

    void setStreak(int s) {
        if (s == streak) return;
        streak = s;
        invalidate();
    }

    void setCharacter(int ch) {
        ch = RobotArt.clamp(ch);
        if (ch == character) return;
        character = ch;
        updateDescription();
        wake();
    }

    void reloadAccessories() {
        int a = Store.i(getContext(), "accessories", 0);
        if (a == accessories) return;
        accessories = a;
        wake();
    }

    void setPhrase(String p) {
        if (p == null) p = "";
        if (p.equals(phrase) && pendingPhrase == null) return;
        if (Anim.level(getContext()) == Anim.OFF || phrase.isEmpty()) {
            phrase = p;
            pendingPhrase = null;
            buildLayout();
            bubbleAlpha = p.isEmpty() ? 0f : 1f;
            invalidate();
            return;
        }
        pendingPhrase = p; // fades out first, then the new text fades in (see tickFrame)
        wake();
    }

    private void updateDescription() {
        setContentDescription(getContext().getString(R.string.cd_robot) + " " + CHAR_NAMES[character] + ": " + STATE_NAMES[Math.max(0, Math.min(STATE_NAMES.length - 1, state))]);
    }

    private void buildLayout() {
        int w = getWidth();
        if (w <= 0 || phrase.isEmpty()) {
            layout = null;
            return;
        }
        int tw = (int) (w * 0.66f);
        layout = StaticLayout.Builder.obtain(phrase, 0, phrase.length(), bubbleText, tw)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build();
    }

    // ------------------------------------------------------------------ animation loop

    private boolean animated() {
        return Anim.level(getContext()) != Anim.OFF;
    }

    /** 30 fps (10 when the motion level is reduced) while a session runs or something moves, 1 fps when idle. */
    private long gap() {
        boolean busy = state == FOCUS || state == DONE || state == BREAK || react > 0f || pendingPhrase != null
                || (bubbleAlpha > 0f && bubbleAlpha < 1f);
        if (!busy) return 1000L;
        return Anim.level(getContext()) == Anim.FULL ? 33L : 100L;
    }

    private void schedule() {
        if (looping || !animated() || !isAttachedToWindow() || getWindowVisibility() != VISIBLE || !isShown()) return;
        looping = true;
        postDelayed(loop, gap());
    }

    private void wake() {
        removeCallbacks(loop);
        looping = false;
        invalidate();
        schedule();
    }

    private void tickFrame() {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.033f : Math.min(0.25f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (react > 0f) react = Math.max(0f, react - dt * 1.6f);
        if (pendingPhrase != null) {
            bubbleAlpha -= dt * 4f;
            if (bubbleAlpha <= 0f) {
                bubbleAlpha = 0f;
                phrase = pendingPhrase;
                pendingPhrase = null;
                buildLayout();
            }
        } else if (!phrase.isEmpty() && bubbleAlpha < 1f) {
            bubbleAlpha = Math.min(1f, bubbleAlpha + dt * 3f);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        lastFrame = 0;
        applyColors();
        reloadAccessories();
        schedule();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(loop);
        looping = false;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changed, int visibility) {
        super.onVisibilityChanged(changed, visibility);
        if (visibility == VISIBLE) schedule();
        else {
            removeCallbacks(loop);
            looping = false;
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) schedule();
        else {
            removeCallbacks(loop);
            looping = false;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float s = Math.min(w, h);
        float stroke = Math.max(Ui.dpf(getContext(), 4f), s * 0.018f);
        ring.setStrokeWidth(stroke);
        ringBg.setStrokeWidth(stroke);
        float rad = s * 0.43f;
        ringRect.set(w / 2f - rad, h * 0.56f - rad, w / 2f + rad, h * 0.56f + rad);
        bubbleText.setTextSize(Math.max(Ui.dpf(getContext(), 12f), s * 0.042f));
        buildLayout();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        return gestures.onTouchEvent(e) || super.onTouchEvent(e);
    }

    // ------------------------------------------------------------------ draw

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h);
        float t = animated() ? (SystemClock.uptimeMillis() - t0) / 1000f : 0f;
        cv.drawArc(ringRect, 0f, 360f, false, ringBg);
        if (progress > 0.001f) cv.drawArc(ringRect, -90f, 360f * progress, false, ring);
        art.draw(cv, w / 2f, h * 0.56f, s * 0.62f, t, state, character, streak, accessories, react);
        if (layout != null && bubbleAlpha > 0.01f) {
            float pad = s * 0.03f;
            float bw = layout.getWidth() + pad * 2f;
            float bh = layout.getHeight() + pad * 1.4f;
            float bx = (w - bw) / 2f;
            float by = s * 0.02f;
            bubbleRect.set(bx, by, bx + bw, by + bh);
            int a = (int) (255 * bubbleAlpha);
            bubbleFill.setAlpha(a);
            bubbleText.setAlpha(a);
            cv.drawRoundRect(bubbleRect, pad * 2f, pad * 2f, bubbleFill);
            cv.save();
            cv.translate(bx + pad, by + pad * 0.7f);
            layout.draw(cv);
            cv.restore();
        }
    }
}
