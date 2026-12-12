package dev.deadzone;

import dev.deadzone.Faction.FactionView;
import dev.deadzone.Faction.RecruitView;
import dev.deadzone.Faction.Worker;
import dev.deadzone.FactionCatalog.Building;
import dev.deadzone.FactionCatalog.Deck;
import dev.deadzone.FactionCatalog.Output;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client: the faction desk. Roster (level up, let go), Recruits (hire) and Base (deck, buildings). The screen only
 * draws what the server last sent and sends one packet per click; the server checks everything (Faction.act).
 */
final class FactionScreen extends Screen {
    private static final int W = 560, H = 290, ROW = 22, ROWS = 8, TOP = 78, ORANGE = 0xE8B030, GREY = 0xFF9AA6B2;
    private static final String[] TABS = {"Roster", "Recruits", "Base"};
    private static final String[] JOBS = {"ammo", "quartermaster", "trader", "guard"};
    private static final String[] JOB_NAMES = {"Ammo maker", "Quartermaster", "Trader", "Guard"};
    private static final Pattern AMMO_ID = Pattern.compile("AmmoId:\"[^:\"]*:([^\"]+)\"");

    private FactionView view;
    private int tab, scroll;

    private FactionScreen(FactionView view) {
        super(Component.literal("Faction desk"));
        this.view = view;
    }

    /** Server sent the state: open the desk, or refresh it if it's already open. */
    static void onState(boolean open, FactionView v) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof FactionScreen s) s.update(v);
        else if (open) mc.setScreen(new FactionScreen(v));
    }

    private void update(FactionView v) {
        view = v;
        rebuild();
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override
    protected void init() { rebuild(); }

    private void send(String action, String id) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUtf(action).writeUtf(id);
        ClientPlayNetworking.send(Faction.ACT, buf);
    }

    private int rowCount() {
        return switch (tab) {
            case 0 -> view.data().workers.size();
            case 1 -> view.pool().size();
            default -> 1 + FactionCatalog.BUILDINGS.size();
        };
    }

    private void rebuild() {
        clearWidgets();
        int x = left(), y = top();
        for (int i = 0; i < TABS.length; i++) {
            int t = i;
            Button b = Button.builder(Component.literal(TABS[i]), btn -> { tab = t; scroll = 0; rebuild(); }).bounds(x + 10 + i * 84, y + 50, 80, 18).build();
            b.active = tab != i;
            addRenderableWidget(b);
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, rowCount() - ROWS));
        long bal = view.balance();
        var d = view.data();
        for (int r = 0; r < ROWS; r++) {
            int idx = scroll + r, by = y + TOP + r * ROW;
            if (idx >= rowCount()) break;
            if (tab == 0) {
                Worker w = d.workers.get(idx);
                long cost = FactionCatalog.levelCost(w);
                boolean max = w.level() >= FactionCatalog.maxLevel(d);
                if (!max) button(x + W - 166, by, 104, "Level " + Bank.format(cost), bal >= cost, () -> send("level", w.id()));
                button(x + W - 58, by, 50, "Let go", true, () -> send("fire", w.id()));
            } else if (tab == 1) {
                RecruitView rv = view.pool().get(idx);
                long cost = FactionCatalog.hireCost(rv.recruit());
                boolean room = d.workers.size() < FactionCatalog.slots(d);
                button(x + W - 118, by, 108, "Hire " + Bank.format(cost), bal >= cost && room, () -> send("hire", rv.recruit().id()));
            } else if (idx == 0) {
                Deck deck = FactionCatalog.canBuyDeck(d);
                if (deck != null) button(x + W - 118, by, 108, "Expand " + Bank.format(deck.price()), bal >= deck.price(), () -> send("deck", ""));
            } else {
                Building b = FactionCatalog.BUILDINGS.get(idx - 1);
                boolean owned = d.owned.contains(b.id());
                if (!owned) button(x + W - 118, by, 108, "Build " + Bank.format(b.price()), bal >= b.price() && FactionCatalog.canBuyBuilding(d, b.id()) == null, () -> send("building", b.id()));
            }
        }
    }

    private void button(int x, int y, int w, String label, boolean active, Runnable onClick) {
        Button b = Button.builder(Component.literal(label), btn -> onClick.run()).bounds(x, y, w, 18).build();
        b.active = active;
        addRenderableWidget(b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int before = scroll;
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, rowCount() - ROWS));
        if (scroll != before) rebuild();
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int x = left(), y = top();
        var d = view.data();
        g.fill(x, y, x + W, y + H, 0xF0101418);
        g.fill(x, y, x + W, y + 2, 0xFF000000 | ORANGE);
        g.drawString(font, "Faction desk", x + 10, y + 9, 0xFFFFFFFF, true);
        String bal = Bank.format(view.balance());
        g.drawString(font, bal, x + W - 10 - font.width(bal), y + 9, 0xFF000000 | ORANGE, true);

        double power = FactionCatalog.power(d);
        int place = FactionCatalog.placement(power, FactionCatalog.rivals(System.currentTimeMillis()));
        long wages = d.workers.stream().mapToLong(Worker::wage).sum();
        g.drawString(font, "Power " + power + ", ranked " + place + " of 21", x + 10, y + 24, 0xFFFFFFFF, true);
        g.drawString(font, "Workers " + d.workers.size() + "/" + FactionCatalog.slots(d) + "   Wages per raid " + Bank.format(wages) + "   Deck tier " + d.tier, x + 10, y + 35, GREY, true);

        // Column headings and rows.
        int hy = y + TOP - 10;
        if (tab == 0) {
            heading(g, x, hy, new String[]{"Name", "Job", "Rank", "Lv", "Loyalty", "Wage", "Makes"}, new int[]{10, 112, 190, 252, 280, 322, 362});
            for (int r = 0; r < ROWS && scroll + r < d.workers.size(); r++) {
                Worker w = d.workers.get(scroll + r);
                int ry = y + TOP + r * ROW + 5;
                g.drawString(font, font.plainSubstrByWidth(w.name() + " [" + w.clan() + "]", 98), x + 10, ry, 0xFFFFFFFF, true);
                g.drawString(font, jobName(w.job()), x + 112, ry, GREY, true);
                g.drawString(font, rank(w.rankTier()), x + 190, ry, 0xFFFFFFFF, true);
                g.drawString(font, w.level() + "/" + FactionCatalog.maxLevel(d), x + 252, ry, 0xFFFFFFFF, true);
                g.drawString(font, Integer.toString(w.loyalty()), x + 284, ry, w.loyalty() < 30 ? 0xFFFFB347 : GREY, true);
                g.drawString(font, Bank.format(w.wage()), x + 322, ry, 0xFF000000 | ORANGE, true);
                g.drawString(font, font.plainSubstrByWidth(makes(new Output(w.item(), w.nbt(), w.count())), 42), x + 362, ry, GREY, true);
            }
            if (d.workers.isEmpty()) g.drawString(font, "Nobody yet. Hire someone in Recruits.", x + 10, y + TOP + 6, GREY, true);
        } else if (tab == 1) {
            heading(g, x, hy, new String[]{"Name", "Job", "Rank", "Wage per raid", "Makes"}, new int[]{10, 112, 190, 252, 340});
            for (int r = 0; r < ROWS && scroll + r < view.pool().size(); r++) {
                RecruitView rv = view.pool().get(scroll + r);
                int ry = y + TOP + r * ROW + 5;
                g.drawString(font, font.plainSubstrByWidth(rv.recruit().name() + " [" + rv.recruit().clan() + "]", 98), x + 10, ry, 0xFFFFFFFF, true);
                g.drawString(font, jobName(rv.recruit().job()), x + 112, ry, GREY, true);
                g.drawString(font, rank(rv.recruit().rankTier()), x + 190, ry, 0xFFFFFFFF, true);
                g.drawString(font, Bank.format(FactionCatalog.wageFor(rv.recruit().rankTier(), 1)), x + 252, ry, 0xFF000000 | ORANGE, true);
                g.drawString(font, font.plainSubstrByWidth(makes(rv.output()), 100), x + 340, ry, GREY, true);
            }
            if (d.workers.size() >= FactionCatalog.slots(d)) g.drawString(font, "Your base is full. Expand the deck or build barracks.", x + 10, y + H - 22, 0xFFFFB347, true);
        } else {
            for (int r = 0; r < ROWS && scroll + r < rowCount(); r++) {
                int idx = scroll + r, ry = y + TOP + r * ROW + 5;
                if (idx == 0) {
                    Deck deck = FactionCatalog.canBuyDeck(d);
                    String text = deck == null ? "The deck is as big as it gets (97 x 97)." : "Next deck: " + (deck.half() * 2 + 1) + " x " + (deck.half() * 2 + 1) + ", " + deck.slots() + " worker slots";
                    g.drawString(font, text, x + 10, ry, 0xFFFFFFFF, true);
                } else {
                    Building b = FactionCatalog.BUILDINGS.get(idx - 1);
                    boolean owned = d.owned.contains(b.id());
                    g.drawString(font, b.name(), x + 10, ry, owned ? 0xFF7AD85A : 0xFFFFFFFF, true);
                    String why = owned ? "Built" : FactionCatalog.canBuyBuilding(d, b.id());
                    g.drawString(font, font.plainSubstrByWidth(why != null ? why : b.does(), 330), x + 112, ry, owned ? 0xFF7AD85A : GREY, true);
                }
            }
            var top = FactionCatalog.rivals(System.currentTimeMillis()).stream().limit(5).map(r -> r.clan() + " " + r.power()).toList();
            g.drawString(font, "Strongest: " + String.join("   ", top), x + 10, y + H - 22, GREY, true);
        }
        if (rowCount() > ROWS) g.drawString(font, "Scroll for more", x + W - 10 - font.width("Scroll for more"), y + H - 12, 0xFF5C6670, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void heading(GuiGraphics g, int x, int y, String[] names, int[] at) {
        for (int i = 0; i < names.length; i++) g.drawString(font, names[i], x + at[i], y, 0xFF5C6670, false);
    }

    private static String jobName(String job) {
        for (int i = 0; i < JOBS.length; i++) if (JOBS[i].equals(job)) return JOB_NAMES[i];
        return job;
    }

    /** Rank tier 1 to 19 as Copper 1 ... Netherite, like the rest of the game. */
    private static String rank(int tier) {
        String[] groups = {"Copper", "Iron", "Gold", "Redstone", "Emerald", "Diamond"};
        int t = tier - 1;
        return t >= 18 ? "Netherite" : groups[t / 3] + " " + (t % 3 + 1);
    }

    /** "9mm x30", "diamond x2", or "nothing". */
    private static String makes(Output o) {
        if (o.count() <= 0 || o.item().isEmpty()) return "nothing";
        Matcher m = AMMO_ID.matcher(o.nbt());
        String name = m.find() ? m.group(1) : o.item().substring(o.item().indexOf(':') + 1);
        return name.replace('_', ' ') + " x" + o.count();
    }

}
