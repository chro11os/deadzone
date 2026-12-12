package dev.deadzone;

import java.util.ArrayList;
import java.util.List;

/** Where things go on the base deck. Cells are (dx, dz) from the deck centre. No Minecraft classes, so it can be unit tested. */
final class BaseLayout {
    /** Half-width of the deck per tier: 33x33, 49x49, 65x65, 97x97. */
    private static final int[] HALF = {16, 24, 32, 48};

    static int half(int tier) { return HALF[Math.max(0, Math.min(HALF.length - 1, tier))]; }

    /** The cells added when the deck grows from one half-width to the next: only the new outer ring. */
    static List<int[]> ringCells(int fromHalf, int toHalf) {
        List<int[]> out = new ArrayList<>();
        for (int dx = -toHalf; dx <= toHalf; dx++)
            for (int dz = -toHalf; dz <= toHalf; dz++)
                if (Math.max(Math.abs(dx), Math.abs(dz)) > fromHalf) out.add(new int[]{dx, dz});
        return out;
    }

    /** The invisible barrier ring, one block outside the deck. */
    static List<int[]> fenceCells(int half) {
        int r = half + 1;
        List<int[]> out = new ArrayList<>();
        for (int i = -r; i <= r; i++) {
            out.add(new int[]{i, -r});
            out.add(new int[]{i, r});
            if (Math.abs(i) != r) { out.add(new int[]{-r, i}); out.add(new int[]{r, i}); }
        }
        return out;
    }

    // ---- Worker stations and buildings ----

    /** Worker stations in the order they fill. Any prefix of this list fits inside the deck of the tier that unlocks it. */
    private static final int[][] SLOTS = {
            {11, -6}, {11, 0}, {11, 6}, {-11, -6}, {-11, 0}, {-11, 6},   // 6: tier 1
            {11, -12}, {11, 12}, {-11, -12}, {-11, 12},                  // 10: tier 2
            {18, -8}, {18, 0}, {18, 8}, {-18, -8}, {-18, 0}, {-18, 8},   // 16: tier 3
            {-6, -18}, {6, -18}, {-6, 18}, {6, 18},                      // +4 for the barracks
    };
    private static final int[] DECK_SLOTS = {3, 6, 10, 16};

    static List<int[]> slotCells(int tier, boolean barracks) {
        int deck = DECK_SLOTS[Math.max(0, Math.min(3, tier))];
        List<int[]> out = new ArrayList<>(List.of(SLOTS).subList(0, deck));
        // The barracks' four extra stations are the last four cells, not the next four in line.
        if (barracks) out.addAll(List.of(SLOTS).subList(SLOTS.length - 4, SLOTS.length));
        return out;
    }

    /** Where the trader's stall and the quest board stand (centres of their 5x5 plazas). */
    static final int[] TRADER_CELL = {-7, 7}, QUEST_CELL = {7, 7};

    static final List<String> BUILDING_IDS = List.of("barracks", "workshop", "watchtower", "infirmary", "armory", "trophy", "command");
    private static final int[][] BUILDING_CELLS = {{-12, -20}, {-6, -20}, {0, -20}, {6, -20}, {12, -20}, {-12, 20}, {0, 20}};
    private static final int[] BUILDING_TIERS = {1, 1, 1, 2, 2, 2, 3};

    static int[] buildingCell(String id) { return BUILDING_CELLS[BUILDING_IDS.indexOf(id)]; }
    static int buildingTier(String id) { return BUILDING_TIERS[BUILDING_IDS.indexOf(id)]; }

    /** True if (dx, dz) is on something the base already has: the bed, chests, shop, beacon, anvil, roulette, storage wall and terminals. */
    static boolean isFixed(int dx, int dz) {
        int[][] stations = {{-3, -2}, {-3, -3}, {-1, -4}, {1, -4}, {3, -4}, {3, -2}, {0, 3}, {5, -4}, {5, -2}, {7, -2}};
        for (int[] s : stations) if (s[0] == dx && s[1] == dz) return true;
        return Math.abs(dx) <= 8 && dz >= -14 && dz <= -12; // the storage wall, its trim and the two terminals in front
    }

    private BaseLayout() {}
}
