package dev.deadzone;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/**
 * Hotbar slot 3 (key 3) holds only a knife, and the knife in it can't be dropped (Q, or thrown from a menu).
 * Menu clicks are filtered in SlotMixin; everything else that can put an item there (pickups, number-key swaps,
 * commands) is put right by the tick below. It still drops on death like the rest of the inventory.
 * "Knife" = any sword: Lankreren's Daggers are swords, so they fit, and so do vanilla swords.
 * ponytail: swap is() for an item tag if swords should stop counting.
 */
public final class KnifeSlot {
    public static final int SLOT = 2;

    public static boolean is(ItemStack s) {
        return s.getItem() instanceof SwordItem;
    }

    /** True for the knife slot of a player's own inventory. */
    public static boolean slot(net.minecraft.world.Container c, int index) {
        return c instanceof Inventory && index == SLOT;
    }

    /** Q on the knife slot while it holds a knife: blocked (LocalPlayerMixin and ServerPlayerMixin). */
    public static boolean blocksDrop(Inventory inv) {
        return inv.selected == SLOT && is(inv.getItem(SLOT));
    }

    /** No right-click use from the knife slot: Lankreren's daggers would be thrown like a trident and leave it. */
    static net.minecraft.world.InteractionResultHolder<ItemStack> noThrow(net.minecraft.world.entity.player.Player p,
            net.minecraft.world.level.Level level, net.minecraft.world.InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        return hand == net.minecraft.world.InteractionHand.MAIN_HAND && !p.isCreative() && blocksDrop(p.getInventory())
                ? net.minecraft.world.InteractionResultHolder.fail(s) : net.minecraft.world.InteractionResultHolder.pass(s);
    }

    /** Non-knives out of the slot, and a knife from the bag into it when it's empty. */
    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || p.isCreative()) continue;
            Inventory inv = p.getInventory();
            ItemStack in = inv.getItem(SLOT);
            if (is(in)) continue;
            int knife = -1;
            for (int i = 0; i < inv.items.size(); i++) if (i != SLOT && is(inv.items.get(i))) { knife = i; break; }
            if (knife >= 0) { // swap, which also undoes a number-key swap exactly
                inv.setItem(SLOT, inv.getItem(knife));
                inv.setItem(knife, in);
            } else if (!in.isEmpty()) {
                int free = inv.getFreeSlot(); // before emptying, or it could pick the knife slot itself
                inv.setItem(SLOT, ItemStack.EMPTY);
                if (free >= 0) inv.setItem(free, in);
                else p.drop(in, false); // bag full
            }
        }
    }

    private KnifeSlot() {}
}
