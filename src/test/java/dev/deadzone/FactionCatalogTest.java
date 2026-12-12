package dev.deadzone;

import dev.deadzone.FactionCatalog.*;
import dev.deadzone.Faction.Worker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FactionCatalogTest {
    private static final List<ShopItem> AMMO = List.of(
            new ShopItem("tacz:ammo", "{AmmoId:\"tacz:9mm\"}", 30, 15),
            new ShopItem("tacz:ammo", "{AmmoId:\"tacz:556x45\"}", 30, 25),
            new ShopItem("tacz:ammo", "{AmmoId:\"tacz:762x51\"}", 30, 60));
    private static final List<ShopItem> MATS = List.of(
            new ShopItem("minecraft:diamond", "", 1, 120), new ShopItem("minecraft:gold_ingot", "", 2, 30),
            new ShopItem("minecraft:blaze_rod", "", 1, 60), new ShopItem("minecraft:oak_log", "", 8, 15));

    private static Worker worker(String id, String job, int rank, int level, int loyalty) {
        return new Worker(id, id, "VXN", job, rank, level, loyalty, FactionCatalog.wageFor(rank, level), "", "", 0, false);
    }

    @Test
    void poolIsStableWithinAWeekAndChangesAcrossWeeks() {
        assertEquals(FactionCatalog.pool(100), FactionCatalog.pool(100));
        assertEquals(12, FactionCatalog.pool(100).size());
        assertNotEquals(FactionCatalog.pool(100), FactionCatalog.pool(101));
    }

    @Test
    void wageAlwaysExceedsTheShopValueOfTheOutput() {
        for (String job : List.of("ammo", "quartermaster"))
            for (boolean workshop : new boolean[]{false, true})
                for (int rank = 1; rank <= 19; rank++)
                    for (int level = 1; level <= 6; level++) {
                        Output o = FactionCatalog.outputFor(job, rank, level, AMMO, MATS, "seed", workshop);
                        var list = job.equals("ammo") ? AMMO : MATS;
                        var e = list.stream().filter(x -> x.item().equals(o.item()) && x.nbt().equals(o.nbt())).findFirst();
                        double value = e.map(x -> o.count() / (double) x.count() * x.price()).orElse(0.0);
                        assertTrue(value <= FactionCatalog.wageFor(rank, level) * (workshop ? 0.75 : 0.6) + 1e-9, job + " " + rank + " " + level);
                    }
    }

    @Test
    void workshopGivesMoreOutput() {
        int more = 0;
        for (int rank = 1; rank <= 19; rank++)
            if (FactionCatalog.outputFor("ammo", rank, 3, AMMO, MATS, "s", true).count() > FactionCatalog.outputFor("ammo", rank, 3, AMMO, MATS, "s", false).count()) more++;
        assertTrue(more > 0);
    }

    @Test
    void guardsAndTradersMakeNothing() {
        assertEquals(0, FactionCatalog.outputFor("guard", 5, 2, AMMO, MATS, "x", false).count());
        assertEquals(0, FactionCatalog.outputFor("trader", 5, 2, AMMO, MATS, "x", false).count());
    }

    @Test
    void costsScaleWithRankAndLevel() {
        assertEquals(1200, FactionCatalog.hireCost(new Recruit("a", "a", "VXN", "guard", 3)));
        assertEquals(40 + 15 * 3 * 2, FactionCatalog.wageFor(3, 2));
        assertEquals(300 * 3 * 2, FactionCatalog.levelCost(worker("a", "guard", 3, 2, 60)));
    }

    @Test
    void hireIsRefusedWhenFullAndWhenAlreadyHired() {
        var d = new Faction.Data();
        var r = FactionCatalog.pool(1);
        for (int i = 0; i < 3; i++) d.workers.add(worker(r.get(i).id(), "guard", 1, 1, 60));
        assertEquals(3, FactionCatalog.slots(d));
        assertTrue(FactionCatalog.canHire(d, r.get(3)).toLowerCase().contains("full"));
        assertTrue(FactionCatalog.canHire(d, r.get(0)).toLowerCase().contains("already"));
        d.tier = 1;
        assertNull(FactionCatalog.canHire(d, r.get(3)));
    }

    @Test
    void barracksAddsFourSlots() {
        var d = new Faction.Data();
        d.tier = 1;
        d.owned.add("barracks");
        assertEquals(10, FactionCatalog.slots(d));
    }

    @Test
    void buildingsAndDecksAreGated() {
        var d = new Faction.Data();
        assertTrue(FactionCatalog.canBuyBuilding(d, "workshop").toLowerCase().contains("tier"));
        d.tier = 1;
        assertNull(FactionCatalog.canBuyBuilding(d, "workshop"));
        d.owned.add("workshop");
        assertTrue(FactionCatalog.canBuyBuilding(d, "workshop").toLowerCase().contains("already"));
        assertEquals(100_000, FactionCatalog.canBuyDeck(d).price());
        d.tier = 3;
        assertNull(FactionCatalog.canBuyDeck(d));
    }

    @Test
    void commandCenterRaisesTheLevelCap() {
        var d = new Faction.Data();
        assertEquals(5, FactionCatalog.maxLevel(d));
        d.owned.add("command");
        assertEquals(6, FactionCatalog.maxLevel(d));
    }

    @Test
    void rivalsAreTwentySortedAndPlacementIsOneToTwentyOne() {
        var r = FactionCatalog.rivals(System.currentTimeMillis());
        assertEquals(20, r.size());
        for (int i = 1; i < r.size(); i++) assertTrue(r.get(i - 1).power() >= r.get(i).power());
        assertEquals(21, FactionCatalog.placement(0, r));
        assertEquals(1, FactionCatalog.placement(1e9, r));
    }

    @Test
    void powerGrowsWithLevelAndFallsWithLoyalty() {
        var a = new Faction.Data(); a.workers.add(worker("a", "guard", 4, 2, 100));
        var b = new Faction.Data(); b.workers.add(worker("a", "guard", 4, 1, 100));
        var c = new Faction.Data(); c.workers.add(worker("a", "guard", 4, 2, 50));
        assertTrue(FactionCatalog.power(a) > FactionCatalog.power(b));
        assertTrue(FactionCatalog.power(c) < FactionCatalog.power(a));
        var t = new Faction.Data(); t.tier = 2;
        assertEquals(20, FactionCatalog.power(t), 1e-9);
    }

    @Test
    void traderNetStaysInsideTwentyFivePercentAndAveragesNearZero() {
        long sum = 0;
        for (int i = 0; i < 200; i++)
            for (long raid = 1; raid <= 20; raid++) {
                long n = FactionCatalog.traderNet(worker("t" + i, "trader", 3, 1, 60), raid);
                assertTrue(Math.abs(n) <= FactionCatalog.wageFor(3, 1) * 0.25 + 1);
                sum += n;
            }
        assertTrue(Math.abs(sum / 4000.0) < 1.0);
        assertEquals(FactionCatalog.traderNet(worker("t1", "trader", 3, 1, 60), 7), FactionCatalog.traderNet(worker("t1", "trader", 3, 1, 60), 7));
    }
}
