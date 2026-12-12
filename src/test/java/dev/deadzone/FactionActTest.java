package dev.deadzone;

import dev.deadzone.FactionCatalog.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FactionActTest {
    private static final List<ShopItem> AMMO = List.of(new ShopItem("tacz:ammo", "{AmmoId:\"tacz:9mm\"}", 30, 15), new ShopItem("tacz:ammo", "{AmmoId:\"tacz:556x45\"}", 30, 25));
    private static final List<ShopItem> MATS = List.of(new ShopItem("minecraft:diamond", "", 1, 120), new ShopItem("minecraft:gold_ingot", "", 2, 30));
    private static final List<Recruit> POOL = FactionCatalog.pool(1);

    private static Faction.Result act(Faction.Data d, long balance, String action, String id) {
        return Faction.apply(d, balance, action, id, POOL, AMMO, MATS);
    }

    @Test
    void hireChargesTheCostAndAddsTheWorker() {
        var d = new Faction.Data();
        var r = POOL.get(0);
        var res = act(d, 1_000_000, "hire", r.id());
        assertNull(res.error());
        assertEquals((long) FactionCatalog.hireCost(r), res.cost());
        assertEquals(1, d.workers.size());
        assertEquals(60, d.workers.get(0).loyalty());
        assertEquals(FactionCatalog.wageFor(r.rankTier(), 1), d.workers.get(0).wage());
    }

    @Test
    void hireIsRefusedWhenBrokeFullOrAlreadyHiredAndChangesNothing() {
        var d = new Faction.Data();
        assertNotNull(act(d, 0, "hire", POOL.get(0).id()).error());
        assertTrue(d.workers.isEmpty());
        for (int i = 0; i < 3; i++) assertNull(act(d, 1_000_000, "hire", POOL.get(i).id()).error());
        assertTrue(act(d, 1_000_000, "hire", POOL.get(3).id()).error().toLowerCase().contains("full"));
        assertTrue(act(d, 1_000_000, "hire", POOL.get(0).id()).error().toLowerCase().contains("already"));
        assertEquals(3, d.workers.size());
        assertNotNull(act(d, 1_000_000, "hire", "nobody").error());
    }

    @Test
    void levelUpRaisesWageAndStopsAtTheCap() {
        var d = new Faction.Data();
        act(d, 1_000_000, "hire", POOL.get(0).id());
        String id = d.workers.get(0).id();
        long wage1 = d.workers.get(0).wage();
        var res = act(d, 1_000_000, "level", id);
        assertNull(res.error());
        assertEquals(2, d.workers.get(0).level());
        assertTrue(d.workers.get(0).wage() > wage1);
        for (int i = 0; i < 3; i++) act(d, 10_000_000, "level", id);
        assertEquals(5, d.workers.get(0).level());
        assertNotNull(act(d, 10_000_000, "level", id).error());
        assertNotNull(act(new Faction.Data(), 10, "level", "nope").error());
    }

    @Test
    void fireRemovesTheWorkerForFree() {
        var d = new Faction.Data();
        act(d, 1_000_000, "hire", POOL.get(0).id());
        var res = act(d, 0, "fire", d.workers.get(0).id());
        assertNull(res.error());
        assertEquals(0L, res.cost());
        assertTrue(d.workers.isEmpty());
    }

    @Test
    void deckAndBuildingsAreGatedAndCharged() {
        var d = new Faction.Data();
        assertNotNull(act(d, 1_000_000, "building", "workshop").error()); // needs tier 1
        assertNotNull(act(d, 100, "deck", "").error());                   // can't afford
        assertEquals(0, d.tier);
        var res = act(d, 1_000_000, "deck", "");
        assertNull(res.error());
        assertEquals(25_000L, res.cost());
        assertEquals(1, d.tier);
        assertNull(act(d, 1_000_000, "building", "workshop").error());
        assertNotNull(act(d, 1_000_000, "building", "workshop").error()); // already built
        assertTrue(d.owned.contains("workshop"));
    }

    @Test
    void buyingTheWorkshopRepricesEveryWorkersOutput() {
        var d = new Faction.Data();
        d.tier = 1;
        var ammoWorker = POOL.stream().filter(r -> r.job().equals("ammo") && r.rankTier() >= 6).findFirst().orElseThrow();
        act(d, 1_000_000, "hire", ammoWorker.id());
        int before = d.workers.get(0).count();
        act(d, 1_000_000, "building", "workshop");
        assertTrue(d.workers.get(0).count() > before);
    }

    @Test
    void stateRoundTripsThroughAPacketBuffer() {
        var d = new Faction.Data();
        d.tier = 2; d.owned.add("barracks");
        act(d, 1_000_000, "hire", POOL.get(0).id());
        var view = Faction.view(d, 5_000, POOL, AMMO, MATS);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        view.write(buf);
        var back = Faction.FactionView.read(buf);
        assertEquals(5_000, back.balance());
        assertEquals(2, back.data().tier);
        assertEquals(d.workers, back.data().workers);
        assertEquals(view.pool(), back.pool());
    }
}
