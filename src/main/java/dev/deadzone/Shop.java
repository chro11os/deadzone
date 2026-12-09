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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The base shop: a block that opens a 6-row chest screen. Click an item to buy it with your balance;
 * shift-click something in your own inventory to sell it. Only works inside your base's safe zone.
 * Stock and prices come from config/deadzone/shop.json (copied from shop_default.json, built by tools/gen-shop.ts).
 */
final class Shop {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String[] TIER_NAMES = {"uncommon", "rare", "epic", "legendary"};
    private static final ChatFormatting[] TIER_COLORS = {ChatFormatting.GREEN, ChatFormatting.BLUE, ChatFormatting.DARK_PURPLE, ChatFormatting.GOLD};
    private static final int GUNS_PER_TIER = 9; // one row each; the rest rotate in on other days

    /** A kit's `contents` are what you get instead of `stack`, which is then only its icon. */
    record Entry(ItemStack stack, long price, List<ItemStack> contents) {
        Entry(ItemStack stack, long price) { this(stack, price, null); }
    }

    private static final List<List<Entry>> GUNS = new ArrayList<>(); // by tier
    private static final List<Entry> AMMO_MEDS = new ArrayList<>(), ARMOR = new ArrayList<>(), MATERIALS = new ArrayList<>(), KITS = new ArrayList<>();
    /** What one item of each kind sells for, keyed by sellKey. */
    private static final Map<String, Double> SELL = new HashMap<>();
    private static double sellRatio = 0.4;
    private static int cashValue = 10;

    static int cashValue() { return cashValue; }

    static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> load());
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> deliver(handler.player)));
    }

    // ---- Price list ----

    private static void load() {
        GUNS.clear(); AMMO_MEDS.clear(); ARMOR.clear(); MATERIALS.clear(); KITS.clear(); SELL.clear();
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
            // Market-app-only stock: no tab here, but entries() records their sell price so the shop buys them back.
            for (String k : new String[]{"attachments", "gear"}) if (root.has(k)) entries(root.getAsJsonArray(k));
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Couldn't load {}; the shop will be empty", file, e);
            while (GUNS.size() < TIER_NAMES.length) GUNS.add(List.of());
        }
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
        private static final int TOP = 54, TAB_ROW = 45, BALANCE_SLOT = 53;
        private static final String[] TABS = {"guns", "ammo_meds", "armor", "materials", "kits"};
        private static final Item[] TAB_ICONS = {Items.CROSSBOW, Items.ARROW, Items.IRON_CHESTPLATE, Items.IRON_INGOT, Items.CHEST};

        private final ServerPlayer player;
        private final BlockPos pos;
        private final SimpleContainer view;
        private final Entry[] shown = new Entry[TAB_ROW];
        private int tab;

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
            if (tab == 0) {
                long day = player.level().getDayTime() / 24000L;
                for (int t = 0; t < GUNS.size(); t++) { // one row per tier, today's rotation
                    List<Entry> pool = new ArrayList<>(GUNS.get(t));
                    Collections.shuffle(pool, new Random(day * 31 + t));
                    for (int i = 0; i < Math.min(GUNS_PER_TIER, pool.size()); i++) show(t * 9 + i, pool.get(i), TIER_COLORS[t]);
                }
            } else {
                List<Entry> list = tab == 1 ? AMMO_MEDS : tab == 2 ? ARMOR : tab == 3 ? MATERIALS : KITS;
                for (int i = 0; i < Math.min(TAB_ROW, list.size()); i++) show(i, list.get(i), null);
            }
            for (int i = 0; i < TABS.length; i++) {
                ItemStack icon = new ItemStack(TAB_ICONS[i]);
                ChatFormatting color = i == tab ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
                icon.setHoverName(Component.translatable("deadzone.shop.tab." + TABS[i]).withStyle(s -> s.withItalic(false).withColor(color)));
                if (i == 0) lore(icon, Component.translatable("deadzone.shop.rotates").withStyle(ChatFormatting.GRAY));
                view.setItem(TAB_ROW + i, icon);
            }
            for (int i = TAB_ROW + TABS.length; i < BALANCE_SLOT; i++)
                view.setItem(i, new ItemStack(Items.GRAY_STAINED_GLASS_PANE).setHoverName(Component.literal(" ")));
            ItemStack balance = new ItemStack(Items.GOLD_INGOT);
            balance.setHoverName(Component.translatable("deadzone.shop.balance", Bank.format(Bank.balance(player))).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
            lore(balance, Component.translatable("deadzone.shop.how_to_sell").withStyle(ChatFormatting.GRAY));
            view.setItem(BALANCE_SLOT, balance);
            broadcastChanges();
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
                render();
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
