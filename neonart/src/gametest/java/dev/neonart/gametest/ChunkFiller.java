package dev.neonart.gametest;

import dev.neonart.design.rules.Design;
import dev.neonart.design.rules.Effect;
import dev.neonart.design.rules.Limits;
import dev.neonart.design.rules.Point;
import dev.neonart.design.rules.Thickness;
import dev.neonart.design.rules.Timing;
import dev.neonart.design.rules.Tube;
import dev.neonart.sign.Lie;
import dev.neonart.sign.SignBlockEntity;
import dev.neonart.sign.Signs;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Anchors carrying a design filling a sign's chunk toward its design budget (F03), above the site, for the tests of
 * that budget, and taken away again; and the design as large as designs get that they carry.
 */
final class ChunkFiller {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private ChunkFiller() {
    }

    /**
     * A 1×1 design as large as designs get: 64 closed bold tubes of 16 points, every point far out on its grid, so its
     * bytes are close to the most a design takes.
     */
    static Design largeOneByOne() {
        List<Tube> tubes = new ArrayList<>();
        for (int tube = 0; tube < Limits.MAX_TUBES; tube++) {
            List<Point> points = new ArrayList<>();
            for (int i = 0; i < Limits.MAX_POINTS / Limits.MAX_TUBES; i++) {
                points.add(Point.sharp(15 - i % 2, 15 - i / 2));
            }
            tubes.add(new Tube(points, true, 0xFFFFFF - tube, Thickness.BOLD, Effect.STEADY, Timing.NONE));
        }
        return Design.blank(1, 1).withTubes(tubes);
    }

    /**
     * Puts as many 1×1 anchors carrying a design as asked in the chunk of a block, from 20 blocks above it up, adding
     * each to a list as it goes, so a test can take away what was put even where filling stopped halfway.
     */
    static void fill(ServerLevel level, BlockPos in, Design design, int count, List<BlockPos> filled) {
        int chunkX = SectionPos.blockToSectionCoord(in.getX()) * 16;
        int chunkZ = SectionPos.blockToSectionCoord(in.getZ()) * 16;
        for (int i = 0; i < count; i++) {
            BlockPos at = new BlockPos(chunkX + i % 16, in.getY() + 20 + i / 16 * 2, chunkZ + i / 16 % 16);
            level.setBlock(at, Signs.block().cell(Lie.upright(Direction.NORTH), new Cell(0, 0), 1, 1, false, true,
                false), FLAGS);
            ((SignBlockEntity) level.getBlockEntity(at)).setDesign(design);
            filled.add(at);
        }
    }

    /** Takes anchors away. */
    static void clear(ServerLevel level, List<BlockPos> anchors) {
        anchors.forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), FLAGS));
    }
}
