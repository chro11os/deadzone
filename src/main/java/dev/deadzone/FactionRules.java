package dev.deadzone;

import dev.deadzone.Faction.Worker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Wage and output rules for the faction. No Minecraft classes, so they can be unit tested. */
final class FactionRules {
    static final int LOYALTY_PAID = 5, LOYALTY_UNPAID = -15, LOYALTY_MAX = 100;

    record ItemCount(String item, String nbt, int count) {}
    record Settlement(List<Worker> workers, long charged) {}

    /**
     * Pays workers in list order while the money lasts. Paid workers gain loyalty, unpaid ones lose it, and a worker
     * whose loyalty reaches 0 leaves. Never charges more than the balance.
     */
    static Settlement settle(List<Worker> workers, long balance) {
        List<Worker> out = new ArrayList<>();
        long left = Math.max(0, balance), charged = 0;
        for (Worker w : workers) {
            boolean paid = w.wage() <= left;
            if (paid) { left -= w.wage(); charged += w.wage(); }
            int loyalty = Math.min(LOYALTY_MAX, w.loyalty() + (paid ? LOYALTY_PAID : LOYALTY_UNPAID));
            if (loyalty <= 0) continue;
            out.add(w.withLoyalty(loyalty).withPaid(paid));
        }
        return new Settlement(out, charged);
    }

    /** What the paid workers made this raid, merged by item. */
    static List<ItemCount> output(List<Worker> workers) {
        Map<List<String>, Integer> sum = new LinkedHashMap<>();
        for (Worker w : workers)
            if (w.paid() && !w.item().isEmpty() && w.count() > 0) sum.merge(List.of(w.item(), w.nbt()), w.count(), Integer::sum);
        List<ItemCount> out = new ArrayList<>();
        sum.forEach((k, n) -> out.add(new ItemCount(k.get(0), k.get(1), n)));
        return out;
    }

    private FactionRules() {}
}
