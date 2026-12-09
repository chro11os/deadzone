package dev.deadzone;

import dev.deadzone.mixin.ItemAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Raises every stackable item (16s and 64s) to maxStackSize; anything that stacks to 1 stays at 1.
 * Stacc (separate mod) makes counts over 127 save correctly and lets containers hold them.
 * Applied when a world starts, after every mod has registered its items. Single player shares Item objects
 * between client and server, so this covers both.
 */
public final class BigStacks {
    private static final Map<Item, Integer> ORIGINAL = new IdentityHashMap<>();

    static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            if (ORIGINAL.isEmpty()) for (Item item : BuiltInRegistries.ITEM) ORIGINAL.put(item, item.getMaxStackSize());
            ORIGINAL.forEach((item, orig) -> ((ItemAccessor) item).deadzone$setMaxStackSize(raise(orig)));
        });
    }

    /** The size a stackable item gets: maxStackSize if it normally stacks (more than 1), unchanged otherwise. */
    public static int raise(int original) {
        int size = Config.SPEC.isLoaded() ? Config.MAX_STACK_SIZE.get() : 0;
        return size > 0 && original > 1 ? size : original;
    }

    private BigStacks() {}
}
