package com.saber.muharib.engine;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;

import com.saber.muharib.game.Config;
import com.saber.muharib.game.Player;
import com.saber.muharib.game.Weapons;
import com.saber.muharib.game.World;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class GLRenderer implements GLSurfaceView.Renderer {
    private static final int FLOATS_PER_VERTEX = 10;
    private World world;
    private float aspect = 1f;
    private float shake = 0f;
    private long lastFrame = 0L;
    public volatile float fps = 60f;

    private final Batch opaque = new Batch();
    private final Batch transparent = new Batch();
    private int worldProgram, skyProgram;
    private int wPos, wNorm, wCol, wVP, wCam;
    private int sPos, sYaw;
    private int skyVbo, worldVbo;

    private static final String WORLD_VS =
            "attribute vec3 aPos; attribute vec3 aNorm; attribute vec4 aCol;" +
            "uniform mat4 uVP; varying vec3 vNorm; varying vec4 vCol; varying vec3 vWorld;" +
            "void main(){ vNorm=aNorm; vCol=aCol; vWorld=aPos; gl_Position=uVP*vec4(aPos,1.0); }";

    private static final String WORLD_FS =
            "precision mediump float; varying vec3 vNorm; varying vec4 vCol; varying vec3 vWorld;" +
            "uniform vec3 uCam;" +
            "void main(){" +
            " vec3 L=normalize(vec3(0.45,0.86,0.28));" +
            " float d=max(dot(normalize(vNorm),L),0.0);" +
            " float light=0.45+0.62*d;" +
            " vec3 col=vCol.rgb*light;" +
            " float dist=length(vWorld-uCam);" +
            " float fog=clamp((dist-65.0)/130.0,0.0,1.0);" +
            " vec3 fogCol=vec3(0.62,0.76,0.88);" +
            " gl_FragColor=vec4(mix(col,fogCol,fog),vCol.a);" +
            "}";

    private static final String SKY_VS =
            "attribute vec2 aPos; varying vec2 vP;" +
            "void main(){ vP=aPos; gl_Position=vec4(aPos,0.999,1.0); }";

    private static final String SKY_FS =
            "precision mediump float; varying vec2 vP; uniform float uYaw;" +
            "void main(){" +
            " float t=clamp(vP.y*0.5+0.5,0.0,1.0);" +
            " vec3 horizon=vec3(0.72,0.83,0.93);" +
            " vec3 zenith=vec3(0.16,0.42,0.76);" +
            " vec3 col=mix(horizon,zenith,pow(t,0.72));" +
            " float sunX=fract(uYaw/6.28318)*2.0-1.0;" +
            " float sd=length((vP-vec2(sunX*1.4,0.38))*vec2(1.0,1.6));" +
            " col+=vec3(1.0,0.82,0.45)*exp(-sd*sd*24.0)*0.55;" +
            " gl_FragColor=vec4(col,1.0);" +
            "}";

    public GLRenderer(Context ctx, World world) {
        this.world = world;
    }

    public void setWorld(World w) { this.world = w; }
    public void addShake(float s) { shake = Math.min(1.2f, shake + s); }

    private static int compile(int type, String src) {
        int sh = GLES20.glCreateShader(type);
        GLES20.glShaderSource(sh, src);
        GLES20.glCompileShader(sh);
        return sh;
    }

    private static int link(String vs, String fs) {
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, vs));
        GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, fs));
        GLES20.glLinkProgram(p);
        return p;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        GLES20.glClearColor(0.62f, 0.76f, 0.88f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        worldProgram = link(WORLD_VS, WORLD_FS);
        skyProgram = link(SKY_VS, SKY_FS);
        wPos = GLES20.glGetAttribLocation(worldProgram, "aPos");
        wNorm = GLES20.glGetAttribLocation(worldProgram, "aNorm");
        wCol = GLES20.glGetAttribLocation(worldProgram, "aCol");
        wVP = GLES20.glGetUniformLocation(worldProgram, "uVP");
        wCam = GLES20.glGetUniformLocation(worldProgram, "uCam");
        sPos = GLES20.glGetAttribLocation(skyProgram, "aPos");
        sYaw = GLES20.glGetUniformLocation(skyProgram, "uYaw");
        int[] vbos = new int[2];
        GLES20.glGenBuffers(2, vbos, 0);
        skyVbo = vbos[0];
        worldVbo = vbos[1];
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, skyVbo);
        float[] sky = new float[]{-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f};
        FloatBuffer sb = ByteBuffer.allocateDirect(sky.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        sb.put(sky).flip();
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, sky.length * 4, sb, GLES20.GL_STATIC_DRAW);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        aspect = Math.max(0.3f, (float) width / Math.max(1, height));
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        if (lastFrame != 0L) {
            float dt = (now - lastFrame) / 1e9f;
            fps = fps * 0.9f + (1f / Math.max(0.001f, dt)) * 0.1f;
        }
        lastFrame = now;
        if (shake > 0f) shake *= 0.86f;
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (world == null || world.local == null) return;

        Player p = world.local;
        float camY = p.eyeY() + (float) Math.sin(p.bob) * 0.045f;
        float yaw = p.yaw + (float) Math.sin(now * 0.001f) * shake * 0.02f;
        float pitch = p.pitch + (float) Math.cos(now * 0.0013f) * shake * 0.02f;
        float[] vp = Mat4.multiply(
                Mat4.perspective(72f, aspect, 0.08f, 420f),
                Mat4.view(p.x, camY, p.z, yaw, pitch));

        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glUseProgram(skyProgram);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, skyVbo);
        GLES20.glEnableVertexAttribArray(sPos);
        GLES20.glVertexAttribPointer(sPos, 2, GLES20.GL_FLOAT, false, 0, 0);
        GLES20.glUniform1f(sYaw, yaw);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(sPos);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);

        opaque.reset();
        transparent.reset();
        synchronized (world) {
            buildScene(camY, yaw, pitch);
        }

        GLES20.glUseProgram(worldProgram);
        GLES20.glUniformMatrix4fv(wVP, 0, false, vp, 0);
        GLES20.glUniform3f(wCam, p.x, camY, p.z);
        GLES20.glEnableVertexAttribArray(wPos);
        GLES20.glEnableVertexAttribArray(wNorm);
        GLES20.glEnableVertexAttribArray(wCol);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, worldVbo);

        drawBatch(opaque, false);
        GLES20.glDepthMask(false);
        drawBatch(transparent, false);
        GLES20.glDepthMask(true);

        synchronized (world) {
            drawViewmodel(now);
        }
        GLES20.glDisableVertexAttribArray(wPos);
        GLES20.glDisableVertexAttribArray(wNorm);
        GLES20.glDisableVertexAttribArray(wCol);
    }

    private void drawBatch(Batch b, boolean unused) {
        if (b.count == 0) return;
        FloatBuffer fb = b.buffer();
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, b.count * FLOATS_PER_VERTEX * 4, fb, GLES20.GL_STREAM_DRAW);
        int stride = FLOATS_PER_VERTEX * 4;
        GLES20.glVertexAttribPointer(wPos, 3, GLES20.GL_FLOAT, false, stride, 0);
        GLES20.glVertexAttribPointer(wNorm, 3, GLES20.GL_FLOAT, false, stride, 12);
        GLES20.glVertexAttribPointer(wCol, 4, GLES20.GL_FLOAT, false, stride, 24);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, b.count);
    }

    private void drawViewmodel(long now) {
        opaque.reset();
        Player p = world.local;
        float bob = (float) Math.sin(p.bob) * 0.018f;
        float recoil = p.fireCooldown > 0.05f ? p.fireCooldown * 0.18f : 0f;
        float swayX = 0.34f + bob;
        float swayY = -0.30f - recoil + (float) Math.sin(now * 0.002f) * 0.004f;
        float swayZ = -0.72f;
        int w = p.weapon;
        float len = w == Weapons.SNIPER ? 0.95f : (w == Weapons.SMG ? 0.5f : 0.72f);
        float bodyR = 0.16f, bodyG = 0.17f, bodyB = 0.19f;
        box(swayX, swayY, swayZ, 0.12f, 0.14f, len, bodyR, bodyG, bodyB, 1f, 0f, opaque);
        box(swayX, swayY + 0.02f, swayZ - len * 0.55f, 0.055f, 0.055f, len * 0.75f, 0.30f, 0.32f, 0.35f, 1f, 0f, opaque);
        box(swayX, swayY - 0.12f, swayZ + 0.18f, 0.08f, 0.20f, 0.10f, 0.28f, 0.20f, 0.12f, 1f, 0f, opaque);
        if (w == Weapons.SNIPER) {
            box(swayX, swayY + 0.13f, swayZ - 0.12f, 0.06f, 0.07f, 0.34f, 0.10f, 0.12f, 0.14f, 1f, 0f, opaque);
        }
        if (p.reloadTimer > 0f) {
            box(swayX, swayY - 0.24f, swayZ, 0.10f, 0.16f, 0.10f, 0.7f, 0.55f, 0.2f, 1f, 0f, opaque);
        }
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
        float[] idVP = Mat4.multiply(
                Mat4.perspective(60f, aspect, 0.02f, 10f),
                Mat4.view(0f, 0f, 0f, 0f, 0f));
        GLES20.glUniformMatrix4fv(wVP, 0, false, idVP, 0);
        GLES20.glUniform3f(wCam, 0f, 0f, 0f);
        drawBatch(opaque, false);
    }

    private void buildScene(float camY, float yaw, float pitch) {
        Batch o = opaque;
        Batch t = transparent;
        float half = Config.MAP_HALF;

        box(0f, -0.6f, 0f, 900f, 0.5f, 900f, 0.12f, 0.42f, 0.66f, 1f, 0f, o);
        int tiles = 20;
        float tile = (half * 2f) / tiles;
        Random tileRnd = new Random(77);
        for (int ix = 0; ix < tiles; ix++) {
            for (int iz = 0; iz < tiles; iz++) {
                float x = -half + (ix + 0.5f) * tile;
                float z = -half + (iz + 0.5f) * tile;
                float v = ((ix + iz) % 2 == 0) ? 0f : -0.025f;
                float n = tileRnd.nextFloat() * 0.05f;
                box(x, -0.18f + v * 0.2f, z, tile - 0.06f, 0.36f, tile - 0.06f,
                        0.34f + v + n, 0.49f + v + n, 0.25f + v + n * 0.5f, 1f, 0f, o);
            }
        }

        for (World.Block b : world.blocks) {
            if (b.dead) continue;
            float damageTint = b.destructible && b.maxHp < 300
                    ? 0.72f + 0.28f * ((float) b.hp / b.maxHp) : 1f;
            float r = b.r * damageTint, g = b.g * damageTint, bl = b.b * damageTint;
            if (b.kind == World.KIND_LEAVES) {
                box(b.x, b.y - 0.5f, b.z, b.sx * 0.75f, b.sy * 0.7f, b.sz * 0.75f, r, g, bl, 0.95f, b.rot, o);
                box(b.x, b.y + 0.45f, b.z, b.sx, b.sy * 0.65f, b.sz, r * 1.1f, g * 1.08f, bl, 0.95f, b.rot + 0.4f, o);
            } else {
                box(b.x, b.y, b.z, b.sx, b.sy, b.sz, r, g, bl, 1f, b.rot, o);
            }
            if (b.kind == World.KIND_BARREL) {
                box(b.x, b.y, b.z, b.sx * 1.02f, 0.14f, b.sz * 1.02f, 0.95f, 0.85f, 0.25f, 1f, b.rot, o);
            }
            if (b.kind == World.KIND_CRATE) {
                box(b.x, b.y, b.z, b.sx * 1.01f, 0.12f, b.sz * 1.01f, 0.35f, 0.24f, 0.12f, 1f, b.rot, o);
            }
        }

        for (World.Loot l : world.loot) {
            if (l.taken) continue;
            float hover = 0.55f + (float) Math.sin(l.phase) * 0.12f;
            float r = 0.95f, g = 0.80f, b = 0.20f;
            if (l.type == World.LOOT_MEDKIT) { r = 0.95f; g = 0.25f; b = 0.25f; }
            else if (l.type == World.LOOT_ARMOR || l.type == World.LOOT_HELMET) { r = 0.25f; g = 0.70f; b = 0.95f; }
            else if (l.type == World.LOOT_GRENADE) { r = 0.35f; g = 0.85f; b = 0.35f; }
            else if (l.type == World.LOOT_AMMO) { r = 0.85f; g = 0.60f; b = 0.25f; }
            box(l.x, hover, l.z, 0.45f, 0.45f, 0.45f, r, g, b, 1f, l.phase * 0.6f, o);
            box(l.x, 0.9f, l.z, 0.16f, 1.8f, 0.16f, r, g, b, 0.25f, 0f, t);
        }

        for (Player p : world.players) {
            if (p == world.local || !p.alive) continue;
            float dist = (float) Math.hypot(p.x - world.local.x, p.z - world.local.z);
            if (dist > 150f) continue;
            float r = p.bot ? 0.68f : 0.25f;
            float g = p.bot ? 0.24f : 0.72f;
            float b = p.bot ? 0.22f : 0.95f;
            soldier(p, r, g, b, o);
        }

        for (World.Tracer trc : world.tracers) {
            float a = Math.min(1f, trc.life / 0.11f);
            tracer(trc.x1, trc.y1, trc.z1, trc.x2, trc.y2, trc.z2, 0.045f, 1f, 0.85f, 0.3f, a, t);
        }

        for (World.Explosion ex : world.explosions) {
            float k = 1f - ex.life / ex.maxLife;
            float rad = ex.radius * (0.25f + k * 0.85f);
            float alpha = (1f - k) * 0.65f;
            box(ex.x, ex.y + rad * 0.4f, ex.z, rad * 1.2f, rad * 1.2f, rad * 1.2f, 1f, 0.48f, 0.12f, alpha, k * 2f, t);
            box(ex.x, ex.y + rad * 0.5f, ex.z, rad * 0.7f, rad * 0.7f, rad * 0.7f, 1f, 0.90f, 0.35f, alpha * 0.9f, -k * 3f, t);
        }

        for (World.Grenade gr : world.grenades) {
            box(gr.x, gr.y, gr.z, 0.22f, 0.22f, 0.22f, 0.22f, 0.45f, 0.22f, 1f, 0f, o);
        }

        zoneWall(t);
    }

    private void soldier(Player p, float r, float g, float b, Batch batch) {
        float yaw = p.yaw;
        float cs = (float) Math.cos(yaw), sn = (float) Math.sin(yaw);
        box(p.x, p.y + 1.12f, p.z, 0.72f, 0.92f, 0.42f, r, g, b, 1f, -yaw, batch);
        box(p.x, p.y + 1.78f, p.z, 0.42f, 0.42f, 0.42f, 0.88f, 0.74f, 0.58f, 1f, -yaw, batch);
        box(p.x + cs * 0.42f, p.y + 1.15f, p.z + sn * 0.42f, 0.14f, 0.14f, 0.85f, 0.16f, 0.17f, 0.19f, 1f, -yaw, batch);
        box(p.x - 0.2f, p.y + 0.36f, p.z, 0.24f, 0.72f, 0.28f, 0.22f, 0.24f, 0.28f, 1f, -yaw, batch);
        box(p.x + 0.2f, p.y + 0.36f, p.z, 0.24f, 0.72f, 0.28f, 0.22f, 0.24f, 0.28f, 1f, -yaw, batch);
    }

    private void zoneWall(Batch t) {
        int seg = 72;
        float rad = world.zoneRadius;
        float h = 55f;
        float step = 6.28318f / seg;
        for (int i = 0; i < seg; i++) {
            float a0 = i * step, a1 = (i + 1) * step;
            float x0 = world.zoneCx + (float) Math.cos(a0) * rad;
            float z0 = world.zoneCz + (float) Math.sin(a0) * rad;
            float x1 = world.zoneCx + (float) Math.cos(a1) * rad;
            float z1 = world.zoneCz + (float) Math.sin(a1) * rad;
            float nx = (float) Math.cos((a0 + a1) * 0.5f);
            float nz = (float) Math.sin((a0 + a1) * 0.5f);
            quad(x0, 0f, z0, x1, 0f, z1, x1, h, z1, x0, h, z0,
                    nx, 0f, nz, 0.15f, 0.62f, 1f, 0.22f, t);
        }
    }

    private void tracer(float x1, float y1, float z1, float x2, float y2, float z2,
                        float thick, float r, float g, float b, float a, Batch batch) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 0.01f) return;
        dx /= len; dy /= len; dz /= len;
        float ux = -dz, uz = dx;
        float ul = (float) Math.hypot(ux, uz);
        if (ul < 0.001f) { ux = 1f; uz = 0f; } else { ux /= ul; uz /= ul; }
        float vx = -dy * uz, vy = dz * ux - dx * uz, vz = dy * ux;
        float hw = thick;
        float ax = x1 - ux * hw, az = z1 - uz * hw;
        float bx = x1 + ux * hw, bz = z1 + uz * hw;
        quad(ax, y1, az, bx, y1, bz, bx + vx * hw, y2 + vy * hw, bz + vz * hw,
                ax + vx * hw, y2 + vy * hw, az + vz * hw, 0f, 1f, 0f, r, g, b, a, batch);
    }

    private void quad(float x0, float y0, float z0, float x1, float y1, float z1,
                      float x2, float y2, float z2, float x3, float y3, float z3,
                      float nx, float ny, float nz, float r, float g, float b, float a, Batch batch) {
        batch.v(x0, y0, z0, nx, ny, nz, r, g, b, a);
        batch.v(x1, y1, z1, nx, ny, nz, r, g, b, a);
        batch.v(x2, y2, z2, nx, ny, nz, r, g, b, a);
        batch.v(x0, y0, z0, nx, ny, nz, r, g, b, a);
        batch.v(x2, y2, z2, nx, ny, nz, r, g, b, a);
        batch.v(x3, y3, z3, nx, ny, nz, r, g, b, a);
    }

    private void box(float cx, float cy, float cz, float sx, float sy, float sz,
                     float r, float g, float b, float a, float rot, Batch batch) {
        float hx = sx * 0.5f, hy = sy * 0.5f, hz = sz * 0.5f;
        float c = (float) Math.cos(rot), s = (float) Math.sin(rot);
        float[] px = new float[8], pz = new float[8];
        float[] lx = {-hx, hx, hx, -hx, -hx, hx, hx, -hx};
        float[] ly = {-hy, -hy, -hy, -hy, hy, hy, hy, hy};
        float[] lz = {-hz, -hz, hz, hz, -hz, -hz, hz, hz};
        for (int i = 0; i < 8; i++) {
            px[i] = cx + lx[i] * c + lz[i] * s;
            pz[i] = cz - lx[i] * s + lz[i] * c;
        }
        float y0 = cy - hy, y1 = cy + hy;
        int[][] faces = {
                {0, 1, 5, 4}, {3, 7, 6, 2},
                {0, 3, 2, 1}, {4, 5, 6, 7},
                {0, 4, 7, 3}, {1, 2, 6, 5}
        };
        float[][] norms = {
                {0, 0, -1}, {0, 0, 1}, {0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}
        };
        for (int f = 0; f < 6; f++) {
            float shade = f == 3 ? 1.15f : (f == 2 ? 0.72f : 1f);
            int[] idx = faces[f];
            float nx = norms[f][0] * c + norms[f][2] * s;
            float nz = -norms[f][0] * s + norms[f][2] * c;
            float ny = norms[f][1];
            quad(px[idx[0]], ly[idx[0]] + cy, pz[idx[0]],
                    px[idx[1]], ly[idx[1]] + cy, pz[idx[1]],
                    px[idx[2]], ly[idx[2]] + cy, pz[idx[2]],
                    px[idx[3]], ly[idx[3]] + cy, pz[idx[3]],
                    nx, ny, nz, Math.min(1f, r * shade), Math.min(1f, g * shade), Math.min(1f, b * shade), a, batch);
        }
    }

    private static final class Batch {
        private float[] data = new float[36 * 10 * 64];
        private FloatBuffer fb;
        int count = 0;

        void reset() { count = 0; }

        void v(float x, float y, float z, float nx, float ny, float nz,
               float r, float g, float b, float a) {
            int need = (count + 1) * FLOATS_PER_VERTEX;
            if (need > data.length) {
                float[] bigger = new float[data.length * 2];
                System.arraycopy(data, 0, bigger, 0, data.length);
                data = bigger;
                fb = null;
            }
            int i = count * FLOATS_PER_VERTEX;
            data[i] = x; data[i + 1] = y; data[i + 2] = z;
            data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz;
            data[i + 6] = r; data[i + 7] = g; data[i + 8] = b; data[i + 9] = a;
            count++;
        }

        FloatBuffer buffer() {
            int needed = count * FLOATS_PER_VERTEX;
            if (fb == null || fb.capacity() < needed) {
                fb = ByteBuffer.allocateDirect((needed + 3600) * 4)
                        .order(ByteOrder.nativeOrder())
                        .asFloatBuffer();
            }
            fb.clear();
            fb.put(data, 0, needed);
            fb.position(0);
            fb.limit(needed);
            return fb;
        }
    }
}
