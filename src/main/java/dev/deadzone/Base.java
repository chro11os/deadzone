package dev.deadzone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A ready-made base for new worlds: a 33x33 sky deck above spawn with a bed (set as your respawn point), a launch beacon,
 * a starter chest, a stash chest, a crafting table, the shop, and a storage wall: 49 barrels wired to a Storage Terminal
 * and a Crafting Terminal (Tom's Simple Storage), so everything you bring home is searchable from day one.
 * Built once per world, the first time a player joins while the world is brand new. Worlds that already had the old
 * 11x11 base get the deck and storage wall added around it once; nothing already placed is overwritten.
 */
final class Base {
    private static final int Y = 240;          // above Lost Cities' tallest towers, below the build limit
    private static final int OLD_HALF = 5;     // the original 11x11 floor
    private static final int HALF = 16;        // 33x33 deck
    private static final int WALL_Z = -13, WALL_HALF = 8, WALL_HEIGHT = 3;
    private static final long NEW_WORLD_TICKS = 20 * 60;
    private static final ResourceLocation STARTER_LOOT = new ResourceLocation(Deadzone.MODID, "chests/house");

    static void onJoin(ServerPlayer p) {
        ServerLevel lvl = p.server.overworld();
        Extraction.RaidData data = Extraction.RaidData.get(p.server);
        BlockPos c = new BlockPos(lvl.getSharedSpawnPos().getX(), Y, lvl.getSharedSpawnPos().getZ());
        boolean fresh = !data.baseBuilt && lvl.getGameTime() < NEW_WORLD_TICKS;
        if (fresh) {
            build(lvl, c);
            lvl.setDefaultSpawnPos(c.above(), 180f);
            data.baseBuilt = true;
        }
        if (data.baseBuilt && !data.deckBuilt) { // new worlds, and old worlds with the 11x11 base
            expand(lvl, c, !fresh);
            data.deckBuilt = true;
            data.setDirty();
        } else if (fresh) data.setDirty();
        if (!data.baseBuilt) return;
        if (!data.anvilBuilt) { // added in v2.4; placed once, next to the crafting table
            fill(lvl, c.offset(5, 1, -4), Deadzone.ENCHANTER.get().defaultBlockState());
            data.anvilBuilt = true;
            data.setDirty();
        }
        if (!data.rouletteBuilt) { // added in v1.32; placed once so breaking it sticks
            fill(lvl, c.offset(5, 1, -2), Deadzone.ROULETTE.get().defaultBlockState());
            data.rouletteBuilt = true;
            data.setDirty();
        }
        if (!data.deskBuilt) { // the faction desk, beside the roulette; placed once so breaking it sticks
            fill(lvl, c.offset(7, 1, -2), Deadzone.FACTION_DESK.get().defaultBlockState());
            data.deskBuilt = true;
            data.setDirty();
        }
        refresh(p.server); // deck tiers, worker stations and the fence: every join, cheap, only fills air
        for (int dx : new int[]{-2, 2}) { // bases built by v1.27 had the terminals turned away from their connectors
            BlockPos t = c.offset(dx, 1, WALL_Z + 1);
            BlockState s = lvl.getBlockState(t);
            if (BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("toms_storage")) set(lvl, t, facing(s, Direction.NORTH));
        }
        // Anyone in a base world without a bed gets the base bed.
        if (p.getRespawnPosition() == null) p.setRespawnPosition(Level.OVERWORLD, c.offset(-3, 1, -2), 0f, true, false);
        if (fresh) p.teleportTo(lvl, c.getX() + 0.5, Y + 1, c.getZ() + 0.5, 180f, 0f); // facing south, toward the beacon
    }

    /** The original core: bed, chests, crafting table, shop and beacon. */
    private static void build(ServerLevel lvl, BlockPos c) {
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        set(lvl, c.offset(-3, 1, -2), bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(lvl, c.offset(-3, 1, -3), bed.setValue(BedBlock.PART, BedPart.HEAD));

        set(lvl, c.offset(-1, 1, -4), Blocks.CHEST.defaultBlockState()); // starter loot
        RandomizableContainerBlockEntity.setLootTable(lvl, lvl.random, c.offset(-1, 1, -4), STARTER_LOOT);
        set(lvl, c.offset(1, 1, -4), Blocks.CHEST.defaultBlockState());  // empty stash for what you bring home
        set(lvl, c.offset(3, 1, -4), Blocks.CRAFTING_TABLE.defaultBlockState());
        set(lvl, c.offset(3, 1, -2), Deadzone.SHOP.get().defaultBlockState());
        set(lvl, c.offset(0, 1, 3), Deadzone.LAUNCH_BEACON.get().defaultBlockState());
    }

    /**
     * The 33x33 deck and the storage wall. Only fills air, so it builds around anything a player already placed.
     * In an old world it first clears the 11x11 base's curb and corner lanterns, which now sit in the middle of the deck.
     */
    private static void expand(ServerLevel lvl, BlockPos c, boolean oldBase) {
        if (oldBase) for (int dx = -OLD_HALF; dx <= OLD_HALF; dx++)
            for (int dz = -OLD_HALF; dz <= OLD_HALF; dz++) {
                if (Math.abs(dx) != OLD_HALF && Math.abs(dz) != OLD_HALF) continue;
                clearIf(lvl, c.offset(dx, 1, dz), Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE);
                clearIf(lvl, c.offset(dx, 2, dz), Blocks.LANTERN);
            }

        for (int dx = -HALF; dx <= HALF; dx++)
            for (int dz = -HALF; dz <= HALF; dz++) {
                fill(lvl, c.offset(dx, 0, dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                boolean edge = Math.abs(dx) == HALF || Math.abs(dz) == HALF;
                boolean corner = Math.abs(dx) == HALF && Math.abs(dz) == HALF;
                if (corner) {
                    fill(lvl, c.offset(dx, 1, dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    fill(lvl, c.offset(dx, 2, dz), Blocks.LANTERN.defaultBlockState());
                } else if (edge && !(dz == HALF && Math.abs(dx) <= 1)) { // gap in the south curb to look down (barriers stop you falling)
                    fill(lvl, c.offset(dx, 1, dz), Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
                }
            }

        // Storage wall along the north side: barrels facing south, Inventory Trim behind them tying the whole wall together.
        Block trim = block("toms_storage:ts.trim"), connector = block("toms_storage:ts.inventory_connector");
        boolean toms = trim != Blocks.AIR && connector != Blocks.AIR;
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH);
        for (int dx = -WALL_HALF; dx <= WALL_HALF; dx++)
            for (int dy = 1; dy <= WALL_HEIGHT; dy++) {
                fill(lvl, c.offset(dx, dy, WALL_Z), barrel);
                if (toms) fill(lvl, c.offset(dx, dy, WALL_Z - 1), trim.defaultBlockState());
            }
        for (int dx = -WALL_HALF; dx <= WALL_HALF; dx += 4) fill(lvl, c.offset(dx, WALL_HEIGHT + 1, WALL_Z), Blocks.LANTERN.defaultBlockState());
        if (!toms) return;

        // Two terminals in front of the wall, each with a connector behind it. A Tom's terminal reads the block on its
        // "facing" side, so they face north, into the wall.
        terminal(lvl, c, -2, "toms_storage:ts.storage_terminal", connector);
        terminal(lvl, c, 2, "toms_storage:ts.crafting_terminal", connector);
    }

    /**
     * Invisible barrier wall one block outside the deck, 3 high, so you can't walk or jump off the edge.
     * Leave the base by Launch Beacon. Breaking a barrier needs creative mode.
     */
    /** Builds any deck tier you have bought, places worker and building blocks, and keeps the fence at the deck's edge. */
    static void refresh(net.minecraft.server.MinecraftServer server) {
        ServerLevel lvl = server.overworld();
        BlockPos c = new BlockPos(lvl.getSharedSpawnPos().getX(), Y, lvl.getSharedSpawnPos().getZ());
        Faction.Data fd = Faction.Data.get(server);
        if (Extraction.RaidData.get(server).deckBuilt) {
            int target = Math.min(fd.tier, 3);
            while (fd.built < target) { // one tier at a time
                grow(lvl, c, BaseLayout.half(fd.built), BaseLayout.half(fd.built + 1));
                fd.built++;
                fd.setDirty();
            }
            placeStations(lvl, c, fd);
            decorate(lvl, c, fd);
        }
        fence(lvl, c, BaseLayout.half(fd.built));
        BaseBots.sync(server);
    }

    static BlockPos center(net.minecraft.server.MinecraftServer server) {
        BlockPos s = server.overworld().getSharedSpawnPos();
        return new BlockPos(s.getX(), Y, s.getZ());
    }

    /**
     * Breaks up the flat deck: a trader's stall and a quest board (BaseLayout.TRADER_CELL / QUEST_CELL), four watchtowers
     * with a ladder up, and six lamp posts. Each is built once (recorded in `placed`, so breaking one sticks) and only fills air.
     */
    private static void decorate(ServerLevel lvl, BlockPos c, Faction.Data fd) {
        boolean changed = false;
        java.util.Map<String, Runnable> all = new java.util.LinkedHashMap<>();
        all.put("stall", () -> stall(lvl, c.offset(BaseLayout.TRADER_CELL[0], 0, BaseLayout.TRADER_CELL[1]), Blocks.OAK_FENCE, Blocks.OAK_SLAB, Blocks.BARREL));
        all.put("board", () -> stall(lvl, c.offset(BaseLayout.QUEST_CELL[0], 0, BaseLayout.QUEST_CELL[1]), Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_SLAB, Blocks.BOOKSHELF));
        for (int sx : new int[]{-13, 13})
            for (int sz : new int[]{-13, 13}) all.put("tower" + sx + "," + sz, () -> tower(lvl, c.offset(sx, 0, sz)));
        for (int lx : new int[]{-4, 4})
            for (int lz : new int[]{-8, 0, 8}) all.put("lamp" + lx + "," + lz, () -> {
                BlockPos b = c.offset(lx, 1, lz);
                for (int dy = 0; dy < 3; dy++) fill(lvl, b.above(dy), Blocks.OAK_FENCE.defaultBlockState());
                fill(lvl, b.above(3), Blocks.LANTERN.defaultBlockState());
            });
        for (var e : all.entrySet()) {
            if (fd.placed.contains("s:" + e.getKey())) continue;
            e.getValue().run();
            fd.placed.add("s:" + e.getKey());
            changed = true;
        }
        if (changed) fd.setDirty();
    }

    /** A 5x5 stone plaza with four posts and a slab roof; a counter of `counter` blocks on the south side (barrels or bookshelves along the back for the board). */
    private static void stall(ServerLevel lvl, BlockPos centre, Block fence, Block slab, Block counter) {
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos floor = centre.offset(dx, 0, dz);
                if (lvl.getBlockState(floor).is(Blocks.POLISHED_DEEPSLATE)) set(lvl, floor, Blocks.SMOOTH_STONE.defaultBlockState());
                fill(lvl, centre.offset(dx, 4, dz), slab.defaultBlockState());
            }
        for (int dx : new int[]{-2, 2})
            for (int dz : new int[]{-2, 2})
                for (int dy = 1; dy <= 3; dy++) fill(lvl, centre.offset(dx, dy, dz), fence.defaultBlockState());
        fill(lvl, centre.offset(0, 3, 0), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        for (int dx = -1; dx <= 1; dx++) {
            fill(lvl, centre.offset(dx, 1, 1), counter.defaultBlockState());      // the counter, in front of whoever stands at the centre
            fill(lvl, centre.offset(dx, 1, -2), Blocks.BOOKSHELF.defaultBlockState()); // shelves behind
        }
    }

    /** A hollow 3x3 stone brick tower, 7 high, with a doorway on the south side, a ladder inside and a railed roof. */
    private static void tower(ServerLevel lvl, BlockPos centre) {
        BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                boolean middle = dx == 0 && dz == 0, door = dx == 0 && dz == 1;
                for (int dy = 1; dy <= 7; dy++) {
                    if (middle || (door && dy <= 2)) continue;
                    boolean light = dy == 3 && dx != 0 && dz != 0; // sea lanterns in the corners light the inside
                    fill(lvl, centre.offset(dx, dy, dz), light ? Blocks.SEA_LANTERN.defaultBlockState() : brick);
                }
                if (!middle) {
                    fill(lvl, centre.offset(dx, 8, dz), brick);
                    if (dx != 0 || dz != 0) fill(lvl, centre.offset(dx, 9, dz), Blocks.STONE_BRICK_WALL.defaultBlockState());
                }
            }
        for (int dy = 1; dy <= 8; dy++)
            fill(lvl, centre.offset(0, dy, 0), Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.SOUTH));
        for (int dx : new int[]{-1, 1}) for (int dz : new int[]{-1, 1}) fill(lvl, centre.offset(dx, 10, dz), Blocks.LANTERN.defaultBlockState());
    }

    private static final java.util.Map<String, String> JOB_BLOCK = java.util.Map.of(
            "ammo", "minecraft:fletching_table", "quartermaster", "minecraft:cartography_table",
            "trader", "minecraft:lectern", "guard", "minecraft:stonecutter");
    private static final java.util.Map<String, String> BUILDING_BLOCK = java.util.Map.of(
            "barracks", "minecraft:blast_furnace", "workshop", "minecraft:smithing_table", "watchtower", "minecraft:lodestone",
            "infirmary", "minecraft:brewing_stand", "armory", "minecraft:loom", "trophy", "minecraft:bell", "command", "minecraft:beacon");

    /**
     * Puts a block on the deck for each hired worker (their job) and each bought building, once each (recorded in
     * `placed`, so breaking one sticks). Only fills air. A building waits until the deck tier that unlocks it is built.
     */
    private static void placeStations(ServerLevel lvl, BlockPos c, Faction.Data fd) {
        boolean changed = false;
        java.util.List<int[]> cells = BaseLayout.slotCells(fd.built, fd.owned.contains("barracks"));
        for (int i = 0; i < fd.workers.size() && i < cells.size(); i++) {
            Faction.Worker w = fd.workers.get(i);
            String key = "w:" + w.id();
            if (fd.placed.contains(key) || !JOB_BLOCK.containsKey(w.job())) continue;
            fill(lvl, c.offset(cells.get(i)[0], 1, cells.get(i)[1]), block(JOB_BLOCK.get(w.job())).defaultBlockState());
            fd.placed.add(key);
            changed = true;
        }
        for (String id : fd.owned) {
            if (fd.placed.contains(id) || !BUILDING_BLOCK.containsKey(id) || fd.built < BaseLayout.buildingTier(id)) continue;
            int[] cell = BaseLayout.buildingCell(id);
            fill(lvl, c.offset(cell[0], 1, cell[1]), block(BUILDING_BLOCK.get(id)).defaultBlockState());
            fd.placed.add(id);
            changed = true;
        }
        if (changed) fd.setDirty();
    }

    private static void fence(ServerLevel lvl, BlockPos c, int half) {
        for (int[] cell : BaseLayout.fenceCells(half))
            for (int dy = 1; dy <= 3; dy++) fill(lvl, c.offset(cell[0], dy, cell[1]), Blocks.BARRIER.defaultBlockState());
    }

    /**
     * Grows the deck from one half-width to the next: floor, curb and corner lanterns on the new ring. The old curb,
     * corner lanterns and fence now sit inside the deck, so they go first (only those exact blocks). Only fills air.
     */
    private static void grow(ServerLevel lvl, BlockPos c, int fromHalf, int toHalf) {
        for (int[] cell : BaseLayout.fenceCells(fromHalf))
            for (int dy = 1; dy <= 3; dy++) clearIf(lvl, c.offset(cell[0], dy, cell[1]), Blocks.BARRIER);
        for (int dx = -fromHalf; dx <= fromHalf; dx++)
            for (int dz = -fromHalf; dz <= fromHalf; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != fromHalf) continue;
                clearIf(lvl, c.offset(dx, 1, dz), Blocks.POLISHED_DEEPSLATE_SLAB, Blocks.POLISHED_DEEPSLATE);
                clearIf(lvl, c.offset(dx, 2, dz), Blocks.LANTERN);
            }
        for (int[] cell : BaseLayout.ringCells(fromHalf, toHalf)) {
            int dx = cell[0], dz = cell[1];
            fill(lvl, c.offset(dx, 0, dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            boolean edge = Math.abs(dx) == toHalf || Math.abs(dz) == toHalf;
            boolean corner = Math.abs(dx) == toHalf && Math.abs(dz) == toHalf;
            if (corner) {
                fill(lvl, c.offset(dx, 1, dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                fill(lvl, c.offset(dx, 2, dz), Blocks.LANTERN.defaultBlockState());
            } else if (edge && !(dz == toHalf && Math.abs(dx) <= 1)) { // same gap in the south curb as the first deck
                fill(lvl, c.offset(dx, 1, dz), Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
            }
        }
    }

    private static void terminal(ServerLevel lvl, BlockPos c, int dx, String id, Block connector) {
        BlockPos back = c.offset(dx, 1, WALL_Z), front = back.south();
        if (!lvl.getBlockState(front).isAir()) return;
        BlockState s = lvl.getBlockState(back);
        if (s.is(Blocks.BARREL) && lvl.getBlockEntity(back) instanceof net.minecraft.world.Container inv && inv.isEmpty())
            set(lvl, back, connector.defaultBlockState()); // swap the wall's barrel for a connector
        set(lvl, front, facing(block(id).defaultBlockState(), Direction.NORTH));
    }

    /** Sets a block's "facing" property, whatever its exact type (Tom's terminals use their own). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState facing(BlockState s, Direction dir) {
        Property<?> p = s.getBlock().getStateDefinition().getProperty("facing");
        return p instanceof DirectionProperty dp && dp.getPossibleValues().contains(dir) ? s.setValue((Property) dp, dir) : s;
    }

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(new ResourceLocation(id)); }

    private static void fill(ServerLevel lvl, BlockPos pos, BlockState state) { if (lvl.getBlockState(pos).isAir()) set(lvl, pos, state); }

    private static void clearIf(ServerLevel lvl, BlockPos pos, Block... blocks) {
        BlockState s = lvl.getBlockState(pos);
        for (Block b : blocks) if (s.is(b)) { set(lvl, pos, Blocks.AIR.defaultBlockState()); return; }
    }

    private static void set(ServerLevel lvl, BlockPos pos, BlockState state) { lvl.setBlock(pos, state, 3); }

    /**
     * Tom's Storage (Fabric) drops new items into the first barrel with a free slot instead of topping up a matching
     * stack in another barrel, so the same item ends up split across the wall. Every 5 s, while a player is home with
     * no menu open, merge the wall's partial stacks. Only rewrites the wall when a merge actually happened.
     */
    static void tick(net.minecraft.server.MinecraftServer server) {
        if (server.getTickCount() % 100 != 0) return;
        ServerLevel lvl = server.overworld();
        BlockPos c = new BlockPos(lvl.getSharedSpawnPos().getX(), Y, lvl.getSharedSpawnPos().getZ());
        boolean home = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            home |= p.level() == lvl && p.containerMenu == p.inventoryMenu && p.blockPosition().distSqr(c) < 48 * 48;
        if (!home || !lvl.isLoaded(c.offset(0, 0, WALL_Z))) return;
        BaseBots.sync(server);

        java.util.List<net.minecraft.world.Container> wall = new java.util.ArrayList<>();
        for (int dx = -WALL_HALF; dx <= WALL_HALF; dx++)
            for (int dy = 1; dy <= WALL_HEIGHT; dy++)
                if (lvl.getBlockEntity(c.offset(dx, dy, WALL_Z)) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity b) wall.add(b);

        java.util.List<net.minecraft.world.item.ItemStack> merged = new java.util.ArrayList<>();
        int before = 0;
        for (var inv : wall)
            for (int i = 0; i < inv.getContainerSize(); i++) {
                var s = inv.getItem(i).copy();
                if (s.isEmpty()) continue;
                before++;
                for (var m : merged) {
                    if (s.isEmpty()) break;
                    if (m.getCount() < m.getMaxStackSize() && net.minecraft.world.item.ItemStack.isSameItemSameTags(m, s)) {
                        int move = Math.min(s.getCount(), m.getMaxStackSize() - m.getCount());
                        m.grow(move);
                        s.shrink(move);
                    }
                }
                if (!s.isEmpty()) merged.add(s);
            }
        if (merged.size() >= before) return; // nothing to merge

        // Fewer stacks than before, so they always fit back in the same barrels.
        var it = merged.iterator();
        for (var inv : wall) {
            for (int i = 0; i < inv.getContainerSize(); i++) inv.setItem(i, it.hasNext() ? it.next() : net.minecraft.world.item.ItemStack.EMPTY);
            inv.setChanged();
        }
    }

    private Base() {}
}
