package dev.neonart.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.neonart.sign.rules.SignCells;
import dev.neonart.sign.rules.SignCells.Cell;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** How a sign lies, and where its cells and points are in the world for each way. */
class SignSpaceTest {
    private static final BlockPos ANCHOR = new BlockPos(-37, 64, 1021);

    /** Every way a sign lies: each of the four facings on each plane. */
    static List<Lie> lies() {
        List<Lie> lies = new ArrayList<>();
        for (Plane plane : Plane.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                lies.add(new Lie(facing, plane));
            }
        }
        return lies;
    }

    @Test
    void anUprightSignsUpIsTheSkysAndItsFrontFacesItsWay() {
        Lie lie = Lie.upright(Direction.SOUTH);
        assertEquals(List.of(Direction.EAST, Direction.UP, Direction.SOUTH), List.of(lie.right(), lie.up(), lie.out()));
    }

    @Test
    void aSignOnAFloorFacesTheSkyItsTopAwayFromItsReader() {
        Lie lie = new Lie(Direction.SOUTH, Plane.FLOOR);
        assertEquals(List.of(Direction.EAST, Direction.NORTH, Direction.UP), List.of(lie.right(), lie.up(), lie.out()));
    }

    @Test
    void aSignUnderACeilingFacesTheGroundItsTopTowardItsReader() {
        Lie lie = new Lie(Direction.SOUTH, Plane.CEILING);
        assertEquals(List.of(Direction.EAST, Direction.SOUTH, Direction.DOWN),
            List.of(lie.right(), lie.up(), lie.out()));
    }

    /** Its right, up and out are each a different axis, turning as x, y and z do, so no way it lies mirrors it. */
    @Test
    void everyWayASignLiesKeepsItsRightUpAndOutUnmirrored() {
        for (Lie lie : lies()) {
            Direction right = lie.right();
            Direction up = lie.up();
            List<Integer> crossed = List.of(right.getStepY() * up.getStepZ() - right.getStepZ() * up.getStepY(),
                right.getStepZ() * up.getStepX() - right.getStepX() * up.getStepZ(),
                right.getStepX() * up.getStepY() - right.getStepY() * up.getStepX());
            Direction out = lie.out();
            assertEquals(List.of(out.getStepX(), out.getStepY(), out.getStepZ()), crossed, lie + ": right x up");
        }
    }

    @Test
    void eachCellFindsItsAnchorBackHoweverTheSignLies() {
        for (Lie lie : lies()) {
            HashSet<BlockPos> taken = new HashSet<>();
            for (Cell cell : SignCells.cells(3, 2)) {
                BlockPos at = SignSpace.cellPos(ANCHOR, lie, cell);
                taken.add(at);
                assertEquals(ANCHOR, SignSpace.anchorOf(at, lie, cell), lie + " " + cell);
            }
            assertEquals(6, taken.size(), lie + ": cells apart");
        }
    }

    /** A point of a cell's space lies in that cell's block, for every way the sign lies. */
    @Test
    void aPointOfACellLiesInItsBlock() {
        for (Lie lie : lies()) {
            Vec3 point = SignSpace.inWorld(ANCHOR, lie, 2.25, 1.75, 0.1);
            assertEquals(SignSpace.cellPos(ANCHOR, lie, new Cell(2, 1)), BlockPos.containing(point), lie.toString());
        }
    }
}
