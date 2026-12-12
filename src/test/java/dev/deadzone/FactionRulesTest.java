package dev.deadzone;

import dev.deadzone.Faction.Worker;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FactionRulesTest {
    private static Worker w(String id, long wage, int loyalty, String item, int count) {
        return new Worker(id, id, "VXN", "ammo", 3, 1, loyalty, wage, item, "", count, false);
    }

    @Test
    void paysInOrderUntilMoneyRunsOut() {
        var r = FactionRules.settle(List.of(w("a", 100, 50, "", 0), w("b", 100, 50, "", 0), w("c", 100, 50, "", 0)), 250);
        assertEquals(200, r.charged());
        assertEquals(List.of(true, true, false), r.workers().stream().map(Worker::paid).toList());
    }

    @Test
    void neverChargesMoreThanBalance() {
        var r = FactionRules.settle(List.of(w("a", 100, 50, "", 0)), 0);
        assertEquals(0, r.charged());
        assertFalse(r.workers().get(0).paid());
    }

    @Test
    void loyaltyRisesWhenPaidFallsWhenNot() {
        var r = FactionRules.settle(List.of(w("a", 10, 98, "", 0), w("b", 10, 50, "", 0)), 10);
        assertEquals(100, r.workers().get(0).loyalty());
        assertEquals(35, r.workers().get(1).loyalty());
    }

    @Test
    void workerAtZeroLoyaltyLeaves() {
        var r = FactionRules.settle(List.of(w("a", 10, 10, "", 0)), 0);
        assertTrue(r.workers().isEmpty());
    }

    @Test
    void outputOnlyFromPaidWorkersAndMergesItems() {
        var paid1 = w("a", 1, 50, "tacz:556x45", 30).withPaid(true);
        var paid2 = w("b", 1, 50, "tacz:556x45", 30).withPaid(true);
        var unpaid = w("c", 1, 50, "tacz:556x45", 30);
        assertEquals(List.of(new FactionRules.ItemCount("tacz:556x45", "", 60)), FactionRules.output(List.of(paid1, paid2, unpaid)));
    }

    @Test
    void sameItemWithDifferentNbtStaysSeparate() {
        var a = new Worker("a", "a", "VXN", "ammo", 3, 1, 50, 1, "tacz:ammo", "{AmmoId:\"tacz:556x45\"}", 30, true);
        var b = new Worker("b", "b", "VXN", "ammo", 3, 1, 50, 1, "tacz:ammo", "{AmmoId:\"tacz:9mm\"}", 30, true);
        assertEquals(2, FactionRules.output(List.of(a, b)).size());
    }

    @Test
    void loadIgnoresMissingFields() {
        var d = Faction.Data.load(new CompoundTag());
        assertEquals(0, d.tier);
        assertEquals(0, d.built);
        assertTrue(d.workers.isEmpty());
    }

    @Test
    void saveAndLoadRoundTrip() {
        var d = new Faction.Data();
        d.tier = 2;
        d.settled = 5;
        d.owned.add("workshop");
        d.workers.add(w("a", 100, 70, "minecraft:iron_ingot", 5));
        d.pending.add(new FactionRules.ItemCount("minecraft:iron_ingot", "", 5));
        var back = Faction.Data.load(d.save(new CompoundTag()));
        assertEquals(2, back.tier);
        assertEquals(5, back.settled); // owned by the app, but the game rewrites the whole file
        assertEquals(List.of("workshop"), back.owned);
        assertEquals(d.workers, back.workers);
        assertEquals(d.pending, back.pending);
    }
}
