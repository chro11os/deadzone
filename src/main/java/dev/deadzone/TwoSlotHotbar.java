package dev.deadzone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Cuts the hotbar down to two gun slots plus the knife slot (KnifeSlot, key 3): only those are drawn and selectable;
 * slots 4-9 behave like inventory.
 * Drawn from GuiMixin in place of vanilla Gui.renderHotbar (vanilla never calls that for spectators, who keep their menu).
 * ponytail: client-side only, a modified client could still select the hidden slots. Add a server check if that matters.
 */
public final class TwoSlotHotbar {
    static final int SLOTS = KnifeSlot.SLOT + 1;

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null) return;

        int x = g.guiWidth() / 2 - SLOTS * 10 - 1;
        int y = g.guiHeight() - 22;
        // Steel slots, the selected one framed in orange (Skin), in the same places as vanilla's bar.
        for (int k = 0; k < SLOTS; k++) Skin.slot(g, x + k * 20, y, k == p.getInventory().selected);
        ItemStack off = p.getOffhandItem();
        if (!off.isEmpty()) Skin.slot(g, x - 29, y, false);

        for (int k = 0; k < SLOTS; k++) item(g, mc, p, p.getInventory().items.get(k), x + 3 + k * 20, y + 3, k);
        if (!off.isEmpty()) item(g, mc, p, off, x - 26, y + 3, SLOTS);
    }

    private static void item(GuiGraphics g, Minecraft mc, Player p, ItemStack stack, int x, int y, int seed) {
        if (stack.isEmpty()) return;
        g.renderItem(p, stack, x, y, seed);
        g.renderItemDecorations(mc.font, stack, x, y);
    }

    /** Start of client tick: swallow presses of keys 4-9 before vanilla handles them this tick. */
    static void swallowHiddenSlotKeys(Minecraft mc) {
        for (int i = SLOTS; i < mc.options.keyHotbarSlots.length; i++) while (mc.options.keyHotbarSlots[i].consumeClick()) {}
    }

    /** End of client tick: anything else that moved the selection (e.g. pick block) goes back to slot 1. */
    static void clampSelection(Minecraft mc) {
        if (mc.player != null && !mc.player.isSpectator() && mc.player.getInventory().selected >= SLOTS)
            mc.player.getInventory().selected = 0;
    }

    /**
     * Called from MouseHandlerMixin instead of Inventory.swapPaint. Vanilla only gets there in-world and not spectating;
     * mods that use the wheel (scope zoom etc.) hook in earlier and skip it.
     */
    public static void scroll(Inventory inv, double delta) {
        if (delta == 0) return;
        inv.selected = Math.floorMod(inv.selected - (int) Math.signum(delta), SLOTS);
    }

    private TwoSlotHotbar() {}
}
