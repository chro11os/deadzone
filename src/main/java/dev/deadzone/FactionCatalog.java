package dev.deadzone;

import dev.deadzone.Faction.Data;
import dev.deadzone.Faction.Worker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Faction economy rules: who you can hire, what they cost, what they make, how strong you are. No Minecraft classes, so
 * it is unit tested. Rule: a worker's output is worth at most 60% of their wage at shop price (75% with the Workshop).
 */
final class FactionCatalog {
    record Recruit(String id, String name, String clan, String job, int rankTier) {}
    record ShopItem(String item, String nbt, int count, int price) {}
    record Output(String item, String nbt, int count) {}
    record Deck(int tier, int price, int half, int slots) {}
    record Building(String id, String name, int tier, int price, int power, String does) {}
    record Rival(String clan, double power) {}

    static final double OUTPUT_SHARE = 0.6;
    static final List<String> CLANS = List.of("VXN", "NOX", "IRC", "HLP", "BLK", "ASH", "RDL", "PLR", "WRC", "LOW", "NTH", "CLD", "DLK", "PPR", "OXD", "SND", "GRY", "KGD", "NUL", "NSH");
    static final List<String> JOBS = List.of("ammo", "quartermaster", "trader", "guard");
    /** The quartermaster makes the rarer materials; loot already covers the common ones. */
    private static final Set<String> RARE = Set.of("minecraft:diamond", "minecraft:blaze_rod", "minecraft:amethyst_shard", "minecraft:quartz",
            "minecraft:glistering_melon_slice", "minecraft:gold_ingot", "minecraft:lapis_lazuli");

    static final List<Deck> DECKS = List.of(new Deck(1, 25_000, 24, 6), new Deck(2, 100_000, 32, 10), new Deck(3, 400_000, 48, 16));
    private static final int BASE_SLOTS = 3;
    static final List<Building> BUILDINGS = List.of(
            new Building("barracks", "Barracks", 1, 15_000, 5, "4 more worker slots"),
            new Building("workshop", "Workshop", 1, 20_000, 8, "ammo maker and quartermaster make 25% more"),
            new Building("watchtower", "Watchtower", 1, 20_000, 20, "adds defence power"),
            new Building("infirmary", "Infirmary", 2, 40_000, 6, "injured workers recover faster"),
            new Building("armory", "Armory", 2, 30_000, 4, "display wall and rack for spare guns"),
            new Building("trophy", "Trophy hall", 2, 50_000, 12, "shows your medals and season peaks"),
            new Building("command", "Command center", 3, 120_000, 25, "one more level on every worker"));

    private static final String[] NAME_A = {"Viper", "Goose", "Raven", "Hex", "Cobalt", "Rook", "Moth", "Static", "Anvil", "Wren", "Ember", "Fox", "Quill", "Brick", "Tango", "Nova", "Pike", "Drift", "Sable", "Flint"};
    private static final String[] NAME_B = {"x", "_", "tv", "jr", "99", "07", "xd", "pro", "zero", "ii"};

    static long currentWeek(long nowMs) { return nowMs / (7L * 86_400_000L); }

    /** 12 recruits a week, the same for the same week. */
    static List<Recruit> pool(long week) {
        SplittableRandom r = new SplittableRandom(week * 7919 + 13);
        List<Recruit> out = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            String name = NAME_A[r.nextInt(NAME_A.length)] + NAME_B[r.nextInt(NAME_B.length)];
            out.add(new Recruit("w" + week + "-" + i, name, CLANS.get(r.nextInt(CLANS.size())), JOBS.get(r.nextInt(JOBS.size())),
                    1 + (int) Math.floor(Math.pow(r.nextDouble(), 1.6) * 18)));
        }
        return out;
    }

    static int hireCost(Recruit r) { return 400 * r.rankTier(); }
    static int wageFor(int rankTier, int level) { return 40 + 15 * rankTier * level; }
    static int levelCost(Worker w) { return 300 * w.rankTier() * w.level(); }
    static int maxLevel(Data d) { return 5 + (d.owned.contains("command") ? 1 : 0); }
    static int slots(Data d) { return (d.tier == 0 ? BASE_SLOTS : DECKS.get(Math.min(d.tier, 3) - 1).slots()) + (d.owned.contains("barracks") ? 4 : 0); }

    /** What a worker makes each raid: a shop item in a quantity worth at most the output share of the wage. */
    static Output outputFor(String job, int rankTier, int level, List<ShopItem> ammo, List<ShopItem> materials, String seed, boolean workshop) {
        Output none = new Output("", "", 0);
        List<ShopItem> list = job.equals("ammo") ? ammo : job.equals("quartermaster") ? materials.stream().filter(e -> RARE.contains(e.item())).toList() : List.of();
        double base = wageFor(rankTier, level) * OUTPUT_SHARE, budget = base * (workshop ? 1.25 : 1);
        // The item is picked from what fits the plain budget, so buying a workshop never swaps a worker's item.
        List<ShopItem> fits = list.stream().filter(e -> e.price() <= base).toList();
        if (fits.isEmpty()) return none;
        ShopItem e = fits.get(Math.floorMod(seed.hashCode(), fits.size()));
        int batches = (int) Math.floor(budget / e.price());
        return batches > 0 ? new Output(e.item(), e.nbt(), batches * e.count()) : none;
    }

    static String canHire(Data d, Recruit r) {
        if (d.workers.stream().anyMatch(w -> w.id().equals(r.id()))) return "Already hired.";
        if (d.workers.size() >= slots(d)) return "Your base is full. Expand the deck or build barracks.";
        return null;
    }

    static String canBuyBuilding(Data d, String id) {
        Building b = BUILDINGS.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (b == null) return "Unknown building.";
        if (d.owned.contains(id)) return "Already built.";
        if (d.tier < b.tier()) return "Needs deck tier " + b.tier() + ".";
        return null;
    }

    /** The next deck tier on offer, or null when there isn't one. */
    static Deck canBuyDeck(Data d) { return d.tier < DECKS.size() ? DECKS.get(d.tier) : null; }

    /** Worker strength (rank x level x loyalty), buildings, and 10 per deck tier. */
    static double power(Data d) {
        double crew = 0, buildings = 0;
        for (Worker w : d.workers) crew += w.rankTier() * w.level() * w.loyalty() / 100.0;
        for (String id : d.owned) for (Building b : BUILDINGS) if (b.id().equals(id)) buildings += b.power();
        return Math.round((crew + buildings + 10 * d.tier) * 10) / 10.0;
    }

    /** The 20 clans, strongest first. They grow through a 28-day season, then start over. */
    static List<Rival> rivals(long nowMs) {
        double day = nowMs / 86_400_000.0;
        long season = (long) Math.floor(day / 28);
        double into = (day % 28) / 28;
        List<Rival> out = new ArrayList<>();
        for (int i = 0; i < CLANS.size(); i++) {
            double r = new SplittableRandom(CLANS.get(i).hashCode() + season * 31).nextDouble();
            double p = (30 + i * 14 + r * 40) * (0.5 + 0.5 * into) * (1 + 0.15 * Math.sin(day / 3 + i));
            out.add(new Rival(CLANS.get(i), Math.round(p * 10) / 10.0));
        }
        out.sort(Comparator.comparingDouble(Rival::power).reversed());
        return out;
    }

    static int placement(double power, List<Rival> rivals) { return 1 + (int) rivals.stream().filter(r -> r.power() > power).count(); }

    /** A trader's result for one raid: up to 25% of the wage won or lost, the same every time for the same (worker, raid). */
    static long traderNet(Worker w, long raid) {
        double r = new SplittableRandom(w.id().hashCode() + raid * 2654435761L).nextDouble();
        return Math.round(w.wage() * 0.25 * (2 * r - 1));
    }

    private FactionCatalog() {}
}
