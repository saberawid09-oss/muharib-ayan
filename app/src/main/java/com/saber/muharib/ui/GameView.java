package com.saber.muharib.ui;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.util.AttributeSet;
import android.view.MotionEvent;

import com.saber.muharib.engine.GLRenderer;
import com.saber.muharib.game.Player;
import com.saber.muharib.game.World;

public class GameView extends GLSurfaceView {
    public GLRenderer renderer;
    public World world;
    public float sensitivity = 1f;
    public volatile float moveX = 0f;
    public volatile float moveZ = 0f;
    public volatile boolean firing = false;

    private int stickId = -1, lookId = -1;
    private float stickX, stickY, lookX, lookY;
    private static final float STICK_RADIUS = 68f;

    public GameView(Context ctx) {
        super(ctx);
        init();
    }

    public GameView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }

    private void init() {
        setEGLContextClientVersion(2);
        renderer = new GLRenderer(getContext(), null);
        setRenderer(renderer);
        setRenderMode(RENDERMODE_CONTINUOUSLY);
    }

    public void setWorld(World w) {
        world = w;
        renderer.setWorld(w);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (world == null || world.local == null || !world.local.alive) return true;
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        int id = e.getPointerId(idx);
        float x = e.getX(idx), y = e.getY(idx);
        float width = getWidth();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (stickId < 0 && x < width * 0.46f) {
                stickId = id;
                stickX = x;
                stickY = y;
            } else if (lookId < 0) {
                lookId = id;
                lookX = x;
                lookY = y;
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < e.getPointerCount(); i++) {
                int pid = e.getPointerId(i);
                float px = e.getX(i), py = e.getY(i);
                if (pid == stickId) {
                    float dx = px - stickX, dy = py - stickY;
                    float dist = (float) Math.hypot(dx, dy);
                    if (dist > STICK_RADIUS) {
                        dx = dx / dist * STICK_RADIUS;
                        dy = dy / dist * STICK_RADIUS;
                    }
                    moveX = dx / STICK_RADIUS;
                    moveZ = -dy / STICK_RADIUS;
                } else if (pid == lookId) {
                    Player p = world.local;
                    p.yaw += (px - lookX) * 0.0052f * sensitivity;
                    p.pitch = Math.max(-1.15f, Math.min(1.15f, p.pitch - (py - lookY) * 0.0042f * sensitivity));
                    lookX = px;
                    lookY = py;
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
            if (id == stickId) {
                stickId = -1;
                moveX = 0f;
                moveZ = 0f;
            }
            if (id == lookId) lookId = -1;
        }
        return true;
    }

    public void resetInput() {
        stickId = -1;
        lookId = -1;
        moveX = 0f;
        moveZ = 0f;
        firing = false;
    }
}
