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
        net.minecraft.world.phys.Vec3 direction = end.subtract(start).normalize();
        if (direction.lengthSqr() < 1.0e-12) return RayHit.miss();
        // ClipContext correctly tests actual VoxelShapes (slabs, panes, stairs, etc.). If
        // the first collision is the explicitly ignored endpoint cell, advance to the far
        // face of that whole cell; nudging by 1e-4 can leave the start inside its shape and
        // repeatedly return the same hit until the old eight-attempt guard gives up.
        for (int attempt = 0; attempt < 4; attempt++) {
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
            net.minecraft.world.phys.Vec3 point = hit.getLocation();
            double exitDistance = distanceToBlockExit(point, direction, hitPos);
            if (!Double.isFinite(exitDistance)) return RayHit.miss();
            double progress = Math.max(exitDistance, 1.0e-5) + 1.0e-4;
            net.minecraft.world.phys.Vec3 next = point.add(direction.scale(progress));
            if (next.distanceToSqr(start) <= 1.0e-12 || next.distanceToSqr(end) >= start.distanceToSqr(end)) {
                return RayHit.miss();
            }
            start = next;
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
        BlockState state = level.getBlockState(minecraftPos);
        // A closed door/trapdoor has a thin but acoustically sealed collision panel.
        // Minecraft correctly raycasts its VoxelShape, while isFaceSturdy() reports false;
        // treating that as a partial/non-full block would leak sound through the panel.
        if (state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                && !state.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) return true;
        if (state.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock
                && !state.getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN)) return true;
        return state.isFaceSturdy(level, minecraftPos, direction);
    }

    private static double distanceToBlockExit(net.minecraft.world.phys.Vec3 point,
                                              net.minecraft.world.phys.Vec3 direction,
                                              net.minecraft.core.BlockPos block) {
        double exit = Double.POSITIVE_INFINITY;
        if (direction.x > 1.0e-12) exit = Math.min(exit, (block.getX() + 1.0 - point.x) / direction.x);
        else if (direction.x < -1.0e-12) exit = Math.min(exit, (block.getX() - point.x) / direction.x);
        if (direction.y > 1.0e-12) exit = Math.min(exit, (block.getY() + 1.0 - point.y) / direction.y);
        else if (direction.y < -1.0e-12) exit = Math.min(exit, (block.getY() - point.y) / direction.y);
        if (direction.z > 1.0e-12) exit = Math.min(exit, (block.getZ() + 1.0 - point.z) / direction.z);
        else if (direction.z < -1.0e-12) exit = Math.min(exit, (block.getZ() - point.z) / direction.z);
        return exit >= 0.0 && Double.isFinite(exit) ? exit : Double.NaN;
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
