package com.qqchoke99.spzr.acoustics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoomGeometryEstimatorTest {
    @Test
    void diffuseChordBatchesAreBoundedAndProduceSabineEstimate() {
        FakeWorld world = new FakeWorld(true);
        RoomGeometryEstimator estimator = new RoomGeometryEstimator();

        estimator.sample(world, new Vec3(0.5, 0.5, 0.5), 3, 4);

        assertEquals(12, world.raycasts);
        assertTrue(estimator.hasEstimate());
        assertTrue(estimator.meanFreePath() >= 4.9 && estimator.meanFreePath() <= 5.1);
        assertTrue(Double.isFinite(estimator.rt60Seconds()));
        assertTrue(estimator.rt60Seconds() > 0.0);
    }

    @Test
    void unavailableWorldLeavesTheEstimateEmpty() {
        RoomGeometryEstimator estimator = new RoomGeometryEstimator();
        estimator.sample(new FakeWorld(false), new Vec3(0.5, 0.5, 0.5), 8, 4);
        assertFalse(estimator.hasEstimate());
        assertTrue(Double.isNaN(estimator.rt60Seconds()));
    }

    private static final class FakeWorld implements AcousticWorld {
        private final boolean available;
        private int raycasts;

        private FakeWorld(boolean available) { this.available = available; }
        @Override public boolean queriesAvailable() { return available; }

        @Override public RayHit raycast(Vec3 from, Vec3 to, BlockPos ignored) {
            raycasts++;
            Vec3 direction = to.subtract(from).normalized();
            Vec3 point = from.add(direction.scale(5.0));
            return new RayHit(true, point, direction.scale(-1.0), new BlockPos(10, 10, 10));
        }

        @Override public MaterialAcoustics acousticsAt(BlockPos block) {
            return new MaterialAcoustics(1.5f, 1.0f, false);
        }

        @Override public boolean sturdyFace(BlockPos block, Vec3 normal) { return true; }
    }
}
