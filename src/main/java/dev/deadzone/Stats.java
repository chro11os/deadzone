package dev.deadzone;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** Career stats per player (kills, raids, longest kill...), saved with the ranks, and /stats to show them with your rank. */
final class Stats {
    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(
                Commands.literal("stats").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    for (Component line : lines(p)) ctx.getSource().sendSystemMessage(line);
                    return 1;
                })));
    }

    static void add(ServerPlayer p, String key, long amount) {
        Ranks.Data d = Ranks.Data.get(p.server);
        CompoundTag t = d.stats.computeIfAbsent(p.getUUID(), id -> new CompoundTag());
        t.putLong(key, t.getLong(key) + amount);
        d.setDirty();
    }

    static void max(ServerPlayer p, String key, long value) {
        Ranks.Data d = Ranks.Data.get(p.server);
        CompoundTag t = d.stats.computeIfAbsent(p.getUUID(), id -> new CompoundTag());
        if (value > t.getLong(key)) { t.putLong(key, value); d.setDirty(); }
    }

    private static Component[] lines(ServerPlayer p) {
        Ranks.Data d = Ranks.Data.get(p.server);
        CompoundTag t = d.stats.getOrDefault(p.getUUID(), new CompoundTag());
        long rr = d.rr.getOrDefault(p.getUUID(), 0L), pending = d.pending.getOrDefault(p.getUUID(), 0L);
        long kills = t.getLong("kills"), heads = t.getLong("headshots"), deaths = t.getLong("deaths");
        long raids = t.getLong("raids"), extracts = t.getLong("extractions");
        int tier = Ranks.tier(rr), peak = Ranks.tier(Math.max(rr, t.getLong("peakRr")));
        long inTier = tier >= Ranks.TOP ? rr - (long) Ranks.TOP * Ranks.RR_PER_TIER : rr % Ranks.RR_PER_TIER;

        MutableComponent rank = row("Rank", "").append(badge(tier)).append(gray(" " + inTier + " rr"));
        if (pending > 0) rank.append(Component.literal("  +" + pending + " rr this raid").withStyle(ChatFormatting.GREEN));
        return new Component[]{
                Component.literal(p.getGameProfile().getName()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD),
                rank,
                row("Top rank", "").append(badge(peak)),
                row("Season", Ranks.Data.get(p.server).season + "").append(gray("  Netherite ingots " + Config.netheriteIngots(netheriteSeasons(t)))),
                row("Kills", kills + "").append(gray("  headshots " + heads + " (" + pct(heads, kills) + ")")),
                row("Deaths", deaths + "").append(gray("  K/D " + String.format("%.2f", kills / (double) Math.max(1, deaths)))),
                row("Raids", raids + "").append(gray("  extracted " + extracts + " (" + pct(extracts, raids) + ")")),
                row("Longest kill", t.getLong("longestKill") + " m"),
                row("Bosses killed", t.getLong("bosses") + ""),
                row("Medals", t.getLong("medals") + "").append(Component.literal(Config.tournamentMedals().isEmpty() ? ""
                        : "  " + String.join(", ", Config.tournamentMedals())).withStyle(ChatFormatting.GOLD)),
                row("Balance", Bank.format(Bank.balance(p))),
        };
    }

    /** Past seasons finished at Netherite. */
    static int netheriteSeasons(CompoundTag t) {
        net.minecraft.nbt.ListTag h = t.getList("history", net.minecraft.nbt.Tag.TAG_COMPOUND);
        int n = 0;
        for (int i = 0; i < h.size(); i++) if (Ranks.tier(h.getCompound(i).getLong("peakRr")) >= Ranks.TOP) n++;
        return n;
    }

    private static MutableComponent row(String label, String value) {
        return Component.literal(label + ": ").withStyle(ChatFormatting.GRAY).append(Component.literal(value).withStyle(ChatFormatting.WHITE));
    }

    private static MutableComponent badge(int tier) {
        return Component.literal(Ranks.name(tier)).withStyle(s -> s.withColor(Ranks.color(tier)));
    }

    private static MutableComponent gray(String s) { return Component.literal(s).withStyle(ChatFormatting.GRAY); }

    private static String pct(long part, long whole) { return whole == 0 ? "-" : Math.round(100.0 * part / whole) + "%"; }

    private Stats() {}
}
