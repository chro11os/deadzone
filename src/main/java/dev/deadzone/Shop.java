package dev.deadzone;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The base shop: a block that opens a 6-row chest screen. Click an item to buy it with your balance;
 * shift-click something in your own inventory to sell it. Only works inside your base's safe zone.
 * Stock and prices come from config/deadzone/shop.json (copied from shop_default.json, built by tools/gen-shop.ts).
 */
final class Shop {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String[] TIER_NAMES = {"uncommon", "rare", "epic", "legendary"};
    private static final ChatFormatting[] TIER_COLORS = {ChatFormatting.GREEN, ChatFormatting.BLUE, ChatFormatting.DARK_PURPLE, ChatFormatting.GOLD};

    /** A kit's `contents` are what you get instead of `stack`, which is then only its icon. */
    record Entry(ItemStack stack, long price, List<ItemStack> contents) {
        Entry(ItemStack stack, long price) { this(stack, price, null); }
    }

    private static final List<List<Entry>> GUNS = new ArrayList<>(); // by tier
    private static final List<Entry> AMMO_MEDS = new ArrayList<>(), ARMOR = new ArrayList<>(), MATERIALS = new ArrayList<>(), KITS = new ArrayList<>(), ATTACHMENTS = new ArrayList<>(), BUILDS = new ArrayList<>();
    /** What one item of each kind sells for, keyed by sellKey. */
    private static final Map<String, Double> SELL = new HashMap<>();
    /** The shop entry for each item it sells, keyed by sellKey. Used to rebuy a lost loadout at today's prices. */
    private static final Map<String, Entry> BUY = new HashMap<>();
    private static double sellRatio = 0.4;
    private static int cashValue = 10;

    static int cashValue() { return cashValue; }

    static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> load());
        // Dying in a raid leaves your gear where you fell, so remember what it was (anything the shop sells) to offer it back at base.
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p && Extraction.inRaid(p)) rememberLoadout(p);
            return true;
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> deliver(handler.player)));
    }

    // ---- Last loadout ----

    /** Item kind (sellKey) to count, from the player's last death in a raid. Saved in the profile so it survives quitting. */
    static final class Loadouts extends net.minecraft.world.level.saveddata.SavedData {
        final Map<java.util.UUID, Map<String, Integer>> lost = new HashMap<>();

        static Loadouts get() { return Profile.get("loadouts", Loadouts::load, Loadouts::new); }

        static Loadouts load(CompoundTag tag) {
            Loadouts d = new Loadouts();
            for (String id : tag.getAllKeys()) {
                Map<String, Integer> items = new java.util.LinkedHashMap<>();
                CompoundTag t = tag.getCompound(id);
                for (String k : t.getAllKeys()) items.put(k, t.getInt(k));
                d.lost.put(java.util.UUID.fromString(id), items);
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            lost.forEach((id, items) -> {
                CompoundTag t = new CompoundTag();
                items.forEach(t::putInt);
                tag.put(id.toString(), t);
            });
            return tag;
        }
    }

    private static void rememberLoadout(ServerPlayer p) {
        Map<String, Integer> items = new java.util.LinkedHashMap<>();
        Inventory inv = p.getInventory();
        for (List<ItemStack> part : List.of(inv.items, inv.armor, inv.offhand))
            for (ItemStack s : part) if (!s.isEmpty() && BUY.containsKey(sellKey(s))) items.merge(sellKey(s), s.getCount(), Integer::sum);
        if (items.isEmpty()) return; // died with nothing worth rebuying: keep the last offer
        Loadouts d = Loadouts.get();
        d.lost.put(p.getUUID(), items);
        d.setDirty();
    }

    /** Full shop price of a stack of this kind. */
    private static long buyPrice(String key, int count) {
        Entry e = BUY.get(key);
        return e == null ? 0 : (long) Math.ceil((double) e.price() * count / e.stack().getCount());
    }

    // ---- Price list ----

    private static void load() {
        GUNS.clear(); AMMO_MEDS.clear(); ARMOR.clear(); MATERIALS.clear(); KITS.clear(); ATTACHMENTS.clear(); BUILDS.clear(); SELL.clear(); BUY.clear();
        Path file = FabricLoader.getInstance().getConfigDir().resolve("deadzone/shop.json");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                try (InputStream in = Shop.class.getResourceAsStream("/deadzone/shop_default.json")) {
                    Files.copy(in, file);
                }
            }
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            sellRatio = root.get("sellRatio").getAsDouble();
            cashValue = root.get("cashValue").getAsInt();
            JsonObject guns = root.getAsJsonObject("guns");
            for (String tier : TIER_NAMES) GUNS.add(entries(guns.getAsJsonArray(tier)));
            AMMO_MEDS.addAll(entries(root.getAsJsonArray("ammoMeds")));
            ARMOR.addAll(entries(root.getAsJsonArray("armor")));
            MATERIALS.addAll(entries(root.getAsJsonArray("materials")));
            if (root.has("kits")) for (JsonElement el : root.getAsJsonArray("kits")) kit(el.getAsJsonObject());
            if (root.has("builds")) BUILDS.addAll(entries(root.getAsJsonArray("builds"))); // after guns: a plain gun keeps its own buy-back price
            if (root.has("attachments")) ATTACHMENTS.addAll(entries(root.getAsJsonArray("attachments")));
            // Market-app-only stock: no tab here, but entries() records its sell price so the shop buys it back.
            if (root.has("gear")) entries(root.getAsJsonArray("gear"));
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Couldn't load {}; the shop will be empty", file, e);
            while (GUNS.size() < TIER_NAMES.length) GUNS.add(List.of());
        }
    }

    /** The ammo and materials the faction's workers can make, as plain values. */
    static List<FactionCatalog.ShopItem> ammoItems() { return items(AMMO_MEDS); }
    static List<FactionCatalog.ShopItem> materialItems() { return items(MATERIALS); }

    private static List<FactionCatalog.ShopItem> items(List<Entry> list) {
        List<FactionCatalog.ShopItem> out = new ArrayList<>();
        for (Entry e : list)
            out.add(new FactionCatalog.ShopItem(BuiltInRegistries.ITEM.getKey(e.stack().getItem()).toString(),
                    e.stack().getTag() == null ? "" : e.stack().getTag().toString(), e.stack().getCount(), (int) e.price()));
        return out;
    }

    /**
     * Market app purchases and case drops: config/deadzone/deliveries.json, a list of {item, count, nbt?} like shop
     * entries. Given on join (dropped at your feet if full). The file goes first, so a crash can't hand them out twice.
     */
    private static void deliver(ServerPlayer p) {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("deadzone/deliveries.json");
        if (Files.notExists(file)) return;
        JsonArray list;
        try {
            list = JsonParser.parseString(Files.readString(file)).getAsJsonArray();
            Files.delete(file);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Couldn't read {}", file, e);
            return;
        }
        int n = 0;
        for (JsonElement el : list) {
            ItemStack s = stack(el.getAsJsonObject());
            if (s == null) continue;
            if (!p.getInventory().add(s)) p.drop(s, false);
            n++;
        }
        if (n > 0) p.sendSystemMessage(Component.literal("Market delivery: " + n + (n == 1 ? " item" : " items") + " added to your inventory.").withStyle(ChatFormatting.GOLD));
    }

    /** {item, count, nbt?} -> stack, or null if the mod is missing or the nbt is bad. */
    private static ItemStack stack(JsonObject o) {
        Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(o.get("item").getAsString()));
        if (item == Items.AIR) return null; // that mod isn't installed
        ItemStack stack = new ItemStack(item, o.get("count").getAsInt());
        if (o.has("nbt")) {
            try {
                stack.setTag(TagParser.parseTag(o.get("nbt").getAsString()));
            } catch (CommandSyntaxException e) {
                LOGGER.warn("Bad nbt in shop entry {}: {}", o, e.getMessage());
                return null;
            }
        }
        return stack;
    }

    /** A kit with any part missing is skipped whole, so you never pay for half a loadout. Kits don't set sell prices. */
    private static void kit(JsonObject o) {
        List<ItemStack> contents = new ArrayList<>();
        for (JsonElement el : o.getAsJsonArray("items")) {
            ItemStack s = stack(el.getAsJsonObject());
            if (s == null) { LOGGER.warn("Skipping shop kit {}: missing item", o.get("name")); return; }
            contents.add(s);
        }
        if (contents.isEmpty()) return;
        ItemStack icon = contents.get(0).copyWithCount(1);
        icon.setHoverName(Component.literal(o.get("name").getAsString()).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.YELLOW)));
        KITS.add(new Entry(icon, o.get("price").getAsLong(), contents));
    }

    private static List<Entry> entries(JsonArray array) {
        List<Entry> out = new ArrayList<>();
        for (JsonElement el : array) {
            JsonObject o = el.getAsJsonObject();
            ItemStack stack = stack(o);
            if (stack == null) continue;
            long price = o.get("price").getAsLong();
            out.add(new Entry(stack, price));
            SELL.putIfAbsent(sellKey(stack), (double) price / stack.getCount());
            BUY.putIfAbsent(sellKey(stack), new Entry(stack, price));
        }
        return out;
    }

    /** TACZ uses one item for every gun, attachment, ammo, workbench and ammo box, told apart by these tags (first found wins). */
    private static final String[] VARIANT_TAGS = {"GunId", "AttachmentId", "BlockId", "Level", "AmmoId"};

    private static String sellKey(ItemStack s) {
        CompoundTag tag = s.getTag();
        String variant = "";
        if (tag != null) for (String k : VARIANT_TAGS) if (tag.contains(k)) { variant = tag.get(k).getAsString(); break; }
        return BuiltInRegistries.ITEM.getKey(s.getItem()) + "|" + variant;
    }

    static long sellPrice(ItemStack s) {
        Double unit = SELL.get(sellKey(s));
        return unit == null ? 0 : (long) Math.floor(unit * sellRatio * s.getCount());
    }

    // ---- Block ----

    static final class ShopBlock extends Block {
        ShopBlock(Properties props) { super(props); }

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
            if (Config.SAFE_ZONE_RADIUS.get() > 0 && !Extraction.inSafeZone(p, pos)) {
                p.displayClientMessage(Component.translatable("deadzone.shop.not_base").withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, (ServerPlayer) pl, pos), Component.translatable("block.deadzone.shop")));
            return InteractionResult.CONSUME;
        }
    }

    // ---- Screen ----

    /** A vanilla 6-row chest screen, so the client needs nothing new. Every click is handled here on the server. */
    static final class Menu extends ChestMenu {
        private static final int TOP = 54, TAB_ROW = 45, BALANCE_SLOT = 53, REBUY_SLOT = 51, PAGE_SLOT = 52;
        private static final String[] TABS = {"guns", "ammo_meds", "armor", "materials", "kits", "attachments"};
        private static final Item[] TAB_ICONS = {Items.CROSSBOW, Items.ARROW, Items.IRON_CHESTPLATE, Items.IRON_INGOT, Items.CHEST, Items.SPYGLASS};

        private final ServerPlayer player;
        private final BlockPos pos;
        private final SimpleContainer view;
        private final Entry[] shown = new Entry[TAB_ROW];
        private int tab, page;

        Menu(int id, Inventory inv, ServerPlayer player, BlockPos pos) {
            this(id, inv, player, pos, new SimpleContainer(TOP));
        }

        private Menu(int id, Inventory inv, ServerPlayer player, BlockPos pos, SimpleContainer view) {
            super(MenuType.GENERIC_9x6, id, inv, view, 6);
            this.player = player;
            this.pos = pos;
            this.view = view;
            render();
        }

        private void render() {
            for (int i = 0; i < TOP; i++) view.setItem(i, ItemStack.EMPTY);
            java.util.Arrays.fill(shown, null);
            List<Entry> list = list();
            int from = page * TAB_ROW;
            for (int i = 0; i < Math.min(TAB_ROW, list.size() - from); i++) {
                Entry e = list.get(from + i);
                show(i, e, tab == 0 ? TIER_COLORS[tierOf(e)] : null);
            }
            for (int i = 0; i < TABS.length; i++) {
                ItemStack icon = new ItemStack(TAB_ICONS[i]);
                ChatFormatting color = i == tab ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
                icon.setHoverName(Component.translatable("deadzone.shop.tab." + TABS[i]).withStyle(s -> s.withItalic(false).withColor(color)));
                view.setItem(TAB_ROW + i, icon);
            }
            for (int i = TAB_ROW + TABS.length; i < BALANCE_SLOT; i++)
                view.setItem(i, new ItemStack(Items.GRAY_STAINED_GLASS_PANE).setHoverName(Component.literal(" ")));
            if (list.size() > TAB_ROW) { // one button, wraps to the first page
                ItemStack next = new ItemStack(Items.ARROW);
                next.setHoverName(Component.translatable("deadzone.shop.next_page", page + 1, pages(list)).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.YELLOW)));
                view.setItem(PAGE_SLOT, next);
            }
            Map<String, Integer> lost = Loadouts.get().lost.get(player.getUUID());
            if (lost != null && !lost.isEmpty()) {
                long total = 0;
                List<Component> lines = new ArrayList<>();
                for (Map.Entry<String, Integer> l : lost.entrySet()) {
                    Entry e = BUY.get(l.getKey());
                    if (e == null) continue;
                    total += buyPrice(l.getKey(), l.getValue());
                    if (lines.size() < 12) lines.add(Component.literal(l.getValue() + "x ").append(e.stack().getHoverName()).withStyle(ChatFormatting.GRAY));
                }
                if (lost.size() > 12) lines.add(Component.literal("and " + (lost.size() - 12) + " more").withStyle(ChatFormatting.GRAY));
                lines.add(0, Component.translatable("deadzone.shop.rebuy_cost", Bank.format(total)).withStyle(ChatFormatting.GOLD));
                lines.add(1, Component.translatable("deadzone.shop.rebuy_note").withStyle(ChatFormatting.GRAY));
                ItemStack rebuy = new ItemStack(Items.ENDER_CHEST);
                rebuy.setHoverName(Component.translatable("deadzone.shop.rebuy").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.YELLOW)));
                lore(rebuy, lines.toArray(Component[]::new));
                view.setItem(REBUY_SLOT, rebuy);
            }
            ItemStack balance = new ItemStack(Items.GOLD_INGOT);
            balance.setHoverName(Component.translatable("deadzone.shop.balance", Bank.format(Bank.balance(player))).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
            lore(balance, Component.translatable("deadzone.shop.how_to_sell").withStyle(ChatFormatting.GRAY));
            view.setItem(BALANCE_SLOT, balance);
            broadcastChanges();
        }

        private static int pages(List<Entry> list) { return (list.size() + TAB_ROW - 1) / TAB_ROW; }

        /** What the current tab sells. Guns are every gun, cheapest tier first; kits are followed by the prebuilt guns. */
        private List<Entry> list() {
            if (tab == 0) { List<Entry> all = new ArrayList<>(); GUNS.forEach(all::addAll); return all; }
            if (tab == 4) { List<Entry> all = new ArrayList<>(KITS); all.addAll(BUILDS); return all; }
            return tab == 1 ? AMMO_MEDS : tab == 2 ? ARMOR : tab == 3 ? MATERIALS : ATTACHMENTS;
        }

        private static int tierOf(Entry e) {
            for (int t = 0; t < GUNS.size(); t++) if (GUNS.get(t).contains(e)) return t;
            return 0;
        }

        private void show(int slot, Entry e, ChatFormatting color) {
            ItemStack icon = e.stack().copy();
            if (color != null) icon.setHoverName(icon.getHoverName().copy().withStyle(s -> s.withItalic(false).withColor(color)));
            if (e.contents() != null) {
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable("deadzone.shop.buy", Bank.format(e.price())).withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable("deadzone.shop.kit_contents").withStyle(ChatFormatting.GRAY));
                for (ItemStack part : e.contents())
                    lines.add(Component.literal(part.getCount() + "x ").append(part.getHoverName()).withStyle(ChatFormatting.GRAY));
                lore(icon, lines.toArray(Component[]::new));
            } else lore(icon, Component.translatable("deadzone.shop.buy", Bank.format(e.price())).withStyle(ChatFormatting.GOLD),
                    Component.translatable("deadzone.shop.sells_for", Bank.format(sellPrice(e.stack()))).withStyle(ChatFormatting.GRAY));
            view.setItem(slot, icon);
            shown[slot] = e;
        }

        private static void lore(ItemStack stack, Component... lines) {
            ListTag lore = new ListTag();
            for (Component line : lines)
                lore.add(StringTag.valueOf(Component.Serializer.toJson(line.copy().withStyle(s -> s.withItalic(false)))));
            stack.getOrCreateTagElement("display").put("Lore", lore);
        }

        @Override
        public void clicked(int slotId, int button, ClickType type, Player clicker) {
            if (slotId >= 0 && slotId < TOP) {
                if (type == ClickType.PICKUP) clickShop(slotId);
            } else if (slotId >= TOP && type == ClickType.QUICK_MOVE) {
                sell(slots.get(slotId));
            } else if (type != ClickType.QUICK_CRAFT && type != ClickType.PICKUP_ALL) {
                super.clicked(slotId, button, type, clicker); // moving your own items around is fine; drags and double-clicks could reach the shop slots
            }
            sendAllDataToRemote(); // undo whatever the client predicted
        }

        private void clickShop(int slot) {
            if (slot >= TAB_ROW && slot < TAB_ROW + TABS.length) {
                tab = slot - TAB_ROW;
                page = 0;
                render();
                return;
            }
            if (slot == PAGE_SLOT) {
                if (list().size() > TAB_ROW) { page = (page + 1) % pages(list()); render(); }
                return;
            }
            if (slot == REBUY_SLOT) {
                rebuy();
                return;
            }
            Entry e = slot < TAB_ROW ? shown[slot] : null;
            if (e == null) return;
            if (Bank.balance(player) < e.price()) {
                player.displayClientMessage(Component.translatable("deadzone.shop.too_poor").withStyle(ChatFormatting.RED), true);
                player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 1f);
                return;
            }
            Bank.add(player, -e.price());
            for (ItemStack part : e.contents() != null ? e.contents() : List.of(e.stack())) give(part.copy());
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.2f);
            render();
        }

        /** Buys back everything you lost on your last death in a raid, at the full shop price. Guns come back plain: no attachments or enchantments. */
        private void rebuy() {
            Loadouts d = Loadouts.get();
            Map<String, Integer> lost = d.lost.get(player.getUUID());
            if (lost == null || lost.isEmpty()) return;
            long total = 0;
            for (Map.Entry<String, Integer> l : lost.entrySet()) total += buyPrice(l.getKey(), l.getValue());
            if (Bank.balance(player) < total) {
                player.displayClientMessage(Component.translatable("deadzone.shop.too_poor").withStyle(ChatFormatting.RED), true);
                player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 1f);
                return;
            }
            Bank.add(player, -total);
            for (Map.Entry<String, Integer> l : lost.entrySet()) {
                Entry e = BUY.get(l.getKey());
                if (e == null) continue;
                ItemStack s = e.stack().copy();
                s.setCount(l.getValue());
                give(s);
            }
            d.lost.remove(player.getUUID());
            d.setDirty();
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.2f);
            render();
        }

        /** Split into max-size stacks (a kit hands out 150 ammo at once); whatever doesn't fit drops at your feet. */
        private void give(ItemStack s) {
            while (!s.isEmpty()) {
                ItemStack one = s.split(s.getMaxStackSize());
                if (!player.getInventory().add(one)) player.drop(one, false);
            }
        }

        private void sell(Slot slot) {
            ItemStack s = slot.getItem();
            if (s.isEmpty()) return;
            long price = sellPrice(s);
            if (price <= 0) {
                player.displayClientMessage(Component.translatable("deadzone.shop.wont_buy").withStyle(ChatFormatting.RED), true);
                return;
            }
            Component name = s.getHoverName();
            int count = s.getCount();
            slot.set(ItemStack.EMPTY);
            Bank.reward(player, price, Component.translatable("deadzone.shop.sold", count, name));
            render();
        }

        @Override
        public ItemStack quickMoveStack(Player p, int index) { return ItemStack.EMPTY; }

        @Override
        public boolean stillValid(Player p) { return p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) < 64; }
    }

    private Shop() {}
}
