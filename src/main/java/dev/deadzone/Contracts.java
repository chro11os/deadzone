package dev.deadzone;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Three daily contracts per player, new every real-world day at local midnight. Each pays money and RR when done.
 * Shown under the stats panel; /contracts lists them with their rewards. Saved in the shared profile.
 */
final class Contracts {
    static final ResourceLocation PACKET = new ResourceLocation(Deadzone.MODID, "contracts");
    static final int PER_DAY = 3;
    static final double FAR_KILL_METERS = 60;

    /** label for the side panel, text for /contracts, target range, pay at the lowest target (scales with target), RR. */
    enum Type {
        KILLS("Kills", "Kill %d enemies", 10, 25, 150, 30),
        HEADSHOTS("Headshots", "Get %d headshot kills", 5, 12, 200, 35),
        EXTRACT("Extract", "Extract %d times", 1, 3, 250, 40),
        FAR_KILL("Kills 60m+", "Kill %d enemies from 60 m or more", 2, 5, 250, 40),
        TRIPLE("Triple kills", "Get %d triple kills", 1, 2, 300, 45),
        AIRDROP("Airdrop", "Loot %d airdrops", 1, 2, 300, 45),
        BOSS("Boss", "Kill %d boss", 1, 1, 500, 60);

        final String label, text;
        final int min, max, pay, rr;

        Type(String label, String text, int min, int max, int pay, int rr) {
            this.label = label; this.text = text; this.min = min; this.max = max; this.pay = pay; this.rr = rr;
        }

        long payFor(int target) { return (long) pay * target / min; }
    }

    static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(server -> { // new day while playing
            if (server.getTickCount() % 1200 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (roll(p)) sync(p);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(
                Commands.literal("contracts").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    roll(p);
                    Duration left = Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay());
                    ctx.getSource().sendSystemMessage(Component.literal("Daily contracts").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)
                            .append(Component.literal(String.format("  new ones in %dh %02dm", left.toHours(), left.toMinutesPart())).withStyle(ChatFormatting.GRAY)));
                    for (CompoundTag c : list(p)) {
                        Type t = type(c);
                        int target = c.getInt("target"), progress = c.getInt("progress");
                        boolean done = progress >= target;
                        ctx.getSource().sendSystemMessage(Component.literal(done ? "  done  " : "  " + progress + "/" + target + "  ")
                                .withStyle(done ? ChatFormatting.GREEN : ChatFormatting.YELLOW)
                                .append(Component.literal(String.format(t.text, target)).withStyle(done ? ChatFormatting.GRAY : ChatFormatting.WHITE))
                                .append(Component.literal("  " + Bank.format(t.payFor(target)) + ", " + t.rr + " rr").withStyle(ChatFormatting.GOLD)));
                    }
                    return 1;
                })));
    }

    /** Adds progress to today's contract of this type, if there is one; pays out when it completes. */
    static void progress(ServerPlayer p, Type type, int amount) {
        Quests.progress(p, type, amount);
        roll(p);
        for (CompoundTag c : list(p)) {
            if (type(c) != type) continue;
            int target = c.getInt("target"), before = c.getInt("progress");
            if (before >= target) return;
            int after = Math.min(target, before + amount);
            c.putInt("progress", after);
            Data.get().setDirty();
            if (after >= target) {
                Bank.reward(p, type.payFor(target), Component.literal("Contract: " + String.format(type.text, target)));
                Ranks.award(p, type.rr);
                p.playNotifySound(AbilitySounds.get("ui_complete"), SoundSource.PLAYERS, 0.8f, 1f);
            }
            sync(p);
            return;
        }
    }

    /** Deals today's contracts if the saved ones are from another day. True if it dealt new ones. */
    private static boolean roll(ServerPlayer p) {
        Data d = Data.get();
        String today = LocalDate.now().toString();
        CompoundTag mine = d.players.computeIfAbsent(p.getUUID(), id -> new CompoundTag());
        if (today.equals(mine.getString("date"))) return false;
        Random r = new Random(LocalDate.now().toEpochDay() * 31 + p.getUUID().hashCode());
        List<Type> pool = new ArrayList<>(List.of(Type.values()));
        ListTag list = new ListTag();
        for (int i = 0; i < PER_DAY; i++) {
            Type t = pool.remove(r.nextInt(pool.size()));
            CompoundTag c = new CompoundTag();
            c.putString("type", t.name());
            c.putInt("target", t.min + r.nextInt(t.max - t.min + 1));
            c.putInt("progress", 0);
            list.add(c);
        }
        mine.putString("date", today);
        mine.put("list", list);
        d.setDirty();
        return true;
    }

    private static List<CompoundTag> list(ServerPlayer p) {
        CompoundTag mine = Data.get().players.getOrDefault(p.getUUID(), new CompoundTag());
        List<CompoundTag> out = new ArrayList<>();
        for (Tag t : mine.getList("list", Tag.TAG_COMPOUND)) out.add((CompoundTag) t);
        return out;
    }

    private static Type type(CompoundTag c) {
        try { return Type.valueOf(c.getString("type")); } catch (IllegalArgumentException e) { return Type.KILLS; }
    }

    static void sync(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, PACKET)) return;
        roll(p);
        List<CompoundTag> list = list(p);
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeByte(list.size());
        for (CompoundTag c : list) {
            buf.writeByte(type(c).ordinal());
            buf.writeInt(c.getInt("progress"));
            buf.writeInt(c.getInt("target"));
        }
        ServerPlayNetworking.send(p, PACKET, buf);
    }

    static final class Data extends SavedData {
        final Map<UUID, CompoundTag> players = new HashMap<>();

        static Data get() { return Profile.get("contracts", Data::load, Data::new); }

        static Data load(CompoundTag tag) {
            Data d = new Data();
            for (String k : tag.getAllKeys()) d.players.put(UUID.fromString(k), tag.getCompound(k));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            players.forEach((id, c) -> tag.put(id.toString(), c));
            return tag;
        }
    }

    /** Client: the contracts box under the stats panel. */
    static final class Client {
        private static int[][] rows = new int[0][]; // {type, progress, target}

        static void onPacket(FriendlyByteBuf buf) {
            int n = buf.readByte();
            int[][] r = new int[n][];
            for (int i = 0; i < n; i++) r[i] = new int[]{buf.readByte(), buf.readInt(), buf.readInt()};
            Minecraft.getInstance().execute(() -> rows = r);
        }

        /** Drawn at y, the bottom of the stats panel plus a gap; same width as it. */
        static void render(GuiGraphics g, Font font, int x, int y, int w) {
            if (rows.length == 0) return;
            int lineH = 10, h = 14 + rows.length * lineH;
            Skin.hud(g, x, y, x + w, y + h);
            Skin.hudTitle(g, x, y, x + w, 12);
            g.drawString(font, "Contracts", x + 5, y + 2, 0xFFFFFFFF, true);
            for (int i = 0; i < rows.length; i++) {
                Type t = Type.values()[Math.floorMod(rows[i][0], Type.values().length)];
                boolean done = rows[i][1] >= rows[i][2];
                String v = done ? "done" : rows[i][1] + "/" + rows[i][2];
                int ry = y + 14 + i * lineH;
                g.drawString(font, t.label, x + 5, ry, done ? 0xFF707070 : 0xFFA0A0A0, false);
                g.drawString(font, v, x + w - 5 - font.width(v), ry, done ? 0xFF8FD18F : 0xFFFFFFFF, false);
            }
        }
    }

    private Contracts() {}
}
