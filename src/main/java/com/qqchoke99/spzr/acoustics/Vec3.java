package com.qqchoke99.spzr.acoustics;

/** Small immutable vector used by the platform-independent acoustics model. */
public record Vec3(double x, double y, double z) {
    public Vec3 add(Vec3 other) { return new Vec3(x + other.x, y + other.y, z + other.z); }
    public Vec3 subtract(Vec3 other) { return new Vec3(x - other.x, y - other.y, z - other.z); }
    public Vec3 scale(double amount) { return new Vec3(x * amount, y * amount, z * amount); }
    public double dot(Vec3 other) { return x * other.x + y * other.y + z * other.z; }
    public double lengthSquared() { return dot(this); }
    public double length() { return Math.sqrt(lengthSquared()); }
    public Vec3 normalized() {
        double length = length();
        return length > 1.0e-12 ? scale(1.0 / length) : new Vec3(0, 0, 0);
    }
    public boolean isFinite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
}
