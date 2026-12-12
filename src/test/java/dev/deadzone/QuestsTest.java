package dev.deadzone;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class QuestsTest {
    @Test
    void questTargetsAreTripleTheContractRange() {
        for (Contracts.Type t : Quests.KINDS)
            for (int seed = 0; seed < 200; seed++) {
                int n = Quests.target(t, new Random(seed));
                assertTrue(n >= 3 * t.min && n <= 3 * t.max, t + " " + n);
            }
    }

    @Test
    void baseStructuresStayClearOfTheFixedStations() {
        // stall and board plazas are 5x5 around their cells
        for (int[] cell : new int[][]{BaseLayout.TRADER_CELL, BaseLayout.QUEST_CELL})
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    assertTrue(!BaseLayout.isFixed(cell[0] + dx, cell[1] + dz), (cell[0] + dx) + "," + (cell[1] + dz));
    }
}
