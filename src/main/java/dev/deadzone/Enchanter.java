package dev.deadzone;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Enchanting Anvil: put an item in, click an enchantment, it goes up a level. Never wears out. Costs money per level
 * (enchantCost). Guns get their own enchantments (Power, Marksman, Lifesteal), stored on the gun and applied to
 * TaCZ's hit events.
 */
final class Enchanter {
    static final MenuType<Menu> TYPE = new MenuType<>(Menu::new, FeatureFlags.VANILLA_SET);
    private static final String GUN_TAG = "DzGunEnch";

    enum GunEnch {
        POWER("Firepower", 5, "+8% damage per level"),
        MARKSMAN("Marksman", 3, "+15% headshot damage per level"),
        LIFESTEAL("Lifesteal", 3, "Heals 5% of the damage you deal per level"),
        CONCUSSION("Concussion", 3, "Each hit has an 8% chance per level to stun: 1.5 s of no shooting and slowness"),
        AGILITY("Agility", 3, "+5% movement speed per level while you hold it");

        final String label, info;
        final int max;

        GunEnch(String label, int max, String info) { this.label = label; this.max = max; this.info = info; }
    }

    /** One clickable row: a vanilla enchantment or a gun one. */
    record Opt(Enchantment ench, GunEnch gun) {
        Component name() { return ench != null ? Component.translatable(ench.getDescriptionId()) : Component.literal(gun.label); }
        int max() { return ench != null ? ench.getMaxLevel() : gun.max; }
    }

    static boolean isGun(ItemStack s) {
        return !s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("tacz") && s.hasTag() && s.getTag().contains("GunId");
    }

    /** Same list on both sides (the client draws it, the server applies the clicked index). */
    static List<Opt> options(ItemStack s) {
        List<Opt> out = new ArrayList<>();
        if (s.isEmpty()) return out;
        if (isGun(s)) {
            for (GunEnch g : GunEnch.values()) out.add(new Opt(null, g));
            return out;
        }
        BuiltInRegistries.ENCHANTMENT.entrySet().stream()
                .filter(e -> !e.getValue().isCurse() && e.getValue().canEnchant(s)
                        && !e.getKey().location().toString().equals("grapplemod:sliding")) // Slide! does sliding
                .sorted(Comparator.comparing(e -> e.getKey().location().toString()))
                .forEach(e -> out.add(new Opt(e.getValue(), null)));
        return out;
    }

    static int level(ItemStack s, Opt o) {
        return o.ench != null ? EnchantmentHelper.getItemEnchantmentLevel(o.ench, s) : gunLevel(s, o.gun);
    }

    static int gunLevel(ItemStack s, GunEnch g) {
        CompoundTag t = s.getTagElement(GUN_TAG);
        return t == null ? 0 : t.getInt(g.name());
    }

    private static void set(ItemStack s, Opt o, int lvl) {
        if (o.gun != null) { s.getOrCreateTagElement(GUN_TAG).putInt(o.gun.name(), lvl); return; }
        Map<Enchantment, Integer> m = EnchantmentHelper.getEnchantments(s);
        m.put(o.ench, lvl);
        EnchantmentHelper.setEnchantments(m, s);
    }

    /** Puts a gun enchantment on a gun directly (quest rewards), capped at its max. */
    static void addGunEnch(ItemStack s, GunEnch g, int lvl) { s.getOrCreateTagElement(GUN_TAG).putInt(g.name(), Math.min(lvl, g.max)); }

    static long cost(int nextLevel) { return (long) Config.ENCHANT_COST.get() * nextLevel; }

    // ---- Max all: every enchantment that fits, to max, on everything you carry ----

    static final int MAX_ALL = 1000; // menu button id; row clicks use their index

    /** The anvil's slot, then your inventory, armor and off hand. Single items only: a stack would enchant all of it for one price. */
    static List<ItemStack> maxTargets(Player p, ItemStack input) {
        List<ItemStack> out = new ArrayList<>();
        var inv = p.getInventory();
        for (var list : List.of(List.of(input), inv.items, inv.armor, inv.offhand))
            for (ItemStack s : list) if (s.getCount() == 1 && !options(s).isEmpty()) out.add(s);
        return out;
    }

    /** What maxing everything would cost now. The client shows it on the button. */
    static long maxAllCost(Player p, ItemStack input) {
        long total = 0;
        for (ItemStack s : maxTargets(p, input))
            for (Opt o : options(s)) for (int l = level(s, o) + 1; l <= o.max(); l++) total += cost(l);
        return total;
    }

    /** Raises every level it can afford, item by item, cheapest level first within each. Returns [levels added, money spent]. */
    private static long[] maxAll(ServerPlayer p, ItemStack input) {
        long levels = 0, spent = 0, balance = Bank.balance(p);
        for (ItemStack s : maxTargets(p, input))
            for (Opt o : options(s)) {
                int cur = level(s, o), to = cur;
                while (to < o.max() && balance - spent >= cost(to + 1)) spent += cost(++to);
                if (to > cur) { set(s, o, to); levels += to - cur; }
            }
        if (spent > 0) Bank.add(p, -spent);
        return new long[]{levels, spent};
    }

    // ---- Gun effects, from TaCZ's hurt events (server) ----

    static float damageScale(LivingEntity attacker) { return 1 + 0.08f * gunLevel(attacker.getMainHandItem(), GunEnch.POWER); }

    static float headshotScale(LivingEntity attacker) { return 1 + 0.15f * gunLevel(attacker.getMainHandItem(), GunEnch.MARKSMAN); }

    /** After a gun hit lands: Lifesteal and Concussion. */
    static void onHit(LivingEntity attacker, net.minecraft.world.entity.Entity hurt, float dealt) {
        ItemStack gun = attacker.getMainHandItem();
        int steal = gunLevel(gun, GunEnch.LIFESTEAL), stun = gunLevel(gun, GunEnch.CONCUSSION);
        if (steal > 0 && dealt > 0) attacker.heal(dealt * 0.05f * steal);
        if (stun > 0 && hurt instanceof LivingEntity target && target.isAlive() && attacker.getRandom().nextFloat() < 0.08f * stun) {
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, STUN_TICKS, 2));
            if (target instanceof Gunman g) g.stun(STUN_TICKS);
            if (target.level() instanceof net.minecraft.server.level.ServerLevel lvl)
                lvl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getEyeY(), target.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
        }
    }

    private static final int STUN_TICKS = 30;

    /** Agility on the held gun, as a speed bonus (0.05 per level). */
    static double agility(LivingEntity p) { return 0.05 * gunLevel(p.getMainHandItem(), GunEnch.AGILITY); }

    private static final java.util.UUID AGILITY_ID = java.util.UUID.fromString("9c4e2b7a-1d3f-4a8e-b6c5-2f7d9e0a1b34");

    /** Server, every 10 ticks: applies Agility as a movement speed modifier, only resyncing when it changes. */
    static void tickAgility(net.minecraft.server.MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speed == null) continue;
            double bonus = p.isCreative() || p.isSpectator() ? 0 : agility(p);
            var old = speed.getModifier(AGILITY_ID);
            if (old == null ? bonus == 0 : Math.abs(old.getAmount() - bonus) < 1e-4) continue;
            speed.removeModifier(AGILITY_ID);
            if (bonus != 0) speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(AGILITY_ID,
                    "deadzone agility", bonus, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    /** Client: gun enchantments under the gun's name, like vanilla ones. */
    static void tooltip(ItemStack s, TooltipFlag flag, List<Component> lines) {
        if (!isGun(s)) return;
        for (GunEnch g : GunEnch.values()) {
            int lvl = gunLevel(s, g);
            if (lvl > 0) lines.add(Math.min(1, lines.size()), Component.literal(g.label + " ").append(Component.translatable("enchantment.level." + lvl)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    // ---- Block ----

    static final class AnvilBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(0, 0, 2, 16, 16, 14);

        AnvilBlock(Properties props) { super(props); }

        @Override
        @SuppressWarnings("deprecation")
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> new Menu(id, inv, ContainerLevelAccess.create(level, pos)),
                    Component.translatable("block.deadzone.enchanter")));
            return InteractionResult.CONSUME;
        }
    }

    // ---- Menu: one item slot plus your inventory; clicks arrive as menu buttons ----

    static final class Menu extends AbstractContainerMenu {
        final SimpleContainer input = new SimpleContainer(1) {
            @Override
            public int getMaxStackSize() { return 1; }
        };
        private final ContainerLevelAccess access;

        Menu(int id, Inventory inv) { this(id, inv, ContainerLevelAccess.NULL); }

        Menu(int id, Inventory inv, ContainerLevelAccess access) {
            super(TYPE, id);
            this.access = access;
            addSlot(new Slot(input, 0, 26, 35));
            for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
        }

        ItemStack item() { return input.getItem(0); }

        @Override
        public boolean clickMenuButton(Player player, int id) {
            if (!(player instanceof ServerPlayer p)) return false;
            ItemStack s = item();
            if (id == MAX_ALL) {
                long[] r = maxAll(p, s);
                if (r[0] == 0) {
                    p.displayClientMessage(Component.literal(maxAllCost(p, s) == 0 ? "Everything you carry is already maxed" : "Not enough money for the next level")
                            .withStyle(ChatFormatting.RED), true);
                    return false;
                }
                input.setChanged();
                p.getInventory().setChanged();
                boolean all = maxAllCost(p, s) == 0;
                p.displayClientMessage(Component.literal("Added " + r[0] + " enchantment levels for " + Bank.format(r[1])
                        + (all ? ". Everything is maxed." : ". Ran out of money before the rest.")).withStyle(all ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
                access.execute((lvl, pos) -> lvl.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1f, 1.2f));
                return true;
            }
            List<Opt> opts = options(s);
            if (id < 0 || id >= opts.size()) return false;
            Opt o = opts.get(id);
            int cur = level(s, o);
            if (cur >= o.max()) return false;
            long cost = cost(cur + 1);
            if (Bank.balance(p) < cost) {
                p.displayClientMessage(Component.literal("Not enough money: " + Bank.format(cost)).withStyle(ChatFormatting.RED), true);
                return false;
            }
            if (cost > 0) Bank.add(p, -cost);
            set(s, o, cur + 1);
            input.setChanged();
            access.execute((lvl, pos) -> lvl.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1f, 1f));
            return true;
        }

        @Override
        public ItemStack quickMoveStack(Player p, int index) {
            Slot slot = slots.get(index);
            if (!slot.hasItem()) return ItemStack.EMPTY;
            ItemStack s = slot.getItem(), copy = s.copy();
            if (index == 0 ? !moveItemStackTo(s, 1, slots.size(), true) : !moveItemStackTo(s, 0, 1, false)) return ItemStack.EMPTY;
            slot.setChanged();
            return copy;
        }

        @Override
        public void removed(Player p) {
            super.removed(p);
            access.execute((lvl, pos) -> clearContainer(p, input));
        }

        @Override
        public boolean stillValid(Player p) { return stillValid(access, p, Deadzone.ENCHANTER.get()); }
    }

    // ---- Client screen ----

    static final class Screen extends AbstractContainerScreen<Menu> {
        private static final int PANEL_W = 172, ROW = 23, ROWS = 6, BG = 0xFF2B2F36, DARK = 0xFF16181C;
        private static final int MAX_X = 50, MAX_Y = 52, MAX_W = 118, MAX_H = 16;
        private int scroll;
        private long maxCost, costAt; // maxAllCost walks every item's enchantments; twice a second is plenty
        private ItemStack last = ItemStack.EMPTY;

        Screen(Menu menu, Inventory inv, Component title) {
            super(menu, inv, title);
            imageWidth = 176;
            imageHeight = 166;
        }

        @Override
        protected void init() {
            super.init();
            leftPos = (width - (imageWidth + 4 + PANEL_W)) / 2;
        }

        private int px() { return leftPos + imageWidth + 4; }

        @Override
        protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
            g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, BG);
            for (Slot s : menu.slots) g.fill(leftPos + s.x - 1, topPos + s.y - 1, leftPos + s.x + 17, topPos + s.y + 17, DARK);

            ItemStack item = menu.item();
            if (!ItemStack.isSameItemSameTags(item, last) || item.isEmpty() != last.isEmpty()) {
                if (item.getItem() != last.getItem()) scroll = 0;
                last = item.copy();
            }
            List<Opt> opts = options(item);
            String hint = item.isEmpty() ? "Put in gear or a gun" : opts.isEmpty() ? "Nothing to enchant on this" : "Pick an enchantment";
            g.drawString(font, hint, leftPos + 50, topPos + 39, 0xA0A0A0, false);

            // Max all button, with what it would cost right now.
            if (System.currentTimeMillis() - costAt > 500) { maxCost = maxAllCost(minecraft.player, item); costAt = System.currentTimeMillis(); }
            boolean live = maxCost > 0, maxHover = live && in(mx, my, leftPos + MAX_X, topPos + MAX_Y, MAX_W, MAX_H);
            g.fill(leftPos + MAX_X, topPos + MAX_Y, leftPos + MAX_X + MAX_W, topPos + MAX_Y + MAX_H, !live ? DARK : maxHover ? 0xFF5A4A20 : 0xFF3A3220);
            g.fill(leftPos + MAX_X, topPos + MAX_Y + MAX_H - 1, leftPos + MAX_X + MAX_W, topPos + MAX_Y + MAX_H, live ? 0xFFE8B030 : 0xFF404040);
            g.drawString(font, "Max all", leftPos + MAX_X + 5, topPos + MAX_Y + 4, live ? 0xFFFFFF : 0x707070, false);
            String mc = !live ? "All maxed" : Bank.format(maxCost);
            g.drawString(font, mc, leftPos + MAX_X + MAX_W - 5 - font.width(mc), topPos + MAX_Y + 4,
                    !live ? 0x707070 : Compass.balance >= maxCost ? 0xE8B030 : 0xD04040, false);

            int px = px(), py = topPos;
            g.fill(px, py, px + PANEL_W, py + imageHeight, BG);
            g.drawString(font, "Enchantments", px + 6, py + 6, 0xFFFFFF, false);
            String bal = Bank.format(Roulette.Client.shownBalance(Compass.balance));
            g.drawString(font, bal, px + PANEL_W - 6 - font.width(bal), py + 6, 0xE8B030, false);
            scroll = Mth.clamp(scroll, 0, Math.max(0, opts.size() - ROWS));
            for (int i = 0; i < ROWS && scroll + i < opts.size(); i++) {
                Opt o = opts.get(scroll + i);
                int cur = level(item, o), y = py + 18 + i * ROW;
                boolean maxed = cur >= o.max(), hover = !maxed && in(mx, my, px + 3, y, PANEL_W - 6, ROW - 1);
                long cost = cost(cur + 1);
                boolean afford = Compass.balance >= cost;
                g.fill(px + 3, y, px + PANEL_W - 3, y + ROW - 1, hover ? 0xFF3D4450 : DARK);
                Component name = o.name().copy().append(cur > 0 ? Component.literal(" ").append(Component.translatable("enchantment.level." + cur)) : Component.empty());
                g.drawString(font, name, px + 7, y + 3, maxed ? 0x808080 : o.gun != null ? 0xE0A0FF : 0xFFFFFF, false);
                String next = maxed ? "Maxed" : "Next: " + Component.translatable("enchantment.level." + (cur + 1)).getString();
                g.drawString(font, next, px + 7, y + 13, 0x808080, false);
                if (!maxed) {
                    String c = cost == 0 ? "Free" : Bank.format(cost);
                    g.drawString(font, c, px + PANEL_W - 7 - font.width(c), y + 13, afford ? 0xE8B030 : 0xD04040, false);
                }
            }
            if (opts.size() > ROWS) {
                String more = (scroll + 1) + "-" + Math.min(opts.size(), scroll + ROWS) + " of " + opts.size() + ", scroll for more";
                g.drawString(font, more, px + 6, py + imageHeight - 11, 0x707070, false);
            }
        }

        @Override
        protected void renderLabels(GuiGraphics g, int mx, int my) {
            g.drawString(font, title, titleLabelX, titleLabelY, 0xFFFFFF, false);
            g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xB0B0B0, false);
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            super.render(g, mx, my, pt);
            Opt o = rowAt(mx, my);
            if (o != null && o.gun != null) g.renderTooltip(font, Component.literal(o.gun.info), mx, my);
            if (in(mx, my, leftPos + MAX_X, topPos + MAX_Y, MAX_W, MAX_H))
                g.renderComponentTooltip(font, List.of(Component.literal("Every enchantment that fits, at max level,"),
                        Component.literal("on everything in your inventory and armor slots"),
                        Component.literal("and the item in the slot. Stops if you run out of money.").withStyle(ChatFormatting.GRAY)), mx, my);
            renderTooltip(g, mx, my);
        }

        private Opt rowAt(double mx, double my) {
            List<Opt> opts = options(menu.item());
            for (int i = 0; i < ROWS && scroll + i < opts.size(); i++)
                if (in(mx, my, px() + 3, topPos + 18 + i * ROW, PANEL_W - 6, ROW - 1)) return opts.get(scroll + i);
            return null;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (in(mx, my, leftPos + MAX_X, topPos + MAX_Y, MAX_W, MAX_H)) {
                if (maxCost > 0) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, MAX_ALL); costAt = 0; }
                return true;
            }
            List<Opt> opts = options(menu.item());
            for (int i = 0; i < ROWS && scroll + i < opts.size(); i++) {
                if (!in(mx, my, px() + 3, topPos + 18 + i * ROW, PANEL_W - 6, ROW - 1)) continue;
                Opt o = opts.get(scroll + i);
                if (level(menu.item(), o) < o.max()) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, scroll + i);
                return true;
            }
            return super.mouseClicked(mx, my, button);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            scroll -= (int) Math.signum(delta);
            return true;
        }

        @Override
        protected boolean hasClickedOutside(double mx, double my, int left, int top, int button) {
            return super.hasClickedOutside(mx, my, left, top, button) && !in(mx, my, px(), topPos, PANEL_W, imageHeight);
        }

        private static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private Enchanter() {}
}
