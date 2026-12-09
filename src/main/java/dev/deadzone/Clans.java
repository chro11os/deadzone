package dev.deadzone;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Clans and the ranked leaderboard. Clans are a fixed list; enemies wear their tags, and so do you once you join one
 * (/clan join, /clan leave). /lb is a made-up top 20 for the current season: the field climbs as the season goes on,
 * players trade places over the hours, and you show up in it if your RR is good enough.
 */
final class Clans {
    record Clan(String tag, String name) {}

    static final Clan[] CLANS = {
            new Clan("VXN", "Vexion"), new Clan("NOX", "Nocturne"), new Clan("IRC", "Ironclad"), new Clan("HLP", "Hollow Point"),
            new Clan("BLK", "Black Static"), new Clan("ASH", "Ashfall"), new Clan("RDL", "Redline"), new Clan("PLR", "Polaris"),
            new Clan("WRC", "Wraith Company"), new Clan("LOW", "Low Orbit"), new Clan("NTH", "Ninth Circle"), new Clan("CLD", "Cold Front"),
            new Clan("DLK", "Deadlock"), new Clan("PPR", "Paper Tigers"), new Clan("OXD", "Oxide"), new Clan("SND", "Sunder"),
            new Clan("GRY", "Grey Wolves"), new Clan("KGD", "Kingsguard"), new Clan("NUL", "Null Sector"), new Clan("NSH", "Night Shift")};

    static Clan random(RandomSource r) { return CLANS[r.nextInt(CLANS.length)]; }

    static Clan find(String query) {
        String q = query.trim();
        for (Clan c : CLANS) if (c.tag.equalsIgnoreCase(q) || c.name.equalsIgnoreCase(q)) return c;
        return null;
    }

    /** The player's clan tag, or "" if they're not in one. */
    static String tag(ServerPlayer p) {
        CompoundTag st = Ranks.Data.get(p.server).stats.get(p.getUUID());
        return st == null ? "" : st.getString("clan");
    }

    /** "[TAG] name" if the player's in a clan. */
    static MutableComponent named(ServerPlayer p) {
        String tag = tag(p);
        MutableComponent name = p.getDisplayName().copy();
        return tag.isEmpty() ? name : Component.literal("[" + tag + "] ").withStyle(ChatFormatting.GRAY).append(name);
    }

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
            dispatcher.register(Commands.literal("clan")
                    .executes(ctx -> info(ctx.getSource()))
                    .then(Commands.literal("join").then(Commands.argument("name", StringArgumentType.greedyString())
                            .suggests((ctx, b) -> SharedSuggestionProvider.suggest(Arrays.stream(CLANS).map(Clan::name), b))
                            .executes(ctx -> join(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                    .then(Commands.literal("leave").executes(ctx -> leave(ctx.getSource()))));
            dispatcher.register(Commands.literal("lb").executes(ctx -> leaderboard(ctx.getSource())));
        });
    }

    private static int info(CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Clan mine = find(tag(p));
        src.sendSystemMessage(mine == null ? Component.literal("You're not in a clan. /clan join <name>").withStyle(ChatFormatting.GRAY)
                : Component.literal("Your clan: ").withStyle(ChatFormatting.GRAY).append(Component.literal("[" + mine.tag + "] " + mine.name).withStyle(ChatFormatting.WHITE)));
        MutableComponent list = Component.literal("Clans: ").withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < CLANS.length; i++)
            list.append(Component.literal((i > 0 ? ", " : "") + CLANS[i].name + " [" + CLANS[i].tag + "]").withStyle(ChatFormatting.WHITE));
        src.sendSystemMessage(list);
        return 1;
    }

    private static int join(CommandSourceStack src, String query) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Clan c = find(query);
        if (c == null) {
            src.sendFailure(Component.literal("No clan called \"" + query + "\". /clan lists them."));
            return 0;
        }
        setClan(p, c.tag);
        src.sendSystemMessage(Component.literal("Joined ").withStyle(ChatFormatting.GRAY).append(Component.literal("[" + c.tag + "] " + c.name).withStyle(ChatFormatting.GOLD)));
        return 1;
    }

    private static int leave(CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Clan c = find(tag(p));
        if (c == null) {
            src.sendFailure(Component.literal("You're not in a clan."));
            return 0;
        }
        setClan(p, "");
        src.sendSystemMessage(Component.literal("Left " + c.name + ".").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static void setClan(ServerPlayer p, String tag) {
        Ranks.Data d = Ranks.Data.get(p.server);
        d.stats.computeIfAbsent(p.getUUID(), id -> new CompoundTag()).putString("clan", tag);
        d.setDirty();
        Ranks.sync(p, false);
    }

    // ---- Leaderboard ----

    private static final int FIELD = 30;          // made-up players tracked for the top of the ladder
    private static final int POPULATION = 60000;  // ranked players this season, for your placement
    private static final double SPREAD = 0.12;    // how fast RR falls off down the ladder

    /** RR of the player at ladder position k (1 = top) this far into the season. */
    private static double ladder(double k, double days) {
        // Nobody's Netherite on day one; the top settles around Netherite 1,000+ after a few weeks.
        double top = 700 + 1600 * (1 - Math.exp(-days / 3)) + 25 * days;
        return top * Math.pow(k, -SPREAD);
    }

    private record Entry(String name, long rr, boolean you) {}

    private static int leaderboard(CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Ranks.Data d = Ranks.Data.get(p.server);
        long now = System.currentTimeMillis();
        double days = Math.max(0, (now - d.seasonStart) / 86_400_000.0);
        double hours = now / 3_600_000.0;

        // The made-up field: fixed names per season, each drifting a few percent over the hours so places change.
        List<Entry> rows = new ArrayList<>();
        for (int i = 0; i < FIELD; i++) {
            RandomSource r = RandomSource.create(d.season * 7919L + i);
            String name = GamerTags.random(r);
            double period = 5 + r.nextDouble() * 20, phase = r.nextDouble() * Math.PI * 2;
            double drift = 1 + 0.05 * Math.sin(hours / period * Math.PI * 2 + phase);
            rows.add(new Entry(name, Math.round(ladder(i + 1, days) * drift), false));
        }
        long mine = d.rr.getOrDefault(p.getUUID(), 0L);
        String clan = tag(p);
        rows.add(new Entry((clan.isEmpty() ? "" : "[" + clan + "] ") + p.getGameProfile().getName(), mine, true));
        rows.sort(Comparator.comparingLong(Entry::rr).reversed());

        String time = java.time.LocalTime.now().withSecond(0).withNano(0).toString();
        src.sendSystemMessage(Component.literal("Ranked leaderboard").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)
                .append(Component.literal("  Season " + d.season + ", updated " + time).withStyle(ChatFormatting.GRAY)));
        boolean youShown = false;
        for (int i = 0; i < 20; i++) {
            Entry e = rows.get(i);
            youShown |= e.you;
            src.sendSystemMessage(line(i + 1, e));
        }
        if (!youShown) {
            long place = Math.round(Math.pow(ladder(1, days) / Math.max(1, mine), 1 / SPREAD));
            place = Math.max(21, Math.min(POPULATION, place));
            src.sendSystemMessage(Component.literal("  ...").withStyle(ChatFormatting.DARK_GRAY));
            src.sendSystemMessage(line(place, new Entry(p.getGameProfile().getName(), mine, true)));
        }
        return 1;
    }

    private static Component line(long place, Entry e) {
        int t = Ranks.tier(e.rr);
        String rank = Ranks.name(t) + "  " + (t >= Ranks.TOP ? e.rr - (long) Ranks.TOP * Ranks.RR_PER_TIER : e.rr % Ranks.RR_PER_TIER) + " rr";
        ChatFormatting placeColor = place == 1 ? ChatFormatting.GOLD : place <= 3 ? ChatFormatting.YELLOW : ChatFormatting.GRAY;
        return Component.literal(String.format("%6s  ", "#" + String.format("%,d", place))).withStyle(placeColor)
                .append(Component.literal(e.name).withStyle(e.you ? ChatFormatting.AQUA : ChatFormatting.WHITE))
                .append(Component.literal(e.you ? " (you)  " : "  ").withStyle(ChatFormatting.AQUA))
                .append(Component.literal(rank).withStyle(s -> s.withColor(Ranks.color(t))));
    }

    private Clans() {}
}
