package dev.deadzone;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the people on your base in step with the faction file: one bot per hired worker (at their station), plus the
 * trader and the quest giver. Bots aren't saved, so this respawns whatever is missing on every join, every faction desk
 * action and every 5 seconds while someone is home, and removes bots for workers who were let go.
 */
final class BaseBots {
    /** Barter: {give item, count, get item, count}. Loot materials for rarer ones; no money moves. */
    static final List<Object[]> TRADES = List.of(
            new Object[]{Items.COPPER_INGOT, 16, Items.IRON_INGOT, 8},
            new Object[]{Items.IRON_INGOT, 24, Items.DIAMOND, 1},
            new Object[]{Items.GOLD_INGOT, 16, Items.DIAMOND, 1},
            new Object[]{Items.GUNPOWDER, 32, Items.BLAZE_ROD, 1},
            new Object[]{Items.DIAMOND, 3, Items.ENCHANTED_GOLDEN_APPLE, 1},
            new Object[]{Items.DIAMOND, 12, Items.NETHERITE_INGOT, 1});

    private static final Map<String, String> JOB_NAME = Map.of("ammo", "Ammo maker", "quartermaster", "Quartermaster", "trader", "Trader", "guard", "Guard");
    private static final Map<String, Item> JOB_ITEM = Map.of("ammo", Items.GUNPOWDER, "quartermaster", Items.BOOK, "trader", Items.EMERALD, "guard", Items.IRON_SWORD);

    private record Want(String role, String workerId, String name, BlockPos pos, int radius, Item held) {}

    static void sync(MinecraftServer server) {
        if (!Extraction.RaidData.get(server).deckBuilt) return;
        ServerLevel lvl = server.overworld();
        BlockPos c = Base.center(server);
        if (!lvl.isLoaded(c)) return;
        Faction.Data fd = Faction.Data.get(server);

        Map<String, Want> want = new LinkedHashMap<>();
        want.put("trader", new Want("trader", "", "Trader", c.offset(BaseLayout.TRADER_CELL[0], 1, BaseLayout.TRADER_CELL[1]), 1, Items.EMERALD));
        want.put("quest", new Want("quest", "", "Quest giver", c.offset(BaseLayout.QUEST_CELL[0], 1, BaseLayout.QUEST_CELL[1]), 1, Items.PAPER));
        List<int[]> cells = BaseLayout.slotCells(fd.built, fd.owned.contains("barracks"));
        for (int i = 0; i < fd.workers.size() && i < cells.size(); i++) {
            Faction.Worker w = fd.workers.get(i);
            int[] cell = cells.get(i);
            want.put("w:" + w.id(), new Want("worker", w.id(), w.name() + " (" + JOB_NAME.getOrDefault(w.job(), w.job()) + ")",
                    c.offset(cell[0], 1, cell[1] + 1), 3, JOB_ITEM.getOrDefault(w.job(), Items.AIR)));
        }

        int r = BaseLayout.half(fd.built) + 4;
        AABB box = new AABB(c.getX() - r, c.getY() - 2, c.getZ() - r, c.getX() + r, c.getY() + 12, c.getZ() + r);
        Set<String> have = new HashSet<>();
        for (BaseBot b : new ArrayList<>(lvl.getEntitiesOfClass(BaseBot.class, box)))
            if (!want.containsKey(b.key) || !have.add(b.key)) b.discard();
        for (Map.Entry<String, Want> e : want.entrySet()) {
            Want w = e.getValue();
            if (have.contains(e.getKey()) || !lvl.isLoaded(w.pos())) continue;
            BaseBot b = Deadzone.BASE_BOT.get().create(lvl);
            if (b == null) continue;
            b.key = e.getKey();
            b.workerId = w.workerId();
            b.setRole(w.role());
            b.setCustomName(Component.literal(w.name()));
            b.setCustomNameVisible(true);
            b.setPersistenceRequired();
            b.restrictTo(w.pos(), w.radius());
            b.moveTo(w.pos().getX() + 0.5, w.pos().getY(), w.pos().getZ() + 0.5, w.role().equals("worker") ? 0f : 180f, 0f);
            if (w.held() != Items.AIR) b.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(w.held()));
            lvl.addFreshEntity(b);
        }
    }

    /** Right-click on a worker: who they are and how they're doing. */
    static void describe(ServerPlayer p, String workerId) {
        for (Faction.Worker w : Faction.Data.get(p.server).workers) {
            if (!w.id().equals(workerId)) continue;
            String clan = w.clan().isEmpty() ? "" : "[" + w.clan() + "] ";
            p.sendSystemMessage(Component.literal(clan + w.name()).withStyle(ChatFormatting.WHITE)
                    .append(Component.literal("  " + JOB_NAME.getOrDefault(w.job(), w.job()) + ", level " + w.level() + ", loyalty " + w.loyalty()).withStyle(ChatFormatting.GRAY)));
            p.sendSystemMessage(Component.literal(w.paid() ? "Paid for the next raid." : "Gets paid when you deploy.").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
    }

    private BaseBots() {}
}
