package com.qqchoke99.spzr.client;

import com.qqchoke99.spzr.acoustics.AcousticWorld;
import com.qqchoke99.spzr.acoustics.BlockAcoustics;
import com.qqchoke99.spzr.acoustics.BlockPos;
import com.qqchoke99.spzr.acoustics.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Client-thread-only adapter for Minecraft 1.20.1 block raycasts and material lookup. */
public final class MinecraftAcousticWorld implements AcousticWorld {
    public static final MinecraftAcousticWorld INSTANCE = new MinecraftAcousticWorld();

    private MinecraftAcousticWorld() {}

    @Override
    public boolean queriesAvailable() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && minecraft.player != null && minecraft.level.isClientSide;
    }

    @Override
    public RayHit raycast(Vec3 from, Vec3 to, BlockPos ignoreBlock) {
        ClientLevel level = currentLevel();
        if (level == null || from == null || to == null || !from.isFinite() || !to.isFinite()) {
            return RayHit.miss();
        }

        net.minecraft.world.phys.Vec3 start = new net.minecraft.world.phys.Vec3(from.x(), from.y(), from.z());
        net.minecraft.world.phys.Vec3 end = new net.minecraft.world.phys.Vec3(to.x(), to.y(), to.z());
        net.minecraft.world.phys.Vec3 rayStep = end.subtract(start).normalize().scale(1.0e-4);
        for (int attempt = 0; attempt < 8; attempt++) {
            BlockHitResult hit = level.clip(new ClipContext(start, end,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
            if (hit.getType() != HitResult.Type.BLOCK) return RayHit.miss();

            net.minecraft.core.BlockPos hitPos = hit.getBlockPos();
            if (ignoreBlock == null || hitPos.getX() != ignoreBlock.x()
                    || hitPos.getY() != ignoreBlock.y() || hitPos.getZ() != ignoreBlock.z()) {
                Direction face = hit.getDirection();
                net.minecraft.world.phys.Vec3 point = hit.getLocation();
                return new RayHit(true, new Vec3(point.x, point.y, point.z),
                        new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()),
                        new BlockPos(hitPos.getX(), hitPos.getY(), hitPos.getZ()));
            }
            // Skip the ray's previous block without losing any later wall hits.
            start = hit.getLocation().add(rayStep);
        }
        return RayHit.miss();
    }

    @Override
    public MaterialAcoustics acousticsAt(BlockPos position) {
        ClientLevel level = currentLevel();
        if (level == null || position == null) {
            return new MaterialAcoustics(0.5f, 1.0f, false);
        }
        net.minecraft.core.BlockPos minecraftPos = new net.minecraft.core.BlockPos(
                position.x(), position.y(), position.z());
        BlockState state = level.getBlockState(minecraftPos);
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return BlockAcoustics.forBlock(path, !state.getFluidState().isEmpty());
    }

    @Override
    public boolean sturdyFace(BlockPos position, Vec3 outwardNormal) {
        ClientLevel level = currentLevel();
        if (level == null || position == null || outwardNormal == null) return false;
        Direction direction = directionFor(outwardNormal);
        if (direction == null) return false;
        net.minecraft.core.BlockPos minecraftPos = new net.minecraft.core.BlockPos(
                position.x(), position.y(), position.z());
        return level.getBlockState(minecraftPos).isFaceSturdy(level, minecraftPos, direction);
    }

    private static Direction directionFor(Vec3 normal) {
        if (Math.abs(normal.x()) > 0.5) return normal.x() > 0 ? Direction.EAST : Direction.WEST;
        if (Math.abs(normal.y()) > 0.5) return normal.y() > 0 ? Direction.UP : Direction.DOWN;
        if (Math.abs(normal.z()) > 0.5) return normal.z() > 0 ? Direction.SOUTH : Direction.NORTH;
        return null;
    }

    private static ClientLevel currentLevel() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && minecraft.level.isClientSide ? minecraft.level : null;
    }
}
