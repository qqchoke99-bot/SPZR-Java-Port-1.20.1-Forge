package com.qqchoke99.spzr.acoustics;

import java.util.Set;

/** Vanilla block-id profiles adapted from the material tables in the supplied SPZR source. */
public final class BlockAcoustics {
    private static final Set<String> ZERO_ABSORPTION = Set.of(
            "vine", "weeping_vines", "twisting_vines", "sweet_berry_bush", "spore_blossom",
            "small_dripleaf", "big_dripleaf", "hanging_roots", "glow_lichen",
            "scaffolding", "lily_pad", "cobweb", "torch", "soul_torch", "redstone_torch",
            "ladder", "chain", "pointed_dripstone", "short_grass", "tall_grass", "fern",
            "large_fern", "dead_bush", "wheat", "carrots", "potatoes", "beetroots",
            "nether_wart", "sugar_cane", "bamboo_sapling", "bamboo", "cocoa", "flowering_azalea_leaves"
    );

    private BlockAcoustics() {}

    public static AcousticWorld.MaterialAcoustics forBlock(String path, boolean fluid) {
        if (fluid) return new AcousticWorld.MaterialAcoustics(0.5f, 0.0f, true);
        if (path == null || path.isBlank()) return new AcousticWorld.MaterialAcoustics(0.5f, 1.0f, false);

        if (ZERO_ABSORPTION.contains(path)) {
            return new AcousticWorld.MaterialAcoustics(0.5f, 0.0f, false);
        }
        if (path.endsWith("_wool") || path.equals("wool")) {
            return new AcousticWorld.MaterialAcoustics(0.10f, 1.5f, false);
        }
        if (path.equals("glass") || path.equals("glass_pane") || path.endsWith("_glass")) {
            return new AcousticWorld.MaterialAcoustics(0.75f, 0.1f, false);
        }
        if (path.equals("snow") || path.equals("snow_block")) {
            return new AcousticWorld.MaterialAcoustics(0.15f, 0.1f, false);
        }
        if (path.equals("powder_snow")) {
            return new AcousticWorld.MaterialAcoustics(0.5f, 0.1f, false);
        }
        if (path.equals("honey_block")) {
            return new AcousticWorld.MaterialAcoustics(0.1f, 0.5f, false);
        }
        if (path.equals("moss_block") || path.equals("moss_carpet")) {
            return new AcousticWorld.MaterialAcoustics(0.1f, 0.75f, false);
        }
        if (path.equals("sand") || path.equals("red_sand") || path.equals("soul_sand")
                || path.equals("soul_soil") || path.contains("coral_block")) {
            return new AcousticWorld.MaterialAcoustics(0.2f, 1.0f, false);
        }
        if (path.equals("gravel")) {
            return new AcousticWorld.MaterialAcoustics(0.3f, 1.0f, false);
        }
        if (path.contains("copper") || path.equals("chain")) {
            return new AcousticWorld.MaterialAcoustics(1.25f, path.equals("chain") ? 0.0f : 1.0f, false);
        }
        if (path.contains("wood") || path.contains("planks") || path.contains("log")
                || path.contains("stem") || path.contains("hyphae")) {
            return new AcousticWorld.MaterialAcoustics(0.4f, 1.0f, false);
        }
        if (path.contains("stone") || path.contains("deepslate") || path.contains("basalt")
                || path.contains("calcite") || path.contains("tuff") || path.contains("brick")
                || path.contains("terracotta") || path.contains("concrete") || path.contains("ore")) {
            return new AcousticWorld.MaterialAcoustics(1.5f, 1.0f, false);
        }
        return new AcousticWorld.MaterialAcoustics(0.5f, 1.0f, false);
    }
}
