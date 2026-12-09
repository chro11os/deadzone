package dev.deadzone;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelSummary;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Replaces the title screen (MinecraftMixin), styled like a 2009 Asian online-shooter client: carbon-fibre backdrop,
 * steel title bar, scrolling notice ticker, channel list with population bars, glossy buttons and a lobby chat.
 * The players are made up: an online count that follows the time of day, friends that come and go, and a feed of
 * other players' raids. Find raid "matchmakes" for a few seconds, then loads your latest world at your base; raids
 * still start from the Launch Beacon. Everything fake is worked out from the clock, so it carries on between launches.
 */
public final class Lobby extends Screen {
    // Layout, in GUI pixels.
    private static final int PAD = 6, HEADER = 22, TICKER = 12, TOP = HEADER + TICKER + 6, FRIENDS = 12;
    // Palette: gunmetal backdrop, steel-blue chrome, the orange start button, and status colours.
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFFA8B4C0, DIM = 0xFF5C6670, GOLD = 0xFFFFC233,
            STEEL_TOP = 0xFF4C759C, STEEL_BOTTOM = 0xFF1B3047, STEEL_LINE = 0xFF5B86AD,
            ORANGE_TOP = 0xFFFFC23A, ORANGE_BOTTOM = 0xFFD9600A, BODY = 0xE00B1117,
            OK = 0xFF5BD13A, BUSY = 0xFFE8C02A, FULL = 0xFFD8402A, NOTICE = 0xFFD03A2A;

    private UUID seed = new UUID(0, 0);
    private LevelSummary latest;
    private boolean worldsLoaded;
    private final List<Button> menu = new ArrayList<>();
    private Button cancel;

    // ---- Matchmaking ----
    private long searchStart = -1, foundAt, joinAt;
    private boolean foundPlayed;
    private int roomId, roomPlayers;

    public Lobby() {
        super(Component.literal("Dead Zone"));
        loadProfile();
        try {
            var source = Minecraft.getInstance().getLevelSource();
            source.loadLevelSummaries(source.findLevelCandidates()).thenAcceptAsync(list -> {
                latest = list.stream().filter(s -> !s.isLocked() && !s.isDisabled()).max(Comparator.comparingLong(LevelSummary::getLastPlayed)).orElse(null);
                worldsLoaded = true;
            }, Minecraft.getInstance());
        } catch (LevelStorageException e) {
            worldsLoaded = true;
        }
    }

    /**
     * Reads config/deadzone/ (no world is loaded here) into the same client fields the server's rank and balance
     * packets fill, so the info card and the Stats screen (Career.draw) read them like the in-game HUD does.
     */
    private void loadProfile() {
        File dir = FabricLoader.getInstance().getConfigDir().resolve("deadzone").toFile();
        UUID me = Minecraft.getInstance().getUser().getProfileId();
        if (me != null) seed = me;
        CompoundTag ranks = read(new File(dir, "ranks.dat")), bank = read(new File(dir, "bank.dat"));
        String key = me == null ? "" : me.toString();
        CompoundTag rrTag = ranks.getCompound("rr");
        if (!rrTag.contains(key)) key = rrTag.getAllKeys().stream().findFirst().orElse(key); // single-player: only one entry
        CompoundTag st = ranks.getCompound("stats").getCompound(key);
        Ranks.Client.rr = rrTag.getLong(key);
        for (int i = 0; i < Ranks.Client.STAT_KEYS.length; i++) Ranks.Client.stats[i] = st.getLong(Ranks.Client.STAT_KEYS[i]);
        Ranks.Client.clan = st.getString("clan");
        Ranks.Client.season = Ranks.SEASON;
        var history = st.getList("history", net.minecraft.nbt.Tag.TAG_COMPOUND);
        Ranks.Client.historySeasons = new int[history.size()];
        Ranks.Client.historyPeaks = new long[history.size()];
        for (int i = 0; i < history.size(); i++) {
            Ranks.Client.historySeasons[i] = history.getCompound(i).getInt("season");
            Ranks.Client.historyPeaks[i] = history.getCompound(i).getLong("peakRr");
        }
        Compass.balance = bank.getLong(key);
    }

    private static CompoundTag read(File f) {
        try {
            return f.exists() ? NbtIo.readCompressed(f).getCompound("data") : new CompoundTag();
        } catch (Exception e) {
            return new CompoundTag();
        }
    }

    // ---- Layout ----

    /** Side columns shrink on small screens so the middle (info, chat, Find raid) keeps room. */
    private int leftW() { return width < 560 ? 112 : 134; }

    private int rightW() { return width < 560 ? 128 : 150; }

    private int centerX0() { return PAD + leftW() + PAD; }

    private int centerX1() { return width - PAD - rightW() - PAD; }

    private int channelsBottom() { return TOP + 14 + CHANNELS.length * 12 + 3; }

    @Override
    protected void init() {
        menu.clear();
        int y = channelsBottom() + 6;
        for (String label : new String[]{"Go to base", "Stats", "Worlds"}) {
            Runnable action = switch (label) {
                case "Go to base" -> this::play;
                case "Stats" -> () -> minecraft.setScreen(new Stats(this));
                default -> () -> minecraft.setScreen(new SelectWorldScreen(this));
            };
            menu.add(new LobbyButton(PAD, y, leftW(), 16, label, false, b -> action.run()));
            y += 19;
        }
        // Window-chrome style buttons in the title bar.
        menu.add(new LobbyButton(width - PAD - 28, 4, 28, 14, "Exit", false, b -> minecraft.stop()));
        menu.add(new LobbyButton(width - PAD - 28 - 4 - 46, 4, 46, 14, "Settings", false,
                b -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
        menu.add(new LobbyButton(centerX0(), height - PAD - 26, centerX1() - centerX0(), 26, "Find raid", true, b -> findRaid()));
        cancel = new LobbyButton(width / 2 - 30, height / 2 + 20, 60, 14, "Cancel", false, b -> searchStart = -1);
        menu.forEach(this::addRenderableWidget);
        addRenderableWidget(cancel);
        syncButtons();
    }

    private void syncButtons() {
        boolean searching = searchStart >= 0;
        menu.forEach(b -> b.visible = !searching);
        cancel.visible = searching && !foundPlayed;
    }

    private void findRaid() {
        if (!worldsLoaded) return;
        if (latest == null) { CreateWorldScreen.openFresh(minecraft, this); return; } // first world: see your base first
        long now = System.currentTimeMillis();
        RandomSource r = RandomSource.create(now);
        searchStart = now;
        foundAt = now + 3000 + r.nextInt(5000);
        joinAt = foundAt + 1800;
        foundPlayed = false;
        roomId = 1000 + r.nextInt(9000);
        roomPlayers = 28 + r.nextInt(13);
    }

    /** Loads your latest world; you wake up wherever you left off, usually your base. */
    private void play() {
        if (!worldsLoaded) return;
        if (latest == null) { CreateWorldScreen.openFresh(minecraft, this); return; }
        minecraft.createWorldOpenFlows().loadLevel(this, latest.getLevelId());
    }

    @Override
    public void tick() {
        if (searchStart >= 0) {
            long now = System.currentTimeMillis();
            if (!foundPlayed && now >= foundAt) {
                foundPlayed = true;
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f));
            }
            if (now >= joinAt) {
                searchStart = -1;
                // Not straight from here: loading the world replaces this screen mid-tick, and Fabric's after-tick
                // screen hook then crashes on a null screen. Queue it for after the tick instead.
                minecraft.tell(this::play);
                return;
            }
        }
        syncButtons();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE && searchStart >= 0 && !foundPlayed) { searchStart = -1; return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (searchStart < 0 && mx >= PAD && mx < PAD + leftW() && my >= TOP + 14 && my < TOP + 14 + CHANNELS.length * 12) {
            channel = (int) ((my - TOP - 14) / 12);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    // ---- Drawing ----

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        int t = Ranks.tier(Ranks.Client.rr), online = online(now);
        Skin.backdrop(g, width, height);
        header(g, online);
        ticker(g, now);
        channels(g, online, now);
        if (latest != null) g.drawString(font, font.plainSubstrByWidth("World: " + latest.getLevelName(), leftW()), PAD, channelsBottom() + 6 + 3 * 19 + 2, DIM, false);
        info(g, t);
        chat(g, now, t);
        friends(g, now, t, mouseX, mouseY);
        if (searchStart >= 0) {
            // Text is batched and item icons draw raised, so the lobby would show through the modal: flush what's
            // queued, then draw the modal (and its Cancel button) on a higher layer.
            g.flush();
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            matchmaking(g, now, online);
            cancel.render(g, mouseX, mouseY, partialTick);
            g.pose().popPose();
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Steel title bar: logo, season tag, player count, server and ping, clock. Settings and Exit are widgets on top. */
    private void header(GuiGraphics g, int online) {
        g.fillGradient(0, 0, width, HEADER, 0xFF3E5F80, 0xFF16283A);
        g.fill(0, 0, width, 1, 0x60FFFFFF);
        g.fill(0, HEADER - 1, width, HEADER, STEEL_LINE);
        outlined(g, "DEAD ZONE", PAD, 4, 1.5f, GOLD);
        int x = PAD + Math.round(font.width("DEAD ZONE") * 1.5f) + 8;
        String season = "Season " + Ranks.SEASON;
        g.fillGradient(x, 6, x + font.width(season) + 6, 17, 0xFFE05A3A, 0xFF9A2414);
        g.drawString(font, season, x + 3, 8, WHITE, true);
        x += font.width(season) + 12;
        String count = String.format("%,d online", online);
        g.drawString(font, count, x, 8, GREY, true);

        // Right side, left of the Settings and Exit buttons: channel, ping bars, clock.
        int rx = width - PAD - 28 - 4 - 46 - 8;
        String clock = LocalTime.now().withSecond(0).withNano(0).toString();
        rx -= font.width(clock);
        g.drawString(font, clock, rx, 8, WHITE, true);
        rx -= 16;
        for (int i = 0; i < 4; i++) g.fill(rx + i * 3, 15 - (i * 2 + 3), rx + i * 3 + 2, 15, i < 3 + (online > 6000 ? 1 : 0) ? OK : DIM);
        String server = CHANNELS[channel];
        rx -= font.width(server) + 4;
        g.drawString(font, server, rx, 8, GREY, true);
    }

    private static final String[] NOTICES = {
            "Season " + Ranks.SEASON + " is live. Climb from Copper 1 to Netherite and finish at the top for a Netherite ingot.",
            "Bosses hunt you in half of all raids. Bring him down for a $500 bounty and a Legendary box.",
            "Every raid has an airdrop with Epic or Legendary loot. Four soldiers ride in with it.",
            "Join a clan with /clan join to show its tag in the kill feed and on the leaderboard.",
            "Scheduled maintenance every Thursday, 10:00 to 12:00 (GMT+8).",
            "Daily contracts reset at midnight. Check yours with /contracts."};

    /** Red Notice tag and one announcement at a time scrolling right to left. */
    private void ticker(GuiGraphics g, long now) {
        int y = HEADER;
        g.fill(0, y, width, y + TICKER, 0xE0080C10);
        g.fill(0, y + TICKER - 1, width, y + TICKER, 0xFF000000);
        String tag = "Notice";
        int tagW = font.width(tag) + 8;
        int speed = 30; // ms per pixel
        long cycle = 0;
        int[] lengths = new int[NOTICES.length];
        for (int i = 0; i < NOTICES.length; i++) { lengths[i] = width + font.width(NOTICES[i]); cycle += lengths[i]; }
        long pos = now / speed % cycle;
        int i = 0;
        while (pos >= lengths[i]) pos -= lengths[i++];
        g.enableScissor(tagW, y, width, y + TICKER);
        g.drawString(font, NOTICES[i], (int) (width - pos), y + 2, 0xFFFFE08A, false);
        g.disableScissor();
        g.fillGradient(0, y, tagW, y + TICKER, 0xFFE8503C, NOTICE);
        g.drawString(font, tag, 4, y + 2, WHITE, true);
    }

    /** A titled window: black outline, steel gradient title bar, dark body. */
    private void window(GuiGraphics g, int x0, int y0, int x1, int y1, String title) {
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF000000);
        g.fill(x0, y0, x1, y1, BODY);
        g.fillGradient(x0, y0, x1, y0 + 12, 0xFF3E6A94, 0xFF1C3550);
        g.fill(x0, y0, x1, y0 + 1, 0x70FFFFFF);
        g.fill(x0, y0 + 12, x1, y0 + 13, STEEL_LINE);
        g.drawString(font, title, x0 + 4, y0 + 2, WHITE, true);
    }

    private static final String[] CHANNELS = {"SEA 1 Newbie", "SEA 2", "SEA 3", "Asia 1", "Asia 2", "Clan War"};
    private static final double[] CHANNEL_SHARE = {0.16, 0.22, 0.19, 0.17, 0.14, 0.12};
    private static int channel = 1;

    /** Channel list with a 5-block population bar each. Click a row to pick it; matchmaking names it. */
    private void channels(GuiGraphics g, int online, long now) {
        int x0 = PAD, x1 = PAD + leftW(), y0 = TOP;
        window(g, x0, y0, x1, channelsBottom(), "Channels");
        for (int i = 0; i < CHANNELS.length; i++) {
            int ry = y0 + 14 + i * 12;
            if (i == channel) g.fillGradient(x0 + 1, ry, x1 - 1, ry + 12, 0xFF2E5A86, 0xFF1A3552);
            g.drawString(font, CHANNELS[i], x0 + 5, ry + 2, i == channel ? WHITE : GREY, i == channel);
            double load = online * CHANNEL_SHARE[i] / 3000 * (0.92 + 0.16 * h01(now / 20_000, i));
            int lit = Mth.clamp((int) Math.ceil(load * 5), 1, 5), color = load < 0.5 ? OK : load < 0.85 ? BUSY : FULL;
            for (int b = 0; b < 5; b++) {
                int bx = x1 - 5 - (5 - b) * 5;
                g.fill(bx, ry + 3, bx + 4, ry + 9, b < lit ? color : 0xFF1A2128);
            }
        }
    }

    /** Your nickname, rank, RR bar, money and K/D. */
    private void info(GuiGraphics g, int t) {
        int x0 = centerX0(), x1 = centerX1(), y0 = TOP, y1 = TOP + 58;
        window(g, x0, y0, x1, y1, "My info");
        long rr = Ranks.Client.rr, kills = Ranks.Client.stats[0], deaths = Ranks.Client.stats[2];
        g.fill(x0 + 4, y0 + 17, x0 + 40, y0 + 53, 0xFF05080B);
        g.fill(x0 + 5, y0 + 18, x0 + 39, y0 + 52, t >= Ranks.TOP ? 0xFF000000 | Ranks.Client.netheriteGlow() : 0xFF1C2833);
        g.fill(x0 + 6, y0 + 19, x0 + 38, y0 + 51, 0xFF0B1117);
        g.pose().pushPose();
        g.pose().translate(x0 + 6, y0 + 19, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(Ranks.Client.ICONS[Math.min(t / 3, Ranks.Client.ICONS.length - 1)], 0, 0);
        g.pose().popPose();
        int tx = x0 + 45, w = x1 - 4 - tx;
        String clan = Ranks.Client.clan;
        g.drawString(font, font.plainSubstrByWidth((clan.isEmpty() ? "" : "[" + clan + "] ") + minecraft.getUser().getName(), w), tx, y0 + 17, WHITE, true);
        long inTier = t >= Ranks.TOP ? rr - (long) Ranks.TOP * Ranks.RR_PER_TIER : rr % Ranks.RR_PER_TIER;
        g.drawString(font, Ranks.name(t), tx, y0 + 28, 0xFF000000 | Ranks.color(t), true);
        String rrText = inTier + " rr";
        if (font.width(Ranks.name(t)) + font.width(rrText) + 6 <= w)
            g.drawString(font, rrText, x1 - 4 - font.width(rrText), y0 + 28, GREY, false);
        float fill = t >= Ranks.TOP ? 1 : inTier / (float) Ranks.RR_PER_TIER;
        g.fill(tx, y0 + 38, x1 - 4, y0 + 42, 0xFF05080B);
        int c = 0xFF000000 | Ranks.color(t);
        g.fillGradient(tx + 1, y0 + 39, tx + 1 + Math.round((x1 - 6 - tx) * Mth.clamp(fill, 0, 1)), y0 + 41, c, darken(c));
        String money = Bank.format(Compass.balance), kd = String.format("K/D %.2f", kills / (double) Math.max(1, deaths));
        g.drawString(font, money, tx, y0 + 45, GOLD, true);
        g.drawString(font, kd, x1 - 4 - font.width(kd), y0 + 45, GREY, false);
    }

    private static final int FEED_EVERY_S = 6;

    /** Lobby chat: other players' raids, newest at the bottom. About a third come from your online friends. */
    private void chat(GuiGraphics g, long now, int myTier) {
        int x0 = centerX0(), x1 = centerX1(), y0 = TOP + 58 + 6, y1 = height - PAD - 26 - 6;
        if (y1 - y0 < 30) return;
        window(g, x0, y0, x1, y1, "Lobby chat");
        int lines = (y1 - y0 - 16) / 10;
        List<Friend> friends = friendList();
        long sec = now / 1000, slot = sec / FEED_EVERY_S;
        int shown = 0;
        for (long s = slot; shown < lines && s > slot - 80; s--) {
            if (h01(s, 77) < 0.25) continue; // gaps, so it doesn't tick like a clock
            RandomSource r = RandomSource.create(s * 0x2545F491L);
            String who = null;
            if (r.nextFloat() < 0.35) {
                int i = r.nextInt(friends.size());
                if (online(friends.get(i), i, slotOf(i, s * FEED_EVERY_S / 60))) who = friends.get(i).name;
            }
            boolean friend = who != null;
            if (who == null) who = GamerTags.random(r);
            String tag = friend ? "[Friend] " : "[Live] ";
            int y = y1 - 12 - shown * 10, x = x0 + 4;
            g.drawString(font, tag, x, y, friend ? OK : 0xFFFFB347, false);
            x += font.width(tag);
            g.drawString(font, font.plainSubstrByWidth(who, x1 - 4 - x), x, y, friend ? 0xFFB8F0A8 : 0xFF8CC8FF, false);
            x += font.width(who) + 4;
            if (x < x1 - 20) g.drawString(font, font.plainSubstrByWidth(event(r, myTier), x1 - 4 - x), x, y, 0xFFD8DEE4, false);
            shown++;
        }
    }

    // ---- Made-up players ----

    /** Follows your clock: busiest around 21:00, quietest in the morning, a bit busier at weekends, never perfectly still. */
    private static int online(long now) {
        double h = localMinutes(now / 60000) / 60.0;
        double day = Math.pow((1 + Math.cos((h - 21) / 24 * Math.PI * 2)) / 2, 1.3);
        DayOfWeek dow = LocalDate.now().getDayOfWeek();
        double weekend = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY ? 1.15 : 1;
        double wobble = 1 + 0.03 * Math.sin(now / 410_000.0) + 0.01 * Math.sin(now / 37_000.0);
        return (int) ((2800 + 15500 * day) * weekend * wobble) + (int) (h01(now / 2000, 3) * 40);
    }

    private record Friend(String name, double peakHour, double activity, int tierOffset) {}

    private List<Friend> friendList() {
        RandomSource r = RandomSource.create(seed.getMostSignificantBits() ^ seed.getLeastSignificantBits() ^ 0x5EEDL);
        List<Friend> out = new ArrayList<>();
        for (int i = 0; i < FRIENDS; i++)
            out.add(new Friend(GamerTags.random(r), 14 + r.nextDouble() * 12, 0.45 + r.nextDouble() * 0.45, r.nextInt(7) - 3));
        return out;
    }

    private static final int SESSION_MIN = 40;

    /** Each friend's 40-minute sessions start at their own minute, so they don't all log off together. */
    private static int shift(int index) { return index * 17 % SESSION_MIN; }

    private static long slotOf(int index, long minute) { return (minute + shift(index)) / SESSION_MIN; }

    /** Minute this friend's slot starts. */
    private static long slotStart(int index, long slot) { return slot * SESSION_MIN - shift(index); }

    /** Online in this 40-minute slot? Likelier near their usual hour. */
    private static boolean online(Friend f, int index, long slot) {
        double h = localMinutes(slotStart(index, slot)) / 60.0;
        double near = Math.pow((1 + Math.cos((h - f.peakHour) / 24 * Math.PI * 2)) / 2, 2);
        return h01(slot, index * 131L + 7) < f.activity * (0.12 + 0.88 * near);
    }

    private static final int OFF = 0, LOBBY = 1, RAID = 2;

    private void friends(GuiGraphics g, long now, int myTier, int mouseX, int mouseY) {
        int x1 = width - PAD, x0 = x1 - rightW(), y0 = TOP, y1 = height - PAD;
        long min = now / 60000;
        List<Friend> list = friendList();
        int n = list.size();
        int[] state = new int[n];
        String[] status = new String[n];
        for (int i = 0; i < n; i++) {
            Friend f = list.get(i);
            long slot = slotOf(i, min);
            if (online(f, i, slot)) {
                int phase = (int) ((min - slotStart(i, slot) + i * 7) % 24);
                state[i] = phase < 18 ? RAID : LOBBY;
                status[i] = phase < 18 ? "In raid " + (phase + 1) + "m" : "In lobby";
            } else {
                status[i] = "Offline";
                for (int k = 1; k <= 72; k++) if (online(f, i, slot - k)) {
                    long ago = min - slotStart(i, slot - k + 1);
                    status[i] = ago < 60 ? ago + "m ago" : ago / 60 + "h ago";
                    break;
                }
            }
        }
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        java.util.Arrays.sort(order, Comparator.comparingInt((Integer i) -> -state[i]));
        long on = java.util.Arrays.stream(state).filter(s -> s != OFF).count();

        window(g, x0, y0, x1, y1, "Friends");
        String count = on + "/" + n;
        g.drawString(font, count, x1 - 4 - font.width(count), y0 + 2, GREY, true);
        int rows = Math.min(n, (y1 - y0 - 16) / 12);
        for (int row = 0; row < rows; row++) {
            int i = order[row], ry = y0 + 15 + row * 12;
            if (row % 2 == 1) g.fill(x0 + 1, ry - 1, x1 - 1, ry + 11, 0x18FFFFFF);
            int tier = Mth.clamp(myTier + list.get(i).tierOffset, 0, Ranks.TOP);
            int dot = state[i] == RAID ? BUSY : state[i] == LOBBY ? OK : 0xFF2A323A;
            g.fill(x0 + 4, ry + 1, x0 + 10, ry + 7, 0xFF000000);
            g.fill(x0 + 5, ry + 2, x0 + 9, ry + 6, dot);
            String name = font.plainSubstrByWidth(list.get(i).name, rightW() - 22 - font.width(status[i]));
            g.drawString(font, name, x0 + 14, ry, state[i] == OFF ? DIM : 0xFF000000 | Ranks.color(tier), state[i] != OFF);
            g.drawString(font, status[i], x1 - 4 - font.width(status[i]), ry, state[i] == OFF ? DIM : GREY, false);
            if (mouseX >= x0 && mouseX < x1 && mouseY >= ry - 1 && mouseY < ry + 11)
                g.renderTooltip(font, Component.literal(list.get(i).name + "  " + Ranks.name(tier)), mouseX, mouseY);
        }
    }

    /**
     * The one animated moment: a modal over the dimmed lobby with a segmented progress bar. While searching, a run of
     * lit blocks sweeps back and forth; when a raid is found every block lights green with a flash, then it joins.
     */
    private void matchmaking(GuiGraphics g, long now, int online) {
        g.fill(0, 0, width, height, 0x90000000);
        int w = 214, h = 74, x0 = width / 2 - w / 2, y0 = height / 2 - 46;
        window(g, x0, y0, x0 + w, y0 + h, "Matchmaking");
        boolean found = now >= foundAt;
        long secs = ((found ? foundAt : now) - searchStart) / 1000;
        String time = String.format("%d:%02d", secs / 60, secs % 60);
        g.drawString(font, found ? "Raid found" : "Searching for a raid in " + CHANNELS[channel], x0 + 8, y0 + 18, found ? OK : WHITE, true);
        g.drawString(font, time, x0 + w - 8 - font.width(time), y0 + 18, GREY, false);

        int segs = 20, sw = 9, bx = x0 + (w - segs * sw) / 2, by = y0 + 32;
        g.fill(bx - 2, by - 2, bx + segs * sw + 1, by + 9, 0xFF000000);
        int head = (int) ((now - searchStart) / 70 % ((segs - 4) * 2));
        if (head >= segs - 4) head = (segs - 4) * 2 - head; // bounce
        float flash = found ? 1 - Mth.clamp((now - foundAt) / 400f, 0, 1) : 0;
        for (int s = 0; s < segs; s++) {
            boolean lit = found || (s >= head && s < head + 4);
            int top = lit ? (found ? 0xFF8CF06A : 0xFF6FB6FF) : 0xFF1A2128, bottom = lit ? (found ? 0xFF2E8A1A : 0xFF1F5A9A) : 0xFF10161C;
            g.fillGradient(bx + s * sw, by, bx + s * sw + sw - 1, by + 7, top, bottom);
        }
        if (flash > 0) g.fill(bx - 2, by - 2, bx + segs * sw + 1, by + 9, ((int) (flash * 160) << 24) | 0xFFFFFF);

        String sub = found ? "Room #" + roomId + ", " + roomPlayers + " players" : String.format("%,d players searching", Math.round(online * 0.06));
        g.drawString(font, sub, x0 + 8, y0 + 46, GREY, false);
        if (found && now - foundAt > 700) g.drawString(font, "Joining...", x0 + w / 2 - font.width("Joining...") / 2, y0 + 60, WHITE, true);
    }

    private static String event(RandomSource r, int myTier) {
        return switch (r.nextInt(7)) {
            case 0 -> { int k = r.nextInt(10); yield k == 0 ? "extracted" : "extracted with " + k + (k == 1 ? " kill" : " kills"); }
            case 1 -> "ranked up to " + Ranks.name(Mth.clamp(myTier + r.nextInt(9) - 4, 1, Ranks.TOP));
            case 2 -> "killed a boss";
            case 3 -> "hit a " + (80 + r.nextInt(240)) + " m headshot";
            case 4 -> "was killed in a raid";
            case 5 -> "got a " + new String[]{"triple kill", "quad kill", "rampage"}[r.nextInt(3)];
            default -> { Clans.Clan c = Clans.random(r); yield "joined " + c.name() + " [" + c.tag() + "]"; }
        };
    }

    // ---- Helpers ----

    /** Text with a 1px black outline, the way old client logos were drawn. */
    private void outlined(GuiGraphics g, String s, int x, int y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {1, 1}}) g.drawString(font, s, d[0], d[1], 0xFF000000, false);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    private static int darken(int c) {
        return 0xFF000000 | (c >> 16 & 255) * 3 / 5 << 16 | (c >> 8 & 255) * 3 / 5 << 8 | (c & 255) * 3 / 5;
    }

    /** Minutes since local midnight for an epoch minute. */
    private static long localMinutes(long epochMinute) {
        int offset = ZoneId.systemDefault().getRules().getOffset(Instant.ofEpochSecond(epochMinute * 60)).getTotalSeconds() / 60;
        return Math.floorMod(epochMinute + offset, 1440);
    }

    /** Stable 0..1 hash of two numbers (SplitMix64). */
    private static double h01(long a, long b) {
        long z = a * 0x9E3779B97F4A7C15L + b;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return ((z ^ (z >>> 31)) >>> 11) * 0x1.0p-53;
    }

    /** Skin.button, plus an orange variant with bigger text for Find raid. */
    private static final class LobbyButton extends Button {
        private final boolean primary;

        LobbyButton(int x, int y, int w, int h, String label, boolean primary, OnPress press) {
            super(x, y, w, h, Component.literal(label), press, DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hot = isHoveredOrFocused();
            int x0 = getX(), y0 = getY(), x1 = x0 + width, y1 = y0 + height;
            Skin.button(g, x0, y0, x1, y1, primary ? ORANGE_TOP : STEEL_TOP, primary ? ORANGE_BOTTOM : STEEL_BOTTOM, hot);
            Font font = Minecraft.getInstance().font;
            String s = getMessage().getString();
            float scale = primary ? 1.5f : 1;
            g.pose().pushPose();
            g.pose().translate(x0 + width / 2f - font.width(s) * scale / 2, y0 + (height - 8 * scale) / 2 + 1, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, s, 0, 0, WHITE, true);
            g.pose().popPose();
        }
    }

    /** Full-screen career stats: the Tab card over the lobby backdrop. Esc or Back returns to the lobby. */
    private static final class Stats extends Screen {
        private final Lobby lobby;

        Stats(Lobby lobby) {
            super(Component.literal("Stats"));
            this.lobby = lobby;
        }

        @Override
        protected void init() {
            addRenderableWidget(new LobbyButton(width / 2 - 40, Math.min(height - 18, height / 2 + Career.height() / 2 + 4), 80, 16, "Back", false, b -> onClose()));
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Skin.backdrop(g, width, height);
            Career.draw(g, font, minecraft.getUser().getName(), 1f);
            super.render(g, mouseX, mouseY, partialTick);
        }

        @Override
        public void onClose() { minecraft.setScreen(lobby); }
    }
}
