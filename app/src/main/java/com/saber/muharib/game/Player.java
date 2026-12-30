package com.saber.muharib.game;

public class Player {
    public int id;
    public String name = "محارب";
    public float x, y, z;
    public float vy = 0f;
    public float yaw, pitch;
    public float health = Config.MAX_HEALTH;
    public float armor = 50f;
    public float helmet = 0f;
    public boolean alive = true;
    public boolean bot = false;
    public int kills = 0;
    public float damageDealt = 0f;
    public int weapon = Weapons.RIFLE;
    public int[] ammo = new int[]{30, 40, 5, 8, 15};
    public int[] reserve = new int[]{120, 160, 20, 32, 60};
    public int medkits = 2;
    public int grenades = 2;
    public float fireCooldown = 0f;
    public float reloadTimer = 0f;
    public float hurtFlash = 0f;
    public float bob = 0f;
    public float lastInputSeq = 0f;
    public boolean firing = false;
    public float botThink = 0f;
    public float botTargetX = 0f, botTargetZ = 0f;
    public int botTargetId = -1;
    public float respawnProtected = 0f;

    public Player(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public void reset(float x, float z) {
        this.x = x;
        this.y = 0f;
        this.z = z;
        this.health = Config.MAX_HEALTH;
        this.armor = 50f;
        this.helmet = 0f;
        this.alive = true;
        this.kills = 0;
        this.damageDealt = 0f;
        this.weapon = Weapons.RIFLE;
        this.ammo = new int[]{30, 40, 5, 8, 15};
        this.reserve = new int[]{120, 160, 20, 32, 60};
        this.medkits = 2;
        this.grenades = 2;
        this.fireCooldown = 0f;
        this.reloadTimer = 0f;
        this.hurtFlash = 0f;
    }

    public float eyeY() {
        return y + Config.EYE_HEIGHT;
    }

    public float forwardX() { return (float) Math.cos(yaw); }
    public float forwardZ() { return (float) Math.sin(yaw); }
}
