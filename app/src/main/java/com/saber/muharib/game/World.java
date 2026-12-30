package com.saber.muharib.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class World {
    public static final int KIND_WALL = 0;
    public static final int KIND_CRATE = 1;
    public static final int KIND_BARREL = 2;
    public static final int KIND_TRUNK = 3;
    public static final int KIND_LEAVES = 4;
    public static final int KIND_ROCK = 5;
    public static final int KIND_VEHICLE = 6;
    public static final int KIND_ROOF = 7;
    public static final int KIND_TOWER = 8;

    public static final int LOOT_WEAPON = 0;
    public static final int LOOT_AMMO = 1;
    public static final int LOOT_MEDKIT = 2;
    public static final int LOOT_ARMOR = 3;
    public static final int LOOT_HELMET = 4;
    public static final int LOOT_GRENADE = 5;

    public static class Block {
        public int id;
        public float x, y, z, sx, sy, sz;
        public float r, g, b;
        public int hp, maxHp;
        public int kind;
        public boolean solid = true;
        public boolean destructible = true;
        public boolean dead = false;
        public float rot = 0f;
    }

    public static class Loot {
        public int id;
        public float x, y, z;
        public int type, weapon, amount;
        public boolean taken = false;
        public float phase = 0f;
    }

    public static class Tracer {
        public float x1, y1, z1, x2, y2, z2;
        public float life = 0.11f;
        public float r = 1f, g = 0.86f, b = 0.35f;
    }

    public static class Explosion {
        public float x, y, z, radius;
        public float life, maxLife = 0.45f;
    }

    public static class Grenade {
        public float x, y, z, vx, vy, vz;
        public float fuse = 2.4f;
        public Player owner;
    }

    public interface Events {
        void onBlockDestroyed(Block b);
        void onPlayerKilled(Player victim, Player killer, String cause);
        void onShot(Player shooter, int weapon, float ox, float oy, float oz, float dx, float dy, float dz);
        void onExplosion(float x, float y, float z, float radius);
        void onSound(String kind);
        void onSpeak(String text);
        void onHudMessage(String text);
        void onZoneChanged(float cx, float cz, float radius);
    }

    public final List<Block> blocks = new ArrayList<>();
    public final List<Loot> loot = new ArrayList<>();
    public final List<Player> players = new ArrayList<>();
    public final List<Tracer> tracers = new ArrayList<>();
    public final List<Explosion> explosions = new ArrayList<>();
    public final List<Grenade> grenades = new ArrayList<>();
    public final List<String> killFeed = new ArrayList<>();
    public Events events;
    public long seed = 2026L;
    public boolean authoritative = true;
    public boolean matchOver = false;
    public float elapsed = 0f;
    public int nextBlockId = 1, nextLootId = 1, nextPlayerId = 1;

    public float zoneCx = 0f, zoneCz = 0f;
    public float zoneRadius = 105f;
    public float zoneTargetRadius = 105f;
    public float zoneTimer = 45f;
    public int zonePhase = 0;
    public boolean zoneShrinking = false;
    public float zoneDamageTick = 0f;

    public Player local;

    public void generate(long seed, int botCount, String localName, boolean isHost) {
        this.seed = seed;
        this.authoritative = isHost;
        this.matchOver = false;
        this.elapsed = 0f;
        blocks.clear();
        loot.clear();
        players.clear();
        tracers.clear();
        explosions.clear();
        grenades.clear();
        killFeed.clear();
        nextBlockId = 1;
        nextLootId = 1;
        nextPlayerId = 1;
        zoneCx = 0f;
        zoneCz = 0f;
        zoneRadius = 105f;
        zoneTargetRadius = 78f;
        zoneTimer = 40f;
        zonePhase = 0;
        zoneShrinking = false;

        Random rnd = new Random(seed);
        buildIsland(rnd);

        local = new Player(nextPlayerId++, localName == null ? "المحارب صابر" : localName);
        spawnPlayer(local, rnd);
        players.add(local);

        String[] botNames = {"صقر", "عاصفة", "شبح", "برق", "أسد", "ثعلب", "صاعقة", "فارس", "نمر", "رحّال", "جبل", "سيف", "قاهر", "بطل", "منتقم", "غزال", "رماد", "نار"};
        for (int i = 0; i < botCount; i++) {
            Player b = new Player(nextPlayerId++, botNames[i % botNames.length] + (i >= botNames.length ? (i + 1) : ""));
            b.bot = true;
            spawnPlayer(b, rnd);
            players.add(b);
        }
    }

    private void addBlock(float x, float y, float z, float sx, float sy, float sz, float r, float g, float b, int kind, int hp) {
        Block blk = new Block();
        blk.id = nextBlockId++;
        blk.x = x; blk.y = y; blk.z = z;
        blk.sx = sx; blk.sy = sy; blk.sz = sz;
        blk.r = r; blk.g = g; blk.b = b;
        blk.kind = kind;
        blk.hp = hp;
        blk.maxHp = hp;
        blk.destructible = kind != KIND_ROCK && kind != KIND_TOWER;
        if (kind == KIND_LEAVES) blk.solid = false;
        blocks.add(blk);
    }

    private void addLoot(float x, float z, int type, int weapon, int amount) {
        Loot l = new Loot();
        l.id = nextLootId++;
        l.x = x; l.y = 0.55f; l.z = z;
        l.type = type; l.weapon = weapon; l.amount = amount;
        l.phase = (float) (Math.random() * Math.PI * 2);
        loot.add(l);
    }

    private void buildIsland(Random rnd) {
        float[][] buildingSpots = {
            {-52, -50}, {-16, -56}, {22, -52}, {54, -38},
            {-58, -8}, {-20, -12}, {18, -10}, {56, 6},
            {-48, 34}, {-12, 30}, {26, 34}, {54, 48},
            {-46, 62}, {2, 62}, {42, 66}, {0, -2}
        };
        for (int i = 0; i < buildingSpots.length; i++) {
            float bx = buildingSpots[i][0] + (rnd.nextFloat() - 0.5f) * 6f;
            float bz = buildingSpots[i][1] + (rnd.nextFloat() - 0.5f) * 6f;
            float w = 9f + rnd.nextFloat() * 5f;
            float d = 8f + rnd.nextFloat() * 5f;
            float h = 4.2f;
            float t = 0.55f;
            float wallR = 0.72f + rnd.nextFloat() * 0.16f;
            float wallG = 0.66f + rnd.nextFloat() * 0.12f;
            float wallB = 0.55f + rnd.nextFloat() * 0.12f;

            addBlock(bx, h / 2f, bz - d / 2f, w, h, t, wallR, wallG, wallB, KIND_WALL, 170);
            addBlock(bx, h / 2f, bz + d / 2f, w, h, t, wallR, wallG, wallB, KIND_WALL, 170);
            addBlock(bx - w / 2f, h / 2f, bz, t, h, d, wallR, wallG, wallB, KIND_WALL, 170);
            float half = (w - 3.2f) / 2f;
            float seg = (d - half) / 2f;
            addBlock(bx + w / 2f, h / 2f, bz - (d - seg) / 2f, t, h, seg, wallR, wallG, wallB, KIND_WALL, 170);
            addBlock(bx + w / 2f, h / 2f, bz + (d - seg) / 2f, t, h, seg, wallR, wallG, wallB, KIND_WALL, 170);

            addBlock(bx, h + 0.16f, bz, w + 0.5f, 0.32f, d + 0.5f, 0.42f, 0.36f, 0.32f, KIND_ROOF, 260);

            for (int k = 0; k < 2 + rnd.nextInt(3); k++) {
                float lx = bx + (rnd.nextFloat() - 0.5f) * (w - 2.4f);
                float lz = bz + (rnd.nextFloat() - 0.5f) * (d - 2.4f);
                addLoot(lx, lz, rnd.nextInt(6), rnd.nextInt(5), 1);
            }
            float cx = bx + (rnd.nextFloat() - 0.5f) * (w - 3f);
            float cz = bz + (rnd.nextFloat() - 0.5f) * (d - 3f);
            addBlock(cx, 0.6f, cz, 1.2f, 1.2f, 1.2f, 0.62f, 0.44f, 0.24f, KIND_CRATE, 70);
        }

        for (int i = 0; i < 55; i++) {
            float x = (rnd.nextFloat() - 0.5f) * 150f;
            float z = (rnd.nextFloat() - 0.5f) * 150f;
            if (Math.abs(x) < 3f && Math.abs(z) < 3f) continue;
            int kind = rnd.nextBoolean() ? KIND_CRATE : KIND_BARREL;
            if (kind == KIND_CRATE) {
                addBlock(x, 0.65f, z, 1.3f, 1.3f, 1.3f, 0.60f, 0.43f, 0.22f, KIND_CRATE, 65);
            } else {
                addBlock(x, 0.6f, z, 0.9f, 1.2f, 0.9f, 0.85f, 0.20f, 0.14f, KIND_BARREL, 25);
            }
        }

        for (int i = 0; i < 65; i++) {
            float x = (rnd.nextFloat() - 0.5f) * 156f;
            float z = (rnd.nextFloat() - 0.5f) * 156f;
            float trunkH = 3f + rnd.nextFloat() * 2.5f;
            addBlock(x, trunkH / 2f, z, 0.65f, trunkH, 0.65f, 0.36f, 0.24f, 0.14f, KIND_TRUNK, 90);
            addBlock(x, trunkH + 1.1f, z, 3.2f, 2.4f, 3.2f, 0.16f, 0.45f + rnd.nextFloat() * 0.12f, 0.18f, KIND_LEAVES, 75);
            if (rnd.nextFloat() < 0.35f) {
                addLoot(x + 1.4f, z + 1.2f, rnd.nextInt(6), rnd.nextInt(5), 1);
            }
        }

        for (int i = 0; i < 32; i++) {
            float x = (rnd.nextFloat() - 0.5f) * 152f;
            float z = (rnd.nextFloat() - 0.5f) * 152f;
            float s = 1.4f + rnd.nextFloat() * 2.2f;
            addBlock(x, s * 0.35f, z, s, s * 0.7f, s * 0.85f, 0.46f, 0.45f, 0.43f, KIND_ROCK, 9999);
        }

        for (int i = 0; i < 10; i++) {
            float x = (rnd.nextFloat() - 0.5f) * 130f;
            float z = (rnd.nextFloat() - 0.5f) * 130f;
            float a = rnd.nextFloat() * 3.14159f;
            int start = blocks.size();
            addBlock(x, 0.75f, z, 4.4f, 1.0f, 2.2f, 0.22f, 0.42f, 0.68f, KIND_VEHICLE, 220);
            addBlock(x, 1.55f, z, 2.1f, 0.85f, 2.0f, 0.26f, 0.48f, 0.74f, KIND_VEHICLE, 220);
            blocks.get(start).rot = a;
            blocks.get(start + 1).rot = a;
        }

        for (int i = 0; i < 4; i++) {
            float a = i * 1.5708f + 0.4f;
            float tx = (float) Math.cos(a) * 30f, tz = (float) Math.sin(a) * 30f;
            addBlock(tx, 3f, tz, 1.4f, 6f, 1.4f, 0.40f, 0.30f, 0.20f, KIND_TOWER, 9999);
            addBlock(tx, 6.2f, tz, 3.8f, 0.4f, 3.8f, 0.35f, 0.27f, 0.18f, KIND_TOWER, 9999);
        }

        for (int i = 0; i < 36; i++) {
            float x = (rnd.nextFloat() - 0.5f) * 145f;
            float z = (rnd.nextFloat() - 0.5f) * 145f;
            addLoot(x, z, rnd.nextInt(6), rnd.nextInt(5), 1);
        }
    }

    private void spawnPlayer(Player p, Random rnd) {
        for (int tries = 0; tries < 40; tries++) {
            float a = rnd.nextFloat() * 6.28318f;
            float d = 12f + rnd.nextFloat() * 62f;
            float x = (float) Math.cos(a) * d;
            float z = (float) Math.sin(a) * d;
            if (!collidesSolid(x, z, 0.7f)) {
                p.reset(x, z);
                p.yaw = rnd.nextFloat() * 6.28318f;
                p.botTargetX = x;
                p.botTargetZ = z;
                return;
            }
        }
        p.reset(0f, 0f);
    }

    public boolean collidesSolid(float x, float z, float radius) {
        if (Math.abs(x) > Config.MAP_HALF - 1f || Math.abs(z) > Config.MAP_HALF - 1f) return true;
        for (Block b : blocks) {
            if (b.dead || !b.solid) continue;
            if (b.kind == KIND_ROOF && b.y - b.sy / 2f > 3.4f) continue;
            float hx = b.sx / 2f + radius;
            float hz = b.sz / 2f + radius;
            if (Math.abs(x - b.x) < hx && Math.abs(z - b.z) < hz) return true;
        }
        return false;
    }

    public void movePlayer(Player p, float mx, float mz, float dt) {
        if (!p.alive) return;
        float speed = Config.MOVE_SPEED;
        float nx = p.x + mx * speed * dt;
        if (!collidesSolid(nx, p.z, Config.PLAYER_RADIUS)) p.x = nx;
        float nz = p.z + mz * speed * dt;
        if (!collidesSolid(p.x, nz, Config.PLAYER_RADIUS)) p.z = nz;
        p.bob += (Math.abs(mx) + Math.abs(mz)) * dt * 9f;
    }

    public void jump(Player p) {
        if (p.alive && p.y <= 0.01f) p.vy = Config.JUMP_SPEED;
    }

    public void update(float dt, boolean simulateBots) {
        if (dt > 0.1f) dt = 0.1f;
        elapsed += dt;
        updateZone(dt);

        for (Player p : players) {
            if (!p.alive) continue;
            if (p.fireCooldown > 0f) p.fireCooldown -= dt;
            if (p.reloadTimer > 0f) {
                p.reloadTimer -= dt;
                if (p.reloadTimer <= 0f) finishReload(p);
            }
            if (p.hurtFlash > 0f) p.hurtFlash -= dt;
            if (p.respawnProtected > 0f) p.respawnProtected -= dt;
            if (simulateBots && p.bot) updateBot(p, dt);
            if (p.y > 0f || p.vy > 0f) {
                p.y += p.vy * dt;
                p.vy -= Config.GRAVITY * dt;
                if (p.y <= 0f) { p.y = 0f; p.vy = 0f; }
            }
            float dx = p.x - zoneCx, dz = p.z - zoneCz;
            if (Math.hypot(dx, dz) > zoneRadius && authoritative) {
                damagePlayer(p, 5f * dt, null, "المنطقة الآمنة");
            }
            pickupNearby(p);
        }

        for (int i = grenades.size() - 1; i >= 0; i--) {
            Grenade g = grenades.get(i);
            g.fuse -= dt;
            g.vy -= Config.GRAVITY * dt;
            float nx = g.x + g.vx * dt;
            float nz = g.z + g.vz * dt;
            if (collidesSolid(nx, g.z, 0.2f)) g.vx *= -0.45f; else g.x = nx;
            if (collidesSolid(g.x, nz, 0.2f)) g.vz *= -0.45f; else g.z = nz;
            g.y += g.vy * dt;
            if (g.y < 0.3f) { g.y = 0.3f; g.vy = Math.abs(g.vy) * 0.35f; g.vx *= 0.7f; g.vz *= 0.7f; }
            if (g.fuse <= 0f) {
                explode(g.x, g.y, g.z, 7.5f, 90f, g.owner);
                grenades.remove(i);
            }
        }

        for (int i = tracers.size() - 1; i >= 0; i--) {
            tracers.get(i).life -= dt;
            if (tracers.get(i).life <= 0f) tracers.remove(i);
        }
        for (int i = explosions.size() - 1; i >= 0; i--) {
            explosions.get(i).life -= dt;
            if (explosions.get(i).life <= 0f) explosions.remove(i);
        }
        for (Loot l : loot) l.phase += dt * 2.4f;

        if (authoritative && !matchOver) {
            int alive = aliveCount();
            if (alive <= 1 && players.size() > 1) {
                matchOver = true;
                if (events != null) {
                    events.onSpeak(local != null && local.alive ? "فوز رائع! أنت آخر محارب حي، بطاقة الخير" : "انتهت المعركة، حظاً أوفر في الجولة القادمة");
                }
            }
        }
    }

    public int aliveCount() {
        int n = 0;
        for (Player p : players) if (p.alive) n++;
        return n;
    }

    private void updateZone(float dt) {
        if (!zoneShrinking) {
            zoneTimer -= dt;
            if (zoneTimer <= 0f) {
                zoneShrinking = true;
                zonePhase++;
                if (events != null) events.onSpeak("انكماش المنطقة الآمنة، تحرك نحو الدائرة الزرقاء");
            }
        } else {
            zoneRadius -= dt * (zonePhase <= 1 ? 1.9f : 2.6f);
            if (zoneRadius <= zoneTargetRadius) {
                zoneRadius = zoneTargetRadius;
                zoneShrinking = false;
                zoneTimer = Math.max(16f, 36f - zonePhase * 4f);
                zoneTargetRadius = Math.max(7f, zoneRadius * 0.55f);
            }
        }
    }

    private void updateBot(Player b, float dt) {
        b.botThink -= dt;
        int nearestId = -1;
        float nearestDist = 46f;
        for (Player other : players) {
            if (other == b || !other.alive) continue;
            float d = (float) Math.hypot(other.x - b.x, other.z - b.z);
            if (d < nearestDist && hasLineOfSight(b.x, b.eyeY(), b.z, other.x, other.eyeY(), other.z)) {
                nearestDist = d;
                nearestId = other.id;
            }
        }
        b.botTargetId = nearestId;
        float dx, dz;
        if (nearestId >= 0) {
            Player t = findPlayer(nearestId);
            dx = t.x - b.x;
            dz = t.z - b.z;
            b.yaw = (float) Math.atan2(dz, dx);
            b.pitch = (float) Math.atan2((t.y + 1.3f) - b.eyeY(), nearestDist);
            float strafe = (float) Math.sin(elapsed * 1.7f + b.id) * 0.55f;
            float len = Math.max(0.001f, nearestDist);
            float mx = dx / len - strafe * dz / len;
            float mz = dz / len + strafe * dx / len;
            movePlayer(b, mx, mz, dt);
            if (b.fireCooldown <= 0f && b.reloadTimer <= 0f) {
                if (b.ammo[b.weapon] <= 0) startReload(b);
                else fire(b, b.x, b.eyeY(), b.z, t.x - b.x, (t.y + 1.25f) - b.eyeY(), t.z - b.z, true);
            }
        } else {
            if (b.botThink <= 0f) {
                b.botThink = 1.2f + (float) Math.random() * 1.8f;
                float ang = (float) Math.random() * 6.28318f;
                float dist = Math.min(zoneRadius * 0.65f, 8f + (float) Math.random() * 26f);
                b.botTargetX = zoneCx + (float) Math.cos(ang) * dist;
                b.botTargetZ = zoneCz + (float) Math.sin(ang) * dist;
            }
            dx = b.botTargetX - b.x;
            dz = b.botTargetZ - b.z;
            float len = (float) Math.hypot(dx, dz);
            if (len > 1.2f) {
                b.yaw = (float) Math.atan2(dz, dx);
                movePlayer(b, dx / len, dz / len, dt);
            }
        }
        if (b.health < 45f && b.medkits > 0) {
            b.medkits--;
            b.health = Math.min(Config.MAX_HEALTH, b.health + 55f);
        }
    }

    public Player findPlayer(int id) {
        for (Player p : players) if (p.id == id) return p;
        return null;
    }

    public boolean hasLineOfSight(float x1, float y1, float z1, float x2, float y2, float z2) {
        float[] hit = rayBlocks(x1, y1, z1, x2 - x1, y2 - y1, z2 - z1,
                (float) Math.hypot(x2 - x1, z2 - z1));
        return hit == null;
    }

    public void startReload(Player p) {
        if (p.reloadTimer > 0f || p.ammo[p.weapon] >= Weapons.MAG[p.weapon]) return;
        if (p.reserve[p.weapon] <= 0) return;
        p.reloadTimer = Weapons.RELOAD[p.weapon];
        if (p == local && events != null) events.onSound("reload");
    }

    private void finishReload(Player p) {
        int need = Weapons.MAG[p.weapon] - p.ammo[p.weapon];
        int take = Math.min(need, p.reserve[p.weapon]);
        p.ammo[p.weapon] += take;
        p.reserve[p.weapon] -= take;
    }

    private static float dist3(float dx, float dy, float dz) {
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public void fire(Player p, float ox, float oy, float oz, float dx, float dy, float dz, boolean fromBot) {
        if (!p.alive || p.fireCooldown > 0f || p.reloadTimer > 0f) return;
        if (p.ammo[p.weapon] <= 0) {
            startReload(p);
            return;
        }
        p.ammo[p.weapon]--;
        p.fireCooldown = Weapons.RATE[p.weapon];
        float len = dist3(dx, dy, dz);
        if (len < 0.0001f) return;
        dx /= len; dy /= len; dz /= len;
        float range = Weapons.RANGE[p.weapon];
        float spread = Weapons.SPREAD[p.weapon] * (fromBot ? 2.8f : 1f);
        int pellets = Weapons.PELLETS[p.weapon];

        for (int k = 0; k < pellets; k++) {
            float sx = dx + (float) (Math.random() - 0.5) * spread * 2f;
            float sy = dy + (float) (Math.random() - 0.5) * spread * 2f;
            float sz = dz + (float) (Math.random() - 0.5) * spread * 2f;
            float sl = dist3(sx, sy, sz);
            sx /= sl; sy /= sl; sz /= sl;

            float bestT = range;
            Player hitPlayer = null;
            Block hitBlock = null;
            boolean headshot = false;

            for (Player other : players) {
                if (other == p || !other.alive) continue;
                float[] t = rayPlayer(ox, oy, oz, sx, sy, sz, other);
                if (t != null && t[0] < bestT) {
                    bestT = t[0];
                    hitPlayer = other;
                    hitBlock = null;
                    headshot = t[1] > 1.35f;
                }
            }
            float[] bh = rayBlocks(ox, oy, oz, sx, sy, sz, bestT);
            if (bh != null && bh[0] < bestT) {
                bestT = bh[0];
                hitPlayer = null;
                headshot = false;
                hitBlock = findBlockById((int) bh[1]);
            }

            float ex = ox + sx * bestT, ey = oy + sy * bestT, ez = oz + sz * bestT;
            addTracer(ox, oy, oz, ex, ey, ez);

            if (hitPlayer != null && authoritative) {
                float dmg = Weapons.DAMAGE[p.weapon] * (headshot ? 1.8f : 1f);
                damagePlayer(hitPlayer, dmg, p, Weapons.name(p.weapon));
            }
            if (hitBlock != null && authoritative) {
                damageBlock(hitBlock, Weapons.DAMAGE[p.weapon], p);
            }
        }
        if (events != null) {
            events.onShot(p, p.weapon, ox, oy, oz, dx, dy, dz);
            if (p == local) events.onSound("shot");
        }
    }

    private Block findBlockById(int id) {
        for (Block b : blocks) if (b.id == id) return b;
        return null;
    }

    private float[] rayBlocks(float ox, float oy, float oz, float dx, float dy, float dz, float maxT) {
        float bestT = maxT;
        int bestId = -1;
        for (Block b : blocks) {
            if (b.dead || !b.solid || b.kind == KIND_ROOF) continue;
            float t = rayAABB(ox, oy, oz, dx, dy, dz,
                    b.x - b.sx / 2f, b.y - b.sy / 2f, b.z - b.sz / 2f,
                    b.x + b.sx / 2f, b.y + b.sy / 2f, b.z + b.sz / 2f);
            if (t >= 0f && t < bestT) { bestT = t; bestId = b.id; }
        }
        return bestId < 0 ? null : new float[]{bestT, bestId};
    }

    private float[] rayPlayer(float ox, float oy, float oz, float dx, float dy, float dz, Player p) {
        float t = rayAABB(ox, oy, oz, dx, dy, dz,
                p.x - 0.45f, p.y, p.z - 0.45f,
                p.x + 0.45f, p.y + Config.PLAYER_HEIGHT, p.z + 0.45f);
        if (t < 0f) return null;
        float hy = oy + dy * t - p.y;
        return new float[]{t, hy};
    }

    private float rayAABB(float ox, float oy, float oz, float dx, float dy, float dz,
                          float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        float tmin = 0f, tmax = Float.MAX_VALUE;
        float[] o = {ox, oy, oz};
        float[] d = {dx, dy, dz};
        float[] mn = {minX, minY, minZ};
        float[] mx = {maxX, maxY, maxZ};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-6f) {
                if (o[i] < mn[i] || o[i] > mx[i]) return -1f;
            } else {
                float inv = 1f / d[i];
                float t1 = (mn[i] - o[i]) * inv;
                float t2 = (mx[i] - o[i]) * inv;
                if (t1 > t2) { float tmp = t1; t1 = t2; t2 = tmp; }
                tmin = Math.max(tmin, t1);
                tmax = Math.min(tmax, t2);
                if (tmin > tmax) return -1f;
            }
        }
        return tmin;
    }

    private void addTracer(float x1, float y1, float z1, float x2, float y2, float z2) {
        Tracer t = new Tracer();
        t.x1 = x1; t.y1 = y1; t.z1 = z1;
        t.x2 = x2; t.y2 = y2; t.z2 = z2;
        tracers.add(t);
        if (tracers.size() > 60) tracers.remove(0);
    }

    public void damageBlock(Block b, float dmg, Player attacker) {
        if (b.dead || !b.destructible) return;
        b.hp -= (int) dmg;
        if (b.hp <= 0) {
            b.dead = true;
            if (events != null) events.onBlockDestroyed(b);
            if (b.kind == KIND_BARREL) explode(b.x, b.y, b.z, 6.5f, 75f, attacker);
        }
    }

    public void explode(float x, float y, float z, float radius, float damage, Player attacker) {
        Explosion e = new Explosion();
        e.x = x; e.y = y; e.z = z; e.radius = radius;
        e.life = e.maxLife;
        explosions.add(e);
        if (events != null) events.onExplosion(x, y, z, radius);
        for (Player p : players) {
            if (!p.alive) continue;
            float d = dist3(p.x - x, (p.y + 1f) - y, p.z - z);
            if (d < radius) damagePlayer(p, damage * (1f - d / radius), attacker, "انفجار");
        }
        List<Block> snapshot = new ArrayList<>(blocks);
        for (Block b : snapshot) {
            if (b.dead || !b.destructible) continue;
            float d = dist3(b.x - x, b.y - y, b.z - z);
            if (d < radius) {
                if (b.kind == KIND_BARREL && b.hp > 0) {
                    b.dead = true;
                    if (events != null) events.onBlockDestroyed(b);
                    explode(b.x, b.y, b.z, 6.5f, 75f, attacker);
                } else {
                    damageBlock(b, damage * 1.4f * (1f - d / radius), attacker);
                }
            }
        }
    }

    public void damagePlayer(Player target, float amount, Player attacker, String cause) {
        if (!target.alive || amount <= 0f) return;
        float remain = amount;
        if (target.helmet > 0f && (cause.contains("بندقية") || amount > 30f)) {
            float absorbed = Math.min(target.helmet, remain * 0.35f);
            target.helmet -= absorbed;
            remain -= absorbed;
        }
        if (target.armor > 0f) {
            float absorbed = Math.min(target.armor, remain * 0.45f);
            target.armor -= absorbed;
            remain -= absorbed;
        }
        target.health -= remain;
        target.hurtFlash = 0.3f;
        if (attacker != null && attacker != target) attacker.damageDealt += amount;
        if (target == local && events != null && amount > 3f) {
            events.onSpeak("أُصبت!");
        }
        if (target.health <= 0f) {
            target.health = 0f;
            target.alive = false;
            if (attacker != null && attacker != target) attacker.kills++;
            if (events != null) events.onPlayerKilled(target, attacker, cause);
            String line = (attacker == null ? cause : attacker.name) + " ◄ " + target.name;
            killFeed.add(0, line);
            if (killFeed.size() > 5) killFeed.remove(killFeed.size() - 1);
        }
    }

    private void pickupNearby(Player p) {
        for (Loot l : loot) {
            if (l.taken) continue;
            if (Math.hypot(p.x - l.x, p.z - l.z) > 1.35f) continue;
            boolean used = false;
            switch (l.type) {
                case LOOT_WEAPON:
                    p.weapon = l.weapon;
                    p.ammo[l.weapon] = Math.max(p.ammo[l.weapon], Weapons.MAG[l.weapon]);
                    p.reserve[l.weapon] += Weapons.MAG[l.weapon] * 2;
                    used = true;
                    break;
                case LOOT_AMMO: {
                    int w = l.weapon % Weapons.NAMES.length;
                    p.reserve[w] += Weapons.MAG[w] * 2;
                    used = true;
                    break;
                }
                case LOOT_MEDKIT:
                    p.medkits += 1;
                    used = true;
                    break;
                case LOOT_ARMOR:
                    p.armor = Math.min(Config.MAX_ARMOR, p.armor + 45f);
                    used = true;
                    break;
                case LOOT_HELMET:
                    p.helmet = Math.min(100f, p.helmet + 50f);
                    used = true;
                    break;
                case LOOT_GRENADE:
                    p.grenades += 1;
                    used = true;
                    break;
            }
            if (used) {
                l.taken = true;
                if (p == local && events != null) {
                    events.onSound("pickup");
                    String label = l.type == LOOT_WEAPON ? Weapons.name(l.weapon) : "عتاد";
                    events.onHudMessage("تم التقاط: " + label);
                }
            }
        }
    }

    public void useMedkit(Player p) {
        if (!p.alive || p.medkits <= 0 || p.health >= Config.MAX_HEALTH) return;
        p.medkits--;
        p.health = Math.min(Config.MAX_HEALTH, p.health + 55f);
        if (p == local && events != null) {
            events.onSound("heal");
            events.onSpeak("تم استخدام حقيبة الإسعاف");
        }
    }

    public void throwGrenade(Player p) {
        if (!p.alive || p.grenades <= 0) return;
        p.grenades--;
        Grenade g = new Grenade();
        g.x = p.x + p.forwardX() * 0.8f;
        g.y = p.eyeY();
        g.z = p.z + p.forwardZ() * 0.8f;
        g.vx = p.forwardX() * 16f;
        g.vy = 5.5f + (float) Math.sin(p.pitch) * 6f;
        g.vz = p.forwardZ() * 16f;
        g.owner = p;
        grenades.add(g);
        if (p == local && events != null) events.onSound("throw");
    }

    public void cycleWeapon(Player p) {
        for (int i = 1; i <= Weapons.NAMES.length; i++) {
            int w = (p.weapon + i) % Weapons.NAMES.length;
            if (p.reserve[w] > 0 || p.ammo[w] > 0) {
                p.weapon = w;
                p.reloadTimer = 0f;
                if (p == local && events != null) {
                    events.onSpeak(Weapons.name(w));
                }
                return;
            }
        }
    }
}
