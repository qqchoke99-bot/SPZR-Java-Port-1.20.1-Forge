package com.qqchoke99.spzr.acoustics;

public record BlockPos(int x, int y, int z) {
    public static BlockPos containing(Vec3 position) {
        return new BlockPos(floor(position.x()), floor(position.y()), floor(position.z()));
    }

    private static int floor(double value) {
        int truncated = (int) value;
        return value < truncated ? truncated - 1 : truncated;
    }
}
