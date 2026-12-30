package com.saber.muharib.engine;

public final class Mat4 {
    public static float[] perspective(float fovyDeg, float aspect, float near, float far) {
        float f = 1f / (float) Math.tan(Math.toRadians(fovyDeg) / 2f);
        float nf = 1f / (near - far);
        float[] m = new float[16];
        m[0] = f / aspect;
        m[5] = f;
        m[10] = (far + near) * nf;
        m[11] = -1f;
        m[14] = 2f * far * near * nf;
        return m;
    }

    public static float[] view(float eyeX, float eyeY, float eyeZ, float yaw, float pitch) {
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float fx = cy * cp, fy = sp, fz = sy * cp;
        float rx = -sy, ry = 0f, rz = cy;
        float ux = -cy * sp, uy = cp, uz = -sy * sp;
        float[] m = new float[16];
        m[0] = rx; m[1] = ux; m[2] = -fx; m[3] = 0f;
        m[4] = ry; m[5] = uy; m[6] = -fy; m[7] = 0f;
        m[8] = rz; m[9] = uz; m[10] = -fz; m[11] = 0f;
        m[12] = -(rx * eyeX + ry * eyeY + rz * eyeZ);
        m[13] = -(ux * eyeX + uy * eyeY + uz * eyeZ);
        m[14] = fx * eyeX + fy * eyeY + fz * eyeZ;
        m[15] = 1f;
        return m;
    }

    public static float[] multiply(float[] a, float[] b) {
        float[] out = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += a[k * 4 + row] * b[col * 4 + k];
                }
                out[col * 4 + row] = sum;
            }
        }
        return out;
    }
}
