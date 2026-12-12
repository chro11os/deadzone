package dev.deadzone;

import dev.deadzone.FactionCatalog.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Your faction: hired workers who cost a wage every raid and make items, plus the base's deck tier and buildings.
 * Lives in config/deadzone/faction.dat (via Profile). The market app hires, levels, expands and buys buildings while no
 * world is open; the game charges wages, hands out output, moves loyalty and builds the base.
 */
final class Faction {

    record Worker(String id, String name, String clan, String job, int rankTier, int level, int loyalty, long wage,
                  String item, String nbt, int count, boolean paid) {
        Worker withLoyalty(int v) { return new Worker(id, name, clan, job, rankTier, level, v, wage, item, nbt, count, paid); }
        Worker withPaid(boolean v) { return new Worker(id, name, clan, job, rankTier, level, loyalty, wage, item, nbt, count, v); }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("id", id); t.putString("name", name); t.putString("clan", clan); t.putString("job", job);
            t.putInt("rankTier", rankTier); t.putInt("level", level); t.putInt("loyalty", loyalty);
            t.putLong("wage", wage); t.putString("item", item); t.putString("nbt", nbt); t.putInt("count", count); t.putBoolean("paid", paid);
            return t;
        }

        static Worker load(CompoundTag t) {
            return new Worker(t.getString("id"), t.getString("name"), t.getString("clan"), t.getString("job"),
                    t.getInt("rankTier"), Math.max(1, t.getInt("level")), t.getInt("loyalty"), t.getLong("wage"),
                    t.getString("item"), t.getString("nbt"), t.getInt("count"), t.getBoolean("paid"));
        }
    }

    static final class Data extends SavedData {
        int tier;           // deck tier bought (app)
        int built;          // deck tier already built in the world (game)
        long raids;         // raids deployed (game)
        long settled;       // raids the app has already settled the traders for (app; kept so a save here never drops it)
        final List<String> owned = new ArrayList<>();   // building ids bought (app)
        final List<String> placed = new ArrayList<>();  // building ids already placed (game)
        final List<Worker> workers = new ArrayList<>();
        final List<FactionRules.ItemCount> pending = new ArrayList<>(); // output waiting to be handed over

        static Data get(MinecraftServer server) {
            return Profile.get("faction", Data::load, Data::new);
        }

        /** Missing keys mean defaults, so an older or hand-edited file never throws. */
        static Data load(CompoundTag tag) {
            Data d = new Data();
            d.tier = tag.getInt("tier");
            d.built = tag.getInt("built");
            d.raids = tag.getLong("raids");
            d.settled = tag.getLong("settled");
            for (Tag s : tag.getList("owned", Tag.TAG_STRING)) d.owned.add(s.getAsString());
            for (Tag s : tag.getList("placed", Tag.TAG_STRING)) d.placed.add(s.getAsString());
            for (Tag w : tag.getList("workers", Tag.TAG_COMPOUND)) d.workers.add(Worker.load((CompoundTag) w));
            for (Tag p : tag.getList("pending", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) p;
                d.pending.add(new FactionRules.ItemCount(c.getString("item"), c.getString("nbt"), c.getInt("count")));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putInt("tier", tier);
            tag.putInt("built", built);
            tag.putLong("raids", raids);
            tag.putLong("settled", settled);
            ListTag o = new ListTag(), pl = new ListTag(), ws = new ListTag(), pe = new ListTag();
            owned.forEach(s -> o.add(StringTag.valueOf(s)));
            placed.forEach(s -> pl.add(StringTag.valueOf(s)));
            workers.forEach(w -> ws.add(w.save()));
            for (FactionRules.ItemCount i : pending) {
                CompoundTag c = new CompoundTag();
                c.putString("item", i.item());
                c.putString("nbt", i.nbt());
                c.putInt("count", i.count());
                pe.add(c);
            }
            tag.put("owned", o); tag.put("placed", pl); tag.put("workers", ws); tag.put("pending", pe);
            return tag;
        }
    }

    // ---- Raid hooks ----

    /** At deploy, next to the raid fee: pays every worker the wage it can afford and moves loyalty. */
    static void charge(ServerPlayer p) {
        Data d = Data.get(p.server);
        d.raids++;
        d.setDirty();
        if (d.workers.isEmpty()) return;
        FactionRules.Settlement s = FactionRules.settle(d.workers, Bank.balance(p));
        List<Worker> left = s.workers();
        for (Worker w : d.workers)
            if (left.stream().noneMatch(x -> x.id().equals(w.id())))
                p.sendSystemMessage(Component.translatable("deadzone.faction.quit", w.name()).withStyle(ChatFormatting.RED));
        d.workers.clear();
        d.workers.addAll(left);
        if (s.charged() > 0) {
            Bank.add(p, -s.charged());
            p.sendSystemMessage(Component.translatable("deadzone.faction.wages", Bank.format(s.charged())).withStyle(ChatFormatting.GOLD));
        }
        for (Worker w : left)
            if (!w.paid()) p.sendSystemMessage(Component.translatable("deadzone.faction.unpaid", w.name()).withStyle(ChatFormatting.RED));
        long net = 0; // traders win or lose up to 25% of their wage each raid; a loss never takes more than you have
        for (Worker w : left) if (w.paid() && w.job().equals("trader")) net += FactionCatalog.traderNet(w, d.raids);
        net = Math.max(net, -Bank.balance(p));
        if (net != 0) {
            Bank.add(p, net);
            p.sendSystemMessage(Component.translatable(net > 0 ? "deadzone.faction.trade_win" : "deadzone.faction.trade_loss", Bank.format(Math.abs(net)))
                    .withStyle(net > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }

    // ---- The faction desk ----

    static final ResourceLocation STATE = new ResourceLocation(Deadzone.MODID, "faction_state");
    static final ResourceLocation ACT = new ResourceLocation(Deadzone.MODID, "faction_act");

    record Result(String error, long cost) {
        static Result fail(String why) { return new Result(why, 0); }
    }

    /**
     * One desk action (hire, level, fire, deck, building) on the faction. Checks everything first, so a refused action
     * changes nothing. Returns what it costs; the caller takes the money.
     */
    static Result apply(Data d, long balance, String action, String id, List<Recruit> pool, List<ShopItem> ammo, List<ShopItem> mats) {
        switch (action) {
            case "hire" -> {
                Recruit r = pool.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
                if (r == null) return Result.fail("That recruit has moved on.");
                String why = FactionCatalog.canHire(d, r);
                if (why != null) return Result.fail(why);
                long cost = FactionCatalog.hireCost(r);
                if (balance < cost) return Result.fail("Not enough money.");
                Output o = FactionCatalog.outputFor(r.job(), r.rankTier(), 1, ammo, mats, r.id(), d.owned.contains("workshop"));
                d.workers.add(new Worker(r.id(), r.name(), r.clan(), r.job(), r.rankTier(), 1, 60, FactionCatalog.wageFor(r.rankTier(), 1), o.item(), o.nbt(), o.count(), false));
                return new Result(null, cost);
            }
            case "level" -> {
                int i = indexOf(d, id);
                if (i < 0) return Result.fail("No such worker.");
                Worker w = d.workers.get(i);
                if (w.level() >= FactionCatalog.maxLevel(d)) return Result.fail("Already at the top level.");
                long cost = FactionCatalog.levelCost(w);
                if (balance < cost) return Result.fail("Not enough money.");
                int level = w.level() + 1;
                Output o = FactionCatalog.outputFor(w.job(), w.rankTier(), level, ammo, mats, w.id(), d.owned.contains("workshop"));
                d.workers.set(i, new Worker(w.id(), w.name(), w.clan(), w.job(), w.rankTier(), level, w.loyalty(), FactionCatalog.wageFor(w.rankTier(), level), o.item(), o.nbt(), o.count(), w.paid()));
                return new Result(null, cost);
            }
            case "fire" -> {
                int i = indexOf(d, id);
                if (i < 0) return Result.fail("No such worker.");
                d.workers.remove(i);
                return new Result(null, 0);
            }
            case "deck" -> {
                Deck deck = FactionCatalog.canBuyDeck(d);
                if (deck == null) return Result.fail("The deck is as big as it gets.");
                if (balance < deck.price()) return Result.fail("Not enough money.");
                d.tier = deck.tier();
                return new Result(null, deck.price());
            }
            case "building" -> {
                String why = FactionCatalog.canBuyBuilding(d, id);
                if (why != null) return Result.fail(why);
                Building b = FactionCatalog.BUILDINGS.stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
                if (balance < b.price()) return Result.fail("Not enough money.");
                d.owned.add(id);
                if (id.equals("workshop")) d.workers.replaceAll(w -> { // the workshop lifts every worker's output
                    Output o = FactionCatalog.outputFor(w.job(), w.rankTier(), w.level(), ammo, mats, w.id(), true);
                    return new Worker(w.id(), w.name(), w.clan(), w.job(), w.rankTier(), w.level(), w.loyalty(), w.wage(), o.item(), o.nbt(), o.count(), w.paid());
                });
                return new Result(null, b.price());
            }
            default -> { return Result.fail("Unknown action."); }
        }
    }

    private static int indexOf(Data d, String id) {
        for (int i = 0; i < d.workers.size(); i++) if (d.workers.get(i).id().equals(id)) return i;
        return -1;
    }

    record RecruitView(Recruit recruit, Output output) {}

    /** Everything the screen draws: your balance, the faction file, and this week's recruits with what each would make. */
    record FactionView(long balance, Data data, List<RecruitView> pool) {
        void write(FriendlyByteBuf buf) {
            buf.writeLong(balance);
            buf.writeNbt(data.save(new CompoundTag()));
            buf.writeVarInt(pool.size());
            for (RecruitView v : pool) {
                Recruit r = v.recruit();
                buf.writeUtf(r.id()).writeUtf(r.name()).writeUtf(r.clan()).writeUtf(r.job()).writeVarInt(r.rankTier());
                buf.writeUtf(v.output().item()).writeUtf(v.output().nbt(), 32767).writeVarInt(v.output().count());
            }
        }

        static FactionView read(FriendlyByteBuf buf) {
            long balance = buf.readLong();
            Data d = Data.load(buf.readNbt());
            List<RecruitView> pool = new ArrayList<>();
            for (int n = buf.readVarInt(); n > 0; n--) {
                Recruit r = new Recruit(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readVarInt());
                pool.add(new RecruitView(r, new Output(buf.readUtf(), buf.readUtf(32767), buf.readVarInt())));
            }
            return new FactionView(balance, d, pool);
        }
    }

    static FactionView view(Data d, long balance, List<Recruit> pool, List<ShopItem> ammo, List<ShopItem> mats) {
        List<RecruitView> open = new ArrayList<>();
        for (Recruit r : pool) {
            if (d.workers.stream().anyMatch(w -> w.id().equals(r.id()))) continue;
            open.add(new RecruitView(r, FactionCatalog.outputFor(r.job(), r.rankTier(), 1, ammo, mats, r.id(), d.owned.contains("workshop"))));
        }
        return new FactionView(balance, d, open);
    }

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ACT, (server, p, handler, buf, sender) -> {
            String action = buf.readUtf(16), id = buf.readUtf(64);
            server.execute(() -> act(p, action, id));
        });
    }

    /** Only at your base, never in a raid (same rule as the roulette table). */
    private static boolean allowed(ServerPlayer p) {
        if (Extraction.inRaid(p)) return false;
        return Config.SAFE_ZONE_RADIUS.get() <= 0 || Extraction.inSafeZone(p, p.blockPosition());
    }

    static void open(ServerPlayer p) {
        if (!allowed(p)) {
            p.displayClientMessage(Component.literal("The faction desk only works at your base").withStyle(ChatFormatting.RED), true);
            return;
        }
        send(p, true);
    }

    static void act(ServerPlayer p, String action, String id) {
        if (!allowed(p)) return;
        Data d = Data.get(p.server);
        Result r = apply(d, Bank.balance(p), action, id, FactionCatalog.pool(FactionCatalog.currentWeek(System.currentTimeMillis())), Shop.ammoItems(), Shop.materialItems());
        if (r.error() != null) {
            p.displayClientMessage(Component.literal(r.error()).withStyle(ChatFormatting.RED), true);
        } else {
            if (r.cost() > 0) Bank.add(p, -r.cost());
            d.setDirty();
            Base.refresh(p.server); // a new deck tier, building or worker station appears now
        }
        send(p, false);
    }

    private static void send(ServerPlayer p, boolean open) {
        if (!ServerPlayNetworking.canSend(p, STATE)) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeBoolean(open);
        view(Data.get(p.server), Bank.balance(p), FactionCatalog.pool(FactionCatalog.currentWeek(System.currentTimeMillis())), Shop.ammoItems(), Shop.materialItems()).write(buf);
        ServerPlayNetworking.send(p, STATE, buf);
    }

    static final class DeskBlock extends Block {
        DeskBlock(Properties props) { super(props); }

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player instanceof ServerPlayer p) open(p);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** Raid over (extracted or dead): what the paid workers made goes to `pending`, and the paid flags reset. */
    static void collect(ServerPlayer p) {
        Data d = Data.get(p.server);
        if (d.workers.isEmpty()) return;
        d.pending.addAll(FactionRules.output(d.workers));
        d.workers.replaceAll(w -> w.withPaid(false));
        d.setDirty();
    }

    /** Hands out `pending` (dropped at your feet if full). Cleared and saved first, so a crash can't hand it out twice. */
    static void deliver(ServerPlayer p) {
        Data d = Data.get(p.server);
        if (d.pending.isEmpty()) return;
        List<FactionRules.ItemCount> list = new ArrayList<>(d.pending);
        d.pending.clear();
        d.setDirty();
        int n = 0;
        for (FactionRules.ItemCount i : list) {
            Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(i.item()));
            if (item == Items.AIR) continue; // that mod isn't installed
            ItemStack s = new ItemStack(item, i.count());
            if (!i.nbt().isEmpty()) {
                try { s.setTag(net.minecraft.nbt.TagParser.parseTag(i.nbt())); }
                catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) { continue; }
            }
            if (!p.getInventory().add(s)) p.drop(s, false);
            n++;
        }
        if (n > 0) p.sendSystemMessage(Component.translatable("deadzone.faction.output", n).withStyle(ChatFormatting.GOLD));
    }

    private Faction() {}
}
