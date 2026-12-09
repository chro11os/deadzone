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
        fence(lvl, c); // every join: cheap, only fills air, so existing base worlds get it too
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
    private static void fence(ServerLevel lvl, BlockPos c) {
        int r = HALF + 1;
        for (int i = -r; i <= r; i++)
            for (int dy = 1; dy <= 3; dy++) {
                fill(lvl, c.offset(i, dy, -r), Blocks.BARRIER.defaultBlockState());
                fill(lvl, c.offset(i, dy, r), Blocks.BARRIER.defaultBlockState());
                fill(lvl, c.offset(-r, dy, i), Blocks.BARRIER.defaultBlockState());
                fill(lvl, c.offset(r, dy, i), Blocks.BARRIER.defaultBlockState());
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
