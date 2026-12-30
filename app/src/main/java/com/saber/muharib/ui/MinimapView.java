package com.saber.muharib.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import com.saber.muharib.game.Config;
import com.saber.muharib.game.Player;
import com.saber.muharib.game.World;

public class MinimapView extends View {
    private World world;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint block = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zone = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint me = new Paint(Paint.ANTI_ALIAS_FLAG);

    public MinimapView(Context c) { super(c); init(); }
    public MinimapView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        bg.setColor(Color.argb(190, 11, 18, 32));
        block.setColor(Color.argb(210, 175, 155, 110));
        zone.setStyle(Paint.Style.STROKE);
        zone.setStrokeWidth(3f);
        zone.setColor(Color.rgb(40, 199, 250));
        dot.setColor(Color.rgb(239, 75, 75));
        me.setColor(Color.rgb(245, 185, 66));
    }

    public void setWorld(World w) { world = w; }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, bg);
        World ww = world;
        if (ww == null || ww.local == null) return;
        synchronized (ww) {
            float scale = w / (Config.MAP_HALF * 2f);
            float cx = w / 2f, cz = h / 2f;
            for (World.Block b : ww.blocks) {
                if (b.dead || b.kind == World.KIND_LEAVES) continue;
                float x = cx + b.x * scale;
                float z = cz + b.z * scale;
                float sw = Math.max(2f, b.sx * scale);
                float sh = Math.max(2f, b.sz * scale);
                c.drawRect(x - sw / 2f, z - sh / 2f, x + sw / 2f, z + sh / 2f, block);
            }
            c.drawCircle(cx + ww.zoneCx * scale, cz + ww.zoneCz * scale, ww.zoneRadius * scale, zone);
            Player p = ww.local;
            for (Player other : ww.players) {
                if (other == p || !other.alive) continue;
                c.drawCircle(cx + other.x * scale, cz + other.z * scale, 3.5f, dot);
            }
            float px = cx + p.x * scale, pz = cz + p.z * scale;
            c.drawCircle(px, pz, 5.5f, me);
            float ax = (float) Math.cos(p.yaw) * 9f, az = (float) Math.sin(p.yaw) * 9f;
            c.drawLine(px, pz, px + ax, pz + az, me);
        }
    }
}
