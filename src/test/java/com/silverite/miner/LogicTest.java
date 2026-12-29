package com.silverite.miner;

import com.silverite.miner.entity.CollisionBox;
import com.silverite.miner.entity.CollisionMath;
import com.silverite.miner.minigame.MinigameMath;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LogicTest {
    private static final CollisionBox STATION = new CollisionBox(3, 2, 2, 0, 0, 0);

    @Test
    void pointerBouncesBetweenEnds() {
        assertEquals(0.0, MinigameMath.position(0, 1.0, 48), 1e-9);
        assertEquals(1.0, MinigameMath.position(48, 1.0, 48), 1e-9);
        assertEquals(0.0, MinigameMath.position(96, 1.0, 48), 1e-9);
        assertEquals(1.0, MinigameMath.position(24, 2.0, 48), 1e-9);
        assertEquals(39, MinigameMath.slot(1.0));
    }

    @Test
    void targetSizeAndZone() {
        assertEquals(6, MinigameMath.zoneSlots(15));
        assertEquals(3, MinigameMath.zoneSlots(7));
        assertTrue(MinigameMath.inZone(10, 10, 3));
        assertTrue(MinigameMath.inZone(12, 10, 3));
        assertFalse(MinigameMath.inZone(13, 10, 3));
        assertEquals(5, MinigameMath.latencyTicks(900, 250));
        assertEquals(0, MinigameMath.latencyTicks(0, 250));
    }

    @Test
    void yawSnapsAndRotates() {
        assertEquals(0, CollisionMath.snapYaw(44));
        assertEquals(90, CollisionMath.snapYaw(46));
        assertEquals(270, CollisionMath.snapYaw(-90));
        // Yaw 0 = menghadap selatan: depan model (-Z lokal) harus menuju +Z dunia.
        assertArrayEquals(new double[]{0, 1}, CollisionMath.rotate(0, 0, -1), 1e-9);
    }

    @Test
    void stationCollisionMatchesGrid() {
        for (int yaw : new int[]{0, 90, 180, 270}) {
            double[] b = CollisionMath.bounds(yaw, List.of(STATION));
            double x = CollisionMath.snap(10.3, b[0], b[3]);
            double z = CollisionMath.snap(-4.7, b[2], b[5]);
            List<int[]> cells = CollisionMath.cells(x, 64, z, yaw, List.of(STATION), 0.5);
            assertEquals(12, cells.size(), "yaw " + yaw);
            long widthX = cells.stream().mapToInt(c -> c[0]).distinct().count();
            assertEquals(yaw % 180 == 0 ? 3 : 2, widthX, "yaw " + yaw);
        }
    }
}
