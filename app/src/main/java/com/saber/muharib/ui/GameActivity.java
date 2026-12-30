package com.saber.muharib.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.saber.muharib.R;
import com.saber.muharib.game.Config;
import com.saber.muharib.game.Player;
import com.saber.muharib.game.Weapons;
import com.saber.muharib.game.World;
import com.saber.muharib.net.NetworkManager;

import java.util.HashMap;
import java.util.Map;

public class GameActivity extends android.app.Activity implements NetworkManager.Listener {
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_ADDRESS = "address";
    public static final String EXTRA_PORT = "port";
    public static final String EXTRA_CODE = "code";
    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_SENS = "sens";

    public static final int MODE_SOLO = 0;
    public static final int MODE_HOST = 1;
    public static final int MODE_JOIN = 2;
    public static final int MODE_RELAY_HOST = 3;
    public static final int MODE_RELAY_JOIN = 4;

    private static final long WORLD_SEED = 2026L;

    private GameView gv;
    private MinimapView minimap;
    private TextView txtAlive, txtKills, txtZone, txtFeed, txtHealth, txtAmmo, txtWeapon, txtHud, txtNet;
    private final World world = new World();
    private NetworkManager net;
    private Speech speech;
    private SoundFX fx;
    private PowerManager.WakeLock wakeLock;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Thread loopThread;
    private volatile boolean running = false;
    private int mode = MODE_SOLO;
    private String address = "";
    private int port = Config.NET_PORT;
    private String code = "";
    private String playerName = "المحارب صابر";
    private float sensitivity = 1f;
    private boolean endedShown = false;
    private boolean blindMode = true;
    private float scanCooldown = 0f;
    private float footCooldown = 0f;
    private int lastScanId = -1;

    private final Map<String, Player> peerPlayers = new HashMap<>();
    private int nextRemoteId = 10;
    private float netAccum = 0f, snapAccum = 0f, hudAccum = 0f;
    private volatile String fatalError = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Thread.setDefaultUncaughtExceptionHandler((th, ex) -> {
            try {
                android.util.Log.e("SaberCrash", "uncaught", ex);
                ui.post(() -> Toast.makeText(getApplicationContext(), "توقف المحارب صابر: " + ex, Toast.LENGTH_LONG).show());
            } catch (Throwable ignored) {}
        });
        setContentView(R.layout.activity_game);
        try {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);

        Intent in = getIntent();
        mode = in.getIntExtra(EXTRA_MODE, MODE_SOLO);
        address = in.getStringExtra(EXTRA_ADDRESS) != null ? in.getStringExtra(EXTRA_ADDRESS) : "192.168.43.1";
        port = in.getIntExtra(EXTRA_PORT, Config.NET_PORT);
        code = in.getStringExtra(EXTRA_CODE) != null ? in.getStringExtra(EXTRA_CODE) : "AYAN2026";
        playerName = in.getStringExtra(EXTRA_NAME) != null ? in.getStringExtra(EXTRA_NAME) : "المحارب صابر";
        sensitivity = in.getFloatExtra(EXTRA_SENS, 1f);

        gv = findViewById(R.id.gameView);
        minimap = findViewById(R.id.minimap);
        txtAlive = findViewById(R.id.txtAlive);
        txtKills = findViewById(R.id.txtKills);
        txtZone = findViewById(R.id.txtZone);
        txtFeed = findViewById(R.id.txtFeed);
        txtHealth = findViewById(R.id.txtHealth);
        txtAmmo = findViewById(R.id.txtAmmo);
        txtWeapon = findViewById(R.id.txtWeapon);
        txtHud = findViewById(R.id.txtHudMessage);
        txtNet = findViewById(R.id.txtNet);

        speech = new Speech(this);
        blindMode = getSharedPreferences("saber", MODE_PRIVATE).getBoolean("blind", true);
        boolean useSys = getSharedPreferences("saber", MODE_PRIVATE).getBoolean("use_sys_reader", true);
        speech.setUseSystemReader(useSys);
        speech.setEnabled(getSharedPreferences("saber", MODE_PRIVATE).getBoolean("voice", true));
        fx = new SoundFX(this);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) wakeLock = pm.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "saber:game");
        if (wakeLock != null) wakeLock.acquire();

        wireEvents();
        boolean isHost = mode == MODE_SOLO || mode == MODE_HOST || mode == MODE_RELAY_HOST;
        int bots = mode == MODE_SOLO ? 18 : (isHost ? 10 : 0);
        world.generate(WORLD_SEED, bots, playerName, isHost);
        gv.setWorld(world);
        gv.sensitivity = sensitivity;
        minimap.setWorld(world);

        findViewById(R.id.btnFire).setOnTouchListener((v, e) -> {
            gv.firing = e.getAction() == android.view.MotionEvent.ACTION_DOWN;
            return true;
        });
        findViewById(R.id.btnReload).setOnClickListener(v -> act("reload"));
        findViewById(R.id.btnJump).setOnClickListener(v -> act("jump"));
        findViewById(R.id.btnHeal).setOnClickListener(v -> act("heal"));
        findViewById(R.id.btnGrenade).setOnClickListener(v -> act("grenade"));
        findViewById(R.id.btnSwitch).setOnClickListener(v -> act("switch"));
        findViewById(R.id.btnListen).setOnClickListener(v -> announceStatus());
        findViewById(R.id.btnListen).setOnLongClickListener(v -> { scanSurroundings(true); return true; });

        if (mode != MODE_SOLO) startNetwork();
        else speech.say("بدأت المعركة! أنت المحارب صابر، استعد للمغامرة والتحدي");
        running = true;
        loopThread = new Thread(this::loop, "ayan-loop");
        loopThread.start();
        } catch (Throwable t) {
            android.util.Log.e("SaberCrash", "onCreate", t);
            Toast.makeText(this, "خطأ تشغيل: " + t, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void wireEvents() {
        world.events = new World.Events() {
            @Override public void onBlockDestroyed(World.Block b) {
                fx.play("destroy");
                if (world.authoritative && net != null && net.isRunning()) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("t", "fx"); o.put("k", "destroy"); o.put("id", b.id);
                        o.put("x", b.x); o.put("y", b.y); o.put("z", b.z);
                    } catch (JSONException ignored) {}
                    net.broadcast(o);
                }
            }
            @Override public void onPlayerKilled(Player victim, Player killer, String cause) {
                fx.play("hit");
                String who = killer == null ? cause : killer.name;
                if (victim == world.local) {
                    speech.say("تم إقصاؤك بواسطة " + who);
                    ui.post(() -> showEnd(false));
                } else if (killer == world.local) {
                    speech.say("إقصاء! " + victim.name);
                    fx.play("chime");
                }
                if (world.authoritative && net != null && net.isRunning()) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("t", "fx"); o.put("k", "kill");
                        o.put("victim", victim.name); o.put("killer", who);
                    } catch (JSONException ignored) {}
                    net.broadcast(o);
                }
            }
            @Override public void onShot(Player shooter, int weapon, float ox, float oy, float oz, float dx, float dy, float dz) {
                if (shooter == world.local) gv.renderer.addShake(weapon == Weapons.SNIPER ? 0.5f : 0.14f);
                if (world.authoritative && net != null && net.isRunning()) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("t", "shot"); o.put("id", shooter.id); o.put("w", weapon);
                        o.put("ox", ox); o.put("oy", oy); o.put("oz", oz);
                        o.put("dx", dx); o.put("dy", dy); o.put("dz", dz);
                    } catch (JSONException ignored) {}
                    net.broadcast(o);
                }
            }
            @Override public void onExplosion(float x, float y, float z, float radius) {
                fx.play("explosion");
                float d = (float) Math.hypot(x - world.local.x, z - world.local.z);
                gv.renderer.addShake(Math.max(0.1f, 1.1f - d / 20f));
                if (world.authoritative && net != null && net.isRunning()) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("t", "fx"); o.put("k", "boom");
                        o.put("x", x); o.put("y", y); o.put("z", z); o.put("r", radius);
                    } catch (JSONException ignored) {}
                    net.broadcast(o);
                }
            }
            @Override public void onSound(String kind) { fx.play(kind); }
            @Override public void onSpeak(String text) {
                speech.say(text);
                speech.vibrate(60);
            }
            @Override public void onHudMessage(String text) {
                ui.post(() -> {
                    txtHud.setText(text);
                    txtHud.setVisibility(View.VISIBLE);
                    ui.postDelayed(() -> txtHud.setVisibility(View.GONE), 1800);
                });
            }
            @Override public void onZoneChanged(float cx, float cz, float radius) {
                if (world.authoritative && net != null && net.isRunning()) {
                    JSONObject o = new JSONObject();
                    try {
                        o.put("t", "zone"); o.put("cx", cx); o.put("cz", cz); o.put("r", radius);
                    } catch (JSONException ignored) {}
                    net.broadcast(o);
                }
            }
        };
    }

    private void startNetwork() {
        net = new NetworkManager(this, this);
        if (mode == MODE_HOST) {
            net.startHost(Config.NET_PORT);
            runOnUiThread(() -> txtNet.setText("غرفة محلية · " + NetworkManager.localIp(this) + ":" + Config.NET_PORT));
        } else if (mode == MODE_JOIN) {
            net.connect(address, port, null);
            runOnUiThread(() -> txtNet.setText("متصل بـ " + address + ":" + port));
        } else if (mode == MODE_RELAY_HOST) {
            net.startRelayHost(address, port, code);
            runOnUiThread(() -> txtNet.setText("غرفة إنترنت · الرمز: " + code));
        } else if (mode == MODE_RELAY_JOIN) {
            net.connect(address, port, code);
            runOnUiThread(() -> txtNet.setText("غرفة إنترنت · " + code));
        }
        if (txtNet != null) txtNet.setVisibility(View.VISIBLE);
    }

    private void act(String action) {
        synchronized (world) {
            Player p = world.local;
            if (p == null || !p.alive) return;
            switch (action) {
                case "jump": world.jump(p); break;
                case "reload": world.startReload(p); break;
                case "heal": world.useMedkit(p); break;
                case "grenade": world.throwGrenade(p); break;
                case "switch": world.cycleWeapon(p); break;
            }
        }
        if (net != null && net.isRunning()) {
            JSONObject o = new JSONObject();
            try { o.put("t", "act"); o.put("a", action); } catch (JSONException ignored) {}
            net.send(o);
        }
    }

    private void announceStatus() {
        Player p = world.local;
        if (p == null) return;
        String s = "الصحة " + (int) p.health + "، الدرع " + (int) p.armor +
                "، السلاح " + Weapons.name(p.weapon) + "، الذخيرة " + p.ammo[p.weapon] +
                "، الإقصاءات " + p.kills + "، الأحياء " + world.aliveCount() +
                "، نصف قطر المنطقة الآمنة " + (int) world.zoneRadius + " متر";
        speech.say(s);
        speech.toast(s);
    }

    private String dirName(float angle) {
        float a = angle;
        while (a > Math.PI) a -= Math.PI * 2;
        while (a < -Math.PI) a += Math.PI * 2;
        float d = (float) Math.toDegrees(a);
        if (Math.abs(d) < 25) return "أمامك";
        if (Math.abs(d) > 155) return "خلفك";
        if (d > 0) return d < 70 ? "أمام يمينك" : "يمينك";
        return d > -70 ? "أمام يسارك" : "يسارك";
    }

    private void scanSurroundings(boolean manual) {
        Player me = world.local;
        if (me == null) return;
        Player nearest = null; float best = 9999f;
        World.Loot nearLoot = null; float bestLoot = 9999f;
        synchronized (world) {
            for (Player p : world.players) {
                if (p == me || !p.alive) continue;
                float d = (float) Math.hypot(p.x - me.x, p.z - me.z);
                if (d < best) { best = d; nearest = p; }
            }
            for (World.Loot l : world.loot) {
                if (l.taken) continue;
                float d = (float) Math.hypot(l.x - me.x, l.z - me.z);
                if (d < bestLoot) { bestLoot = d; nearLoot = l; }
            }
        }
        StringBuilder sb = new StringBuilder();
        if (nearest != null) {
            float ang = (float) Math.atan2(nearest.z - me.z, nearest.x - me.x) - me.yaw;
            sb.append("عدو ").append(dirName(ang)).append(" على ").append((int) best).append(" متر. ");
            if (manual) speech.vibrate((int) Math.max(40, 200 - best * 3));
        } else {
            sb.append("لا يوجد أعداء قريبون. ");
        }
        if (nearLoot != null && bestLoot < 40f) {
            float ang = (float) Math.atan2(nearLoot.z - me.z, nearLoot.x - me.x) - me.yaw;
            String type = nearLoot.type == World.LOOT_MEDKIT ? "حقيبة إسعاف" : nearLoot.type == World.LOOT_WEAPON ? "سلاح" : nearLoot.type == World.LOOT_AMMO ? "ذخيرة" : "عتاد";
            sb.append(type).append(" ").append(dirName(ang)).append(" ").append((int) bestLoot).append(" متر. ");
        }
        float dz = (float) Math.hypot(me.x - world.zoneCx, me.z - world.zoneCz);
        if (dz > world.zoneRadius - 20f) sb.append("تحذير، اقترب من حدود المنطقة الآمنة. ");
        String msg = sb.toString();
        speech.say(msg);
        if (manual) speech.toast(msg);
    }

    private void handleBlindAssist(float dt) {
        if (!blindMode) return;
        Player me = world.local;
        if (me == null || !me.alive) return;
        scanCooldown -= dt;
        footCooldown -= dt;
        // footsteps
        if (Math.abs(gv.moveX) + Math.abs(gv.moveZ) > 0.2f && footCooldown <= 0f) {
            footCooldown = 0.42f;
            fx.play("footstep");
        }
        // periodic radar scan
        if (scanCooldown <= 0f) {
            scanCooldown = 6.5f;
            Player nearest = null; float best = 9999f;
            synchronized (world) {
                for (Player p : world.players) {
                    if (p == me || !p.alive) continue;
                    float d = (float) Math.hypot(p.x - me.x, p.z - me.z);
                    if (d < best) { best = d; nearest = p; }
                }
            }
            if (nearest != null && best < 45f) {
                float ang = (float) Math.atan2(nearest.z - me.z, nearest.x - me.x) - me.yaw;
                speech.say("عدو " + dirName(ang) + "، " + (int) best + " متر");
                if (best < 15f) { fx.play("enemy_near"); speech.vibrate(120); }
                else fx.play("radar");
            }
            float dz = (float) Math.hypot(me.x - world.zoneCx, me.z - world.zoneCz);
            if (dz > world.zoneRadius - 15f) {
                fx.play("warning");
                speech.say("تحذير، أنت قرب حدود المنطقة الآمنة، اتجه للداخل");
                speech.vibrate(180);
            }
        }
        // aim assist: gently nudge toward nearest visible enemy when firing in blind mode
        if (gv.firing) {
            Player target = null; float best = 60f;
            synchronized (world) {
                for (Player p : world.players) {
                    if (p == me || !p.alive) continue;
                    float d = (float) Math.hypot(p.x - me.x, p.z - me.z);
                    if (d < best) { best = d; target = p; }
                }
            }
            if (target != null) {
                float desired = (float) Math.atan2(target.z - me.z, target.x - me.x);
                float diff = desired - me.yaw;
                while (diff > Math.PI) diff -= Math.PI * 2;
                while (diff < -Math.PI) diff += Math.PI * 2;
                me.yaw += diff * Math.min(1f, dt * 2.2f);
                float dy = (target.y + 1.2f) - me.eyeY();
                float desiredPitch = (float) Math.atan2(dy, Math.max(1f, best));
                me.pitch += (desiredPitch - me.pitch) * Math.min(1f, dt * 2.0f);
            }
        }
    }

    private void loop() {
        long last = System.nanoTime();
        while (running) {
            try {
                long now = System.nanoTime();
                float dt = Math.min(0.06f, (now - last) / 1e9f);
                last = now;
                synchronized (world) {
                    Player p = world.local;
                    if (p != null && p.alive) {
                        float fwdX = p.forwardX(), fwdZ = p.forwardZ();
                        float rightX = -fwdZ, rightZ = fwdX;
                        float mx = gv.moveX * rightX + gv.moveZ * fwdX;
                        float mz = gv.moveX * rightZ + gv.moveZ * fwdZ;
                        world.movePlayer(p, mx, mz, dt);
                        if (gv.firing) {
                            float cp = (float) Math.cos(p.pitch);
                            world.fire(p, p.x, p.eyeY(), p.z,
                                    fwdX * cp, (float) Math.sin(p.pitch), fwdZ * cp, false);
                        }
                    }
                    world.update(dt, world.authoritative);
                }

                if (net != null && net.isRunning()) {
                    netAccum += dt;
                    snapAccum += dt;
                    if (netAccum >= 1f / Config.NET_HZ) {
                        netAccum = 0f;
                        sendInput();
                    }
                    if (world.authoritative && snapAccum >= 0.12f) {
                        snapAccum = 0f;
                        broadcastSnapshot();
                    }
                }
                hudAccum += dt;
                if (hudAccum >= 0.12f) {
                    hudAccum = 0f;
                    ui.post(this::refreshHud);
                }
                handleBlindAssist(dt);
                if (world.matchOver && !endedShown) {
                    endedShown = true;
                    ui.post(() -> showEnd(world.local != null && world.local.alive));
                }
                try { Thread.sleep(12); } catch (InterruptedException ignored) {}
            } catch (Throwable t) {
                running = false;
                fatalError = t.toString();
                ui.post(() -> {
                    Toast.makeText(GameActivity.this, "خطأ: " + fatalError, Toast.LENGTH_LONG).show();
                    try {
                        new AlertDialog.Builder(GameActivity.this)
                                .setTitle("حدث خطأ")
                                .setMessage(String.valueOf(fatalError))
                                .setPositiveButton("عودة", (d, w) -> finish())
                                .show();
                    } catch (Throwable ignored) { finish(); }
                });
            }
        }
    }

    private void sendInput() {
        Player p = world.local;
        if (p == null) return;
        float fwdX = p.forwardX(), fwdZ = p.forwardZ();
        float rightX = -fwdZ, rightZ = fwdX;
        float mx = gv.moveX * rightX + gv.moveZ * fwdX;
        float mz = gv.moveX * rightZ + gv.moveZ * fwdZ;
        float cp = (float) Math.cos(p.pitch);
        JSONObject o = new JSONObject();
        try {
            o.put("t", "input");
            o.put("x", p.x); o.put("y", p.y); o.put("z", p.z);
            o.put("yaw", p.yaw); o.put("pitch", p.pitch);
            o.put("mx", mx); o.put("mz", mz);
            o.put("w", p.weapon);
            o.put("fire", gv.firing ? 1 : 0);
            o.put("ox", p.x); o.put("oy", p.eyeY()); o.put("oz", p.z);
            o.put("dx", fwdX * cp); o.put("dy", (float) Math.sin(p.pitch)); o.put("dz", fwdZ * cp);
        } catch (JSONException ignored) {}
        net.send(o);
    }

    private void broadcastSnapshot() {
        JSONObject o = new JSONObject();
        try {
            JSONArray arr = new JSONArray();
            for (Player p : world.players) {
                JSONObject j = new JSONObject();
                j.put("id", p.id); j.put("name", p.name);
                j.put("x", p.x); j.put("y", p.y); j.put("z", p.z);
                j.put("yaw", p.yaw); j.put("pitch", p.pitch);
                j.put("hp", p.health); j.put("ar", p.armor); j.put("hm", p.helmet);
                j.put("alive", p.alive ? 1 : 0); j.put("k", p.kills);
                j.put("w", p.weapon); j.put("med", p.medkits); j.put("gr", p.grenades);
                j.put("a", new JSONArray(p.ammo)); j.put("r", new JSONArray(p.reserve));
                arr.put(j);
            }
            o.put("t", "world"); o.put("players", arr);
            o.put("zone", new JSONArray().put(world.zoneCx).put(world.zoneCz).put(world.zoneRadius));
            JSONArray dead = new JSONArray();
            for (World.Block b : world.blocks) if (b.dead) dead.put(b.id);
            o.put("dead", dead);
            JSONArray taken = new JSONArray();
            for (World.Loot l : world.loot) if (l.taken) taken.put(l.id);
            o.put("taken", taken);
            o.put("feed", new JSONArray(world.killFeed));
        } catch (JSONException ignored) {}
        net.broadcast(o);
    }

    @Override
    public void onConnected(boolean host, String selfId) {
        ui.post(() -> {
            if (host) speech.say("تم إنشاء الغرفة، شارك العنوان أو الرمز مع أصدقائك");
            else speech.say("تم الاتصال بالغرفة، استعد للمعركة");
        });
        if (!host) {
            JSONObject hello = new JSONObject();
            try { hello.put("t", "hello"); hello.put("name", playerName); } catch (JSONException ignored) {}
            net.send(hello);
        }
    }

    @Override
    public void onMessage(JSONObject msg, String fromId) {
        try {
            String t = msg.optString("t");
            if (t.equals("room") || t.equals("peer")) return;
            synchronized (world) {
                if (world.authoritative) handleHostMessage(msg, fromId);
                else handleClientMessage(msg);
            }
        } catch (Throwable ignored) {}
    }

    private void handleHostMessage(JSONObject msg, String fromId) {
        String t = msg.optString("t");
        if (t.equals("hello")) {
            Player p = peerPlayers.get(fromId);
            if (p == null) {
                int id = nextRemoteId++;
                p = new Player(id, msg.optString("name", "محارب"));
                for (int tries = 0; tries < 30; tries++) {
                    float a = (float) Math.random() * 6.28318f;
                    float x = (float) Math.cos(a) * (15f + (float) Math.random() * 40f);
                    float z = (float) Math.sin(a) * (15f + (float) Math.random() * 40f);
                    if (!world.collidesSolid(x, z, 0.8f)) { p.x = x; p.z = z; break; }
                }
                peerPlayers.put(fromId, p);
                world.players.add(p);
                JSONObject welcome = new JSONObject();
                try { welcome.put("t", "welcome"); welcome.put("id", id); welcome.put("seed", WORLD_SEED); }
                catch (JSONException ignored) {}
                net.sendTo(fromId, welcome.toString() + "\n");
                ui.post(() -> speech.say("انضم لاعب جديد إلى المعركة"));
            }
        } else if (t.equals("input") || t.equals("act")) {
            Player p = peerPlayers.get(fromId);
            if (p == null || !p.alive) return;
            if (t.equals("input")) {
                p.yaw = (float) msg.optDouble("yaw", p.yaw);
                p.pitch = (float) msg.optDouble("pitch", p.pitch);
                p.weapon = msg.optInt("w", p.weapon);
                world.movePlayer(p, (float) msg.optDouble("mx", 0), (float) msg.optDouble("mz", 0), 1f / Config.NET_HZ);
                if (msg.optInt("fire", 0) == 1) {
                    world.fire(p,
                            (float) msg.optDouble("ox", p.x), (float) msg.optDouble("oy", p.eyeY()), (float) msg.optDouble("oz", p.z),
                            (float) msg.optDouble("dx", p.forwardX()), (float) msg.optDouble("dy", 0), (float) msg.optDouble("dz", p.forwardZ()),
                            false);
                }
            } else {
                String a = msg.optString("a");
                switch (a) {
                    case "jump": world.jump(p); break;
                    case "reload": world.startReload(p); break;
                    case "heal": world.useMedkit(p); break;
                    case "grenade": world.throwGrenade(p); break;
                    case "switch": world.cycleWeapon(p); break;
                }
            }
        }
    }

    private void handleClientMessage(JSONObject msg) {
        String t = msg.optString("t");
        try {
            switch (t) {
                case "welcome": {
                    int id = msg.optInt("id", -1);
                    if (world.local != null) world.local.id = id;
                    break;
                }
                case "shot": {
                    float ox = (float) msg.optDouble("ox", 0), oy = (float) msg.optDouble("oy", 0), oz = (float) msg.optDouble("oz", 0);
                    float dx = (float) msg.optDouble("dx", 1), dy = (float) msg.optDouble("dy", 0), dz = (float) msg.optDouble("dz", 0);
                    Player shooter = world.findPlayer(msg.optInt("id", -1));
                    if (shooter != null) {
                        world.fire(shooter, ox, oy, oz, dx, dy, dz, true);
                    } else {
                        World.Tracer tr = new World.Tracer();
                        tr.x1 = ox; tr.y1 = oy; tr.z1 = oz;
                        tr.x2 = ox + dx * 60f; tr.y2 = oy + dy * 60f; tr.z2 = oz + dz * 60f;
                        world.tracers.add(tr);
                    }
                    fx.play("shot");
                    break;
                }
                case "zone": {
                    world.zoneCx = (float) msg.optDouble("cx", 0);
                    world.zoneCz = (float) msg.optDouble("cz", 0);
                    world.zoneRadius = (float) msg.optDouble("r", world.zoneRadius);
                    break;
                }
                case "fx": {
                    String k = msg.optString("k");
                    if (k.equals("destroy")) {
                        int id = msg.optInt("id");
                        for (World.Block b : world.blocks) if (b.id == id) b.dead = true;
                        fx.play("destroy");
                    } else if (k.equals("boom")) {
                        World.Explosion e = new World.Explosion();
                        e.x = (float) msg.optDouble("x", 0); e.y = (float) msg.optDouble("y", 0);
                        e.z = (float) msg.optDouble("z", 0); e.radius = (float) msg.optDouble("r", 6f);
                        e.life = e.maxLife;
                        world.explosions.add(e);
                        fx.play("explosion");
                        gv.renderer.addShake(0.5f);
                    } else if (k.equals("kill")) {
                        world.killFeed.add(0, msg.optString("killer") + " ◄ " + msg.optString("victim"));
                        if (world.killFeed.size() > 5) world.killFeed.remove(world.killFeed.size() - 1);
                        fx.play("hit");
                    }
                    break;
                }
                case "world": {
                    JSONArray arr = msg.optJSONArray("players");
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject j = arr.optJSONObject(i);
                            if (j == null) continue;
                            int id = j.optInt("id");
                            Player p = world.findPlayer(id);
                            if (p == null) {
                                p = new Player(id, j.optString("name", "محارب"));
                                p.bot = id < 10;
                                world.players.add(p);
                            }
                            if (p == world.local) {
                                p.health = (float) j.optDouble("hp", p.health);
                                p.armor = (float) j.optDouble("ar", p.armor);
                                p.helmet = (float) j.optDouble("hm", p.helmet);
                                p.alive = j.optInt("alive", 1) == 1;
                                p.kills = j.optInt("k", p.kills);
                                p.weapon = j.optInt("w", p.weapon);
                                p.medkits = j.optInt("med", p.medkits);
                                p.grenades = j.optInt("gr", p.grenades);
                            } else {
                                p.name = j.optString("name", p.name);
                                p.x = (float) j.optDouble("x", p.x);
                                p.y = (float) j.optDouble("y", p.y);
                                p.z = (float) j.optDouble("z", p.z);
                                p.yaw = (float) j.optDouble("yaw", p.yaw);
                                p.pitch = (float) j.optDouble("pitch", p.pitch);
                                p.health = (float) j.optDouble("hp", p.health);
                                p.armor = (float) j.optDouble("ar", p.armor);
                                p.alive = j.optInt("alive", 1) == 1;
                                p.kills = j.optInt("k", p.kills);
                                p.weapon = j.optInt("w", p.weapon);
                            }
                        }
                    }
                    JSONArray zone = msg.optJSONArray("zone");
                    if (zone != null && zone.length() >= 3) {
                        world.zoneCx = (float) zone.optDouble(0, 0);
                        world.zoneCz = (float) zone.optDouble(1, 0);
                        world.zoneRadius = (float) zone.optDouble(2, world.zoneRadius);
                    }
                    JSONArray dead = msg.optJSONArray("dead");
                    if (dead != null) {
                        for (int i = 0; i < dead.length(); i++) {
                            int id = dead.optInt(i, -1);
                            for (World.Block b : world.blocks) if (b.id == id) b.dead = true;
                        }
                    }
                    JSONArray taken = msg.optJSONArray("taken");
                    if (taken != null) {
                        for (int i = 0; i < taken.length(); i++) {
                            int id = taken.optInt(i, -1);
                            for (World.Loot l : world.loot) if (l.id == id) l.taken = true;
                        }
                    }
                    JSONArray feed = msg.optJSONArray("feed");
                    if (feed != null) {
                        world.killFeed.clear();
                        for (int i = 0; i < feed.length(); i++) world.killFeed.add(feed.optString(i));
                    }
                    break;
                }
            }
        } catch (Exception ignored) {}
    }

    private void refreshHud() {
        Player p = world.local;
        if (p == null) return;
        txtAlive.setText("الأحياء: " + world.aliveCount());
        txtKills.setText("الإقصاءات: " + p.kills);
        txtZone.setText(world.zoneShrinking ? "المنطقة تنكمش! " + (int) world.zoneRadius + "م"
                : "المنطقة الآمنة: " + (int) world.zoneRadius + "م · " + (int) Math.max(0, world.zoneTimer) + "ث");
        txtHealth.setText("الصحة " + (int) p.health + " | الدرع " + (int) p.armor + " | الخوذة " + (int) p.helmet
                + " | إسعاف " + p.medkits + " | قنابل " + p.grenades);
        txtAmmo.setText(p.ammo[p.weapon] + " / " + p.reserve[p.weapon]
                + (p.reloadTimer > 0f ? "  (إعادة تعبئة...)" : ""));
        txtWeapon.setText(Weapons.name(p.weapon));
        StringBuilder sb = new StringBuilder();
        for (String s : world.killFeed) sb.append(s).append('\n');
        txtFeed.setText(sb.toString());
        minimap.invalidate();
    }

    private void showEnd(boolean won) {
        if (isFinishing()) return;
        Player p = world.local;
        String title = won ? "الفوز! أنت المحارب صابر" : "انتهت المعركة";
        String msg = "الإقصاءات: " + (p == null ? 0 : p.kills)
                + "\nالضرر: " + (int) (p == null ? 0 : p.damageDealt)
                + "\nزمن البقاء: " + (int) world.elapsed + " ثانية"
                + "\nالأحياء المتبقون: " + world.aliveCount();
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setCancelable(false)
                .setPositiveButton("جولة جديدة", (d, w) -> restart())
                .setNegativeButton("القائمة الرئيسية", (d, w) -> finish())
                .show();
    }

    private void restart() {
        Intent i = getIntent();
        finish();
        startActivity(i);
    }

    @Override
    public void onDisconnected(String reason) {
        ui.post(() -> Toast.makeText(this, reason, Toast.LENGTH_LONG).show());
    }

    @Override
    public void onLog(String text) {
        ui.post(() -> {
            if (txtNet != null) txtNet.setText(txtNet.getText() + " | " + text);
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        gv.onPause();
        running = false;
        if (net != null) net.stop();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
    }

    @Override
    protected void onResume() {
        super.onResume();
        gv.onResume();
    }

    @Override
    protected void onDestroy() {
        running = false;
        if (net != null) net.stop();
        if (speech != null) speech.destroy();
        if (fx != null) fx.release();
        super.onDestroy();
    }
}
