package com.qqchoke99.spzr.acoustics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OcclusionEvaluatorTest {
    private static final OcclusionMode ALL_MODES = new OcclusionMode(true, true, true, true);
    private static final AcousticSound SOUND = new AcousticSound(
            new Vec3(0.5, 0.5, 0.5), new Vec3(3.5, 0.5, 0.5), false,
            false, false, false, 1.0f, 32.0f);

    @Test
    void vanillaMaterialProfilesDistinguishGlassAndWool() {
        AcousticWorld.MaterialAcoustics glass = BlockAcoustics.forBlock("glass", false);
        AcousticWorld.MaterialAcoustics wool = BlockAcoustics.forBlock("white_wool", false);

        assertEquals(0.1f, glass.absorption());
        assertEquals(1.5f, wool.absorption());

        AcousticWorld.MaterialAcoustics water = BlockAcoustics.forBlock("water", true);
        AcousticWorld.MaterialAcoustics jukebox = BlockAcoustics.forBlock("jukebox", false);
        AcousticWorld.MaterialAcoustics door = BlockAcoustics.forBlock("oak_door", false);
        assertEquals(0.25f, water.absorption());
        assertEquals(0.0f, jukebox.absorption());
        assertEquals(1.0f, door.absorption());
    }

    @Test
    void clearPathIsExactUnityAndUnfiltered() {
        OcclusionResult result = OcclusionEvaluator.evaluate(new TestWorld(false, true),
                strictConfig(), SOUND, ALL_MODES);

        assertTrue(result.evaluated());
        assertEquals(0.0, result.occlusion(), 1.0e-9);
        assertEquals(1.0f, result.directGain());
        assertEquals(1.0f, result.directCutoff());
    }

    @Test
    void oneSolidWallAttenuatesAndMuffles() {
        OcclusionResult result = OcclusionEvaluator.evaluate(new TestWorld(true, true),
                strictConfig(), SOUND, ALL_MODES);

        assertEquals(1.0, result.occlusion(), 1.0e-6);
        assertTrue(result.directGain() < 0.02f, "one solid wall should strongly attenuate direct sound");
        assertTrue(result.lowpassCutoff() < 0.1f, "one wall should substantially lower the cutoff");
        assertTrue(result.rayCount() >= 1);
    }

    @Test
    void independentApertureRaysReduceOcclusionWhenAnOffsetPathFindsAOpening() {
        OcclusionConfig apertureConfig = new OcclusionConfig(true, false, false, 2.0f, 0.35f,
                0.75f, 0.25f, 0.9f, 20, 512.0, 4.0f);
        OcclusionResult result = OcclusionEvaluator.evaluate(new ApertureWorld(), apertureConfig,
                SOUND, ALL_MODES);

        assertTrue(result.occlusion() > 0.0);
        assertTrue(result.occlusion() < 1.0,
                "an offset ray through the modeled opening should reduce, but not erase, obstruction");
    }

    @Test
    void zeroAbsorptionStrengthDisablesAttenuationWithoutDisablingTracing() {
        OcclusionConfig noStrength = new OcclusionConfig(true, false, true, 0.0f, 0.35f,
                0.35f, 0.25f, 0.9f, 20, 512.0, 4.0f);
        OcclusionResult result = OcclusionEvaluator.evaluate(new TestWorld(true, true),
                noStrength, SOUND, ALL_MODES);

        assertTrue(result.evaluated());
        assertEquals(1.0, result.occlusion(), 1.0e-6);
        assertEquals(1.0f, result.directGain());
        assertEquals(1.0f, result.directCutoff());
    }

    @Test
    void unavailableWorldQueryFailsClosedInsteadOfClaimingClearSound() {
        OcclusionResult result = OcclusionEvaluator.evaluate(new TestWorld(false, false),
                strictConfig(), SOUND, ALL_MODES);

        assertTrue(result.evaluated());
        assertEquals(0.0f, result.directGain());
        assertEquals(0.0f, result.wallCutoff());
    }

    @Test
    void disablingOcclusionStillAppliesUnderwaterFilter() {
        OcclusionMode disabled = new OcclusionMode(false, false, false, false);
        AcousticSound underwater = new AcousticSound(SOUND.source(), SOUND.listener(), false,
                false, false, true, 1.0f, 32.0f);
        OcclusionResult result = OcclusionEvaluator.evaluate(new TestWorld(false, true),
                strictConfig(), underwater, disabled);

        assertTrue(result.evaluated());
        assertEquals(1.0f, result.directGain());
        assertEquals(0.1f, result.directCutoff(), 1.0e-6f);
        assertEquals(0, result.rayCount());
    }

    private static OcclusionConfig strictConfig() {
        return new OcclusionConfig(true, false, true, 2.0f, 0.35f,
                0.35f, 0.25f, 0.9f, 20, 512.0, 4.0f);
    }

    private static final class ApertureWorld implements AcousticWorld {
        @Override public boolean queriesAvailable() { return true; }

        @Override
        public RayHit raycast(Vec3 from, Vec3 to, BlockPos ignored) {
            double dx = to.x() - from.x();
            if (Math.abs(dx) < 1.0e-9) return RayHit.miss();
            double t = (1.0 - from.x()) / dx;
            if (t <= 0.0 || t >= 1.0) return RayHit.miss();
            double y = from.y() + (to.y() - from.y()) * t;
            if (y > 0.64) return RayHit.miss(); // opening in the upper portion of the wall
            return new RayHit(true, new Vec3(1.0, y, 0.5), new Vec3(-1.0, 0.0, 0.0),
                    new BlockPos(1, 0, 0));
        }

        @Override public MaterialAcoustics acousticsAt(BlockPos block) {
            return new MaterialAcoustics(0.5f, 1.0f, false);
        }
        @Override public boolean sturdyFace(BlockPos block, Vec3 normal) { return true; }
    }

    private static final class TestWorld implements AcousticWorld {
        private static final BlockPos WALL = new BlockPos(1, 0, 0);
        private final boolean hasWall;
        private final boolean available;

        private TestWorld(boolean hasWall, boolean available) {
            this.hasWall = hasWall;
            this.available = available;
        }

        @Override public boolean queriesAvailable() { return available; }

        @Override
        public RayHit raycast(Vec3 from, Vec3 to, BlockPos ignoreBlock) {
            if (hasWall && !WALL.equals(ignoreBlock) && from.x() < 1.0 && to.x() > 1.0) {
                return new RayHit(true, new Vec3(1.0, 0.5, 0.5),
                        new Vec3(-1.0, 0.0, 0.0), WALL);
            }
            return RayHit.miss();
        }

        @Override
        public MaterialAcoustics acousticsAt(BlockPos block) {
            return new MaterialAcoustics(0.5f, 1.0f, false);
        }

        @Override public boolean sturdyFace(BlockPos block, Vec3 normal) { return true; }
    }
}
