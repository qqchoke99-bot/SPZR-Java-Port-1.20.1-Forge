package com.qqchoke99.spzr.acoustics;

/**
 * Experimental diffuse-chord room estimator. The arithmetic mean chord length estimates
 * 4V/S, allowing a Sabine RT60 estimate that is less sensitive to the listener standing
 * beside a nearby wall than a first-hit distance estimate. Call only from the client thread.
 */
public final class RoomGeometryEstimator {
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
    private static final double MIN_SEGMENT = 0.05;

    private double chordSum;
    private double absorptionSum;
    private int chordCount;
    private int randomState = 0x9E3779B9;
    private int nextRay;

    public void reset() {
        chordSum = 0.0;
        absorptionSum = 0.0;
        chordCount = 0;
        randomState = 0x9E3779B9;
        nextRay = 0;
    }

    /** Adds a bounded batch of diffuse paths. Work is bounded by rays * bounces ray queries. */
    public void sample(AcousticWorld world, Vec3 listener, int rays, int bounces) {
        if (world == null || listener == null || !listener.isFinite()
                || !world.queriesAvailable() || rays <= 0 || bounces <= 0) return;
        BlockPos listenerBlock = BlockPos.containing(listener);
        int rayCount = Math.min(rays, 64);
        int bounceCount = Math.min(bounces, 16);
        for (int r = 0; r < rayCount; r++) {
            Vec3 origin = listener;
            Vec3 direction = sphereDirection(nextRay++, 64);
            for (int bounce = 0; bounce < bounceCount; bounce++) {
                double range = bounce == 0 ? 96.0 : 48.0;
                AcousticWorld.RayHit hit = world.raycast(origin, origin.add(direction.scale(range)),
                        bounce == 0 ? listenerBlock : null);
                if (hit == null || !hit.hit() || hit.point() == null || !hit.point().isFinite()) break;
                double segment = hit.point().subtract(origin).length();
                if (!Double.isFinite(segment) || segment < MIN_SEGMENT) break;
                chordSum += segment;
                AcousticWorld.MaterialAcoustics material = world.acousticsAt(hit.block());
                float reflectivity = material == null ? 0.5f : material.reflectivity();
                double alpha = Math.max(0.02, Math.min(0.90, 0.80 * Math.exp(-1.90 * reflectivity)));
                absorptionSum += alpha;
                chordCount++;

                Vec3 normal = hit.normal();
                if (normal == null || !normal.isFinite() || normal.lengthSquared() < 1.0e-12) break;
                direction = scatter(normal.normalized());
                origin = hit.point().add(normal.normalized().scale(0.02));
            }
        }
        // Bound memory and avoid old regions dominating indefinitely.
        if (chordCount > 4096) {
            chordSum *= 0.5;
            absorptionSum *= 0.5;
            chordCount /= 2;
        }
    }

    public boolean hasEstimate() { return chordCount > 0; }

    public double meanFreePath() {
        return chordCount == 0 ? 0.0 : chordSum / chordCount;
    }

    /** Returns an RT60 estimate in seconds, or NaN until a wall chord has been measured. */
    public double rt60Seconds() {
        if (chordCount == 0) return Double.NaN;
        double mfp = meanFreePath();
        double alpha = absorptionSum / chordCount;
        double result = 0.161 * (mfp * 0.25) / Math.max(0.02, Math.min(alpha, 0.98));
        return Double.isFinite(result) ? Math.max(0.05, Math.min(result, 20.0)) : Double.NaN;
    }

    private Vec3 scatter(Vec3 normal) {
        double u = randomUnit();
        double v = randomUnit();
        double theta = 2.0 * Math.PI * u;
        double radius = Math.sqrt(v);
        double x = radius * Math.cos(theta);
        double y = radius * Math.sin(theta);
        double z = Math.sqrt(Math.max(0.0, 1.0 - v));
        Vec3 up = Math.abs(normal.y()) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 tangent = new Vec3(normal.y() * up.z() - normal.z() * up.y(),
                normal.z() * up.x() - normal.x() * up.z(),
                normal.x() * up.y() - normal.y() * up.x()).normalized();
        if (tangent.lengthSquared() < 1.0e-12) return normal;
        Vec3 bitangent = new Vec3(tangent.y() * normal.z() - tangent.z() * normal.y(),
                tangent.z() * normal.x() - tangent.x() * normal.z(),
                tangent.x() * normal.y() - tangent.y() * normal.x());
        return tangent.scale(x).add(bitangent.scale(y)).add(normal.scale(z)).normalized();
    }

    private double randomUnit() {
        int x = randomState;
        x ^= x << 13;
        x ^= x >>> 17;
        x ^= x << 5;
        randomState = x;
        return (x >>> 8) / 16777216.0;
    }

    private static Vec3 sphereDirection(int index, int count) {
        double y = 1.0 - 2.0 * (index + 0.5) / count;
        double radius = Math.sqrt(Math.max(0.0, 1.0 - y * y));
        double theta = GOLDEN_ANGLE * index;
        return new Vec3(radius * Math.cos(theta), y, radius * Math.sin(theta));
    }
}
