package dev.util;

import net.minecraft.util.math.Vec3d;

/** State shared between the client and the camera mixins. */
public class Cam {
    public static boolean freecam, freelook;
    public static float yaw, pitch;
    public static Vec3d pos = Vec3d.ZERO, lastPos = Vec3d.ZERO;

    public static boolean active() {
        return freecam || freelook;
    }
}
