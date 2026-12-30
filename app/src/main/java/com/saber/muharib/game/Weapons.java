package com.saber.muharib.game;

public final class Weapons {
    public static final int RIFLE = 0;
    public static final int SMG = 1;
    public static final int SNIPER = 2;
    public static final int SHOTGUN = 3;
    public static final int PISTOL = 4;

    public static final String[] NAMES = {"بندقية ايان", "رشاش العاصفة", "قناص الصقر", "شوتجن الدمار", "مسدس الحارس"};
    public static final int[] DAMAGE = {26, 17, 88, 13, 22};
    public static final float[] RATE = {0.11f, 0.075f, 1.05f, 0.72f, 0.26f};
    public static final int[] MAG = {30, 40, 5, 8, 15};
    public static final float[] SPREAD = {0.016f, 0.026f, 0.003f, 0.065f, 0.018f};
    public static final float[] RANGE = {120f, 80f, 220f, 38f, 70f};
    public static final int[] PELLETS = {1, 1, 1, 7, 1};
    public static final float[] RELOAD = {1.7f, 1.5f, 2.4f, 2.2f, 1.1f};

    private Weapons() {}

    public static String name(int id) {
        return NAMES[clamp(id)];
    }

    private static int clamp(int id) {
        return id < 0 || id >= NAMES.length ? 0 : id;
    }
}
