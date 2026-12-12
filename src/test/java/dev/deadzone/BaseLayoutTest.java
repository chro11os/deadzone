package dev.deadzone;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BaseLayoutTest {
    private static int ring(int[] c) { return Math.max(Math.abs(c[0]), Math.abs(c[1])); }

    @Test
    void halfPerTier() {
        assertEquals(16, BaseLayout.half(0));
        assertEquals(24, BaseLayout.half(1));
        assertEquals(32, BaseLayout.half(2));
        assertEquals(48, BaseLayout.half(3));
        assertEquals(48, BaseLayout.half(9)); // past the top stays at the top
        assertEquals(16, BaseLayout.half(-1));
    }

    @Test
    void ringCellsAreOnlyTheNewRing() {
        List<int[]> cells = BaseLayout.ringCells(16, 24);
        assertEquals(49 * 49 - 33 * 33, cells.size());
        assertTrue(cells.stream().allMatch(c -> ring(c) > 16 && ring(c) <= 24));
        assertEquals(cells.size(), new HashSet<>(cells.stream().map(c -> c[0] + "," + c[1]).toList()).size()); // no duplicates
    }

    @Test
    void fenceSitsOneOutsideTheDeck() {
        List<int[]> cells = BaseLayout.fenceCells(24);
        assertEquals(51 * 51 - 49 * 49, cells.size());
        assertTrue(cells.stream().allMatch(c -> ring(c) == 25));
    }

    private static String key(int[] c) { return c[0] + "," + c[1]; }

    @Test
    void workerSlotsPerTier() {
        assertEquals(3, BaseLayout.slotCells(0, false).size());
        assertEquals(6, BaseLayout.slotCells(1, false).size());
        assertEquals(10, BaseLayout.slotCells(1, true).size());
        assertEquals(16, BaseLayout.slotCells(3, false).size());
        assertEquals(20, BaseLayout.slotCells(3, true).size());
    }

    @Test
    void slotsAndBuildingsStayInsideTheDeck() {
        for (int tier = 0; tier <= 3; tier++)
            for (boolean barracks : new boolean[]{false, true}) {
                if (tier == 0 && barracks) continue; // barracks needs tier 1
                for (int[] c : BaseLayout.slotCells(tier, barracks))
                    assertTrue(Math.max(Math.abs(c[0]), Math.abs(c[1])) < BaseLayout.half(tier), "slot " + key(c) + " tier " + tier);
            }
        for (String id : BaseLayout.BUILDING_IDS) {
            int[] c = BaseLayout.buildingCell(id);
            assertTrue(Math.max(Math.abs(c[0]), Math.abs(c[1])) < BaseLayout.half(BaseLayout.buildingTier(id)), id);
        }
    }

    @Test
    void nothingOverlapsEachOtherOrTheFixedStations() {
        var seen = new HashSet<String>();
        for (int[] c : BaseLayout.slotCells(3, true)) assertTrue(seen.add(key(c)), "slot " + key(c));
        for (String id : BaseLayout.BUILDING_IDS) assertTrue(seen.add(key(BaseLayout.buildingCell(id))), id);
        for (String k : seen) {
            int x = Integer.parseInt(k.split(",")[0]), z = Integer.parseInt(k.split(",")[1]);
            assertFalse(BaseLayout.isFixed(x, z), "on a fixed station: " + k);
        }
    }
}
