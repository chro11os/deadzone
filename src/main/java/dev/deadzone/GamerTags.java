package dev.deadzone;

import net.minecraft.util.RandomSource;

/** Player-style names for soldiers and bandits, so the kill feed reads like a lobby. */
final class GamerTags {
    private static final String[] WORDS = {
            "ghost", "viper", "reaper", "shadow", "wolf", "raven", "frost", "blaze", "storm", "hawk", "nova", "toxic",
            "rogue", "havoc", "pixel", "venom", "cobra", "titan", "zero", "drift", "sniper", "bandit", "chaos", "lunar",
            "rust", "static", "echo", "ember", "spectre", "jinx", "kilo", "bravo", "noodle", "potato", "goose", "taco",
            "waffle", "pickle", "bean", "cheese", "salty", "sweaty", "tilted", "lagging", "afk", "noscope", "camper", "rat"};
    private static final String[] SUFFIX = {"x", "_", "TV", "YT", "OG", "Pro", "God", "Main", "Gaming", "HD"};

    /** A gamertag; about a third wear a clan tag (Clans). */
    static String random(RandomSource r) {
        String name = name(r);
        return r.nextInt(3) == 0 ? "[" + Clans.random(r).tag() + "] " + name : name;
    }

    private static String name(RandomSource r) {
        String a = pick(r, WORDS), b = pick(r, WORDS);
        return switch (r.nextInt(8)) {
            case 0 -> "xX_" + cap(a) + "_Xx";
            case 1 -> cap(a) + (r.nextInt(900) + 100);
            case 2 -> a + "_" + b;
            case 3 -> cap(a) + (r.nextBoolean() ? "TTV" : "YT");
            case 4 -> cap(a) + cap(b) + (r.nextBoolean() ? "" : String.valueOf(r.nextInt(99) + 1));
            case 5 -> cap(a) + pick(r, SUFFIX);
            case 6 -> leet(a) + (r.nextBoolean() ? "" : String.valueOf(r.nextInt(20) + 2000));
            default -> "i" + cap(a) + "ii";
        };
    }

    private static String pick(RandomSource r, String[] from) { return from[r.nextInt(from.length)]; }

    private static String cap(String s) { return Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    private static String leet(String s) { return s.replace('e', '3').replace('a', '4').replace('o', '0').replace('i', '1'); }

    private GamerTags() {}
}
