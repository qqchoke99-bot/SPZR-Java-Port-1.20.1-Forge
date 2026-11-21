package com.qqchoke99.spzr.acoustics;

/**
 * Narrow adapter boundary between the reusable acoustic model and Minecraft.
 * Implementations must only be called on the client/game thread; never invoke these
 * methods from an audio callback.
 */
public interface AcousticWorld {
    boolean queriesAvailable();
    RayHit raycast(Vec3 from, Vec3 to, BlockPos ignoreBlock);
    MaterialAcoustics acousticsAt(BlockPos block);
    boolean sturdyFace(BlockPos block, Vec3 outwardNormal);

    record RayHit(boolean hit, Vec3 point, Vec3 normal, BlockPos block) {
        public static RayHit miss() {
            return new RayHit(false, new Vec3(0, 0, 0), new Vec3(0, 0, 0), new BlockPos(0, 0, 0));
        }
    }

    record MaterialAcoustics(float reflectivity, float absorption, boolean fluid) {
        public MaterialAcoustics {
            if (!Float.isFinite(reflectivity)) reflectivity = 0.5f;
            if (!Float.isFinite(absorption)) absorption = 1.0f;
            reflectivity = Math.max(0.0f, reflectivity);
            absorption = Math.max(0.0f, absorption);
        }
    }
}
