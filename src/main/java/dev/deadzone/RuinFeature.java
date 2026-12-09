package dev.deadzone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Small lootable ruins built block by block.
 * ponytail: procedural boxes, not real structures; no /locate and no variety beyond random damage.
 * Move to jigsaw structures with NBT templates if you want hand-built buildings.
 */
public class RuinFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation HOUSE_LOOT = new ResourceLocation(Deadzone.MODID, "chests/house");
    private static final ResourceLocation MILITARY_LOOT = new ResourceLocation(Deadzone.MODID, "chests/military");
    private static final int R = 3; // half-width: 7x7 footprint, stays well inside the 3x3 chunk area a feature may write to

    private final boolean military;

    public RuinFeature(boolean military) {
        super(NoneFeatureConfiguration.CODEC);
        this.military = military;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel lvl = ctx.level();
        BlockPos o = ctx.origin();
        RandomSource r = ctx.random();

        // Needs dry, roughly flat ground: all four corners within 2 blocks of the center height.
        if (!lvl.getFluidState(o.below()).isEmpty() || !lvl.getBlockState(o.below()).isFaceSturdy(lvl, o.below(), Direction.UP)) return false;
        for (int dx = -R; dx <= R; dx += 2 * R)
            for (int dz = -R; dz <= R; dz += 2 * R) {
                int h = lvl.getHeight(Heightmap.Types.WORLD_SURFACE_WG, o.getX() + dx, o.getZ() + dz);
                if (Math.abs(h - o.getY()) > 2 || !lvl.getFluidState(new BlockPos(o.getX() + dx, h - 1, o.getZ() + dz)).isEmpty()) return false;
            }

        for (int dx = -R; dx <= R; dx++)
            for (int dz = -R; dz <= R; dz++) {
                BlockPos col = o.offset(dx, 0, dz);
                boolean edge = Math.abs(dx) == R || Math.abs(dz) == R;
                boolean corner = Math.abs(dx) == R && Math.abs(dz) == R;
                boolean doorway = dz == -R && dx == 0;

                // Foundation down to solid ground (max 4), then the floor.
                for (int dy = 2; dy <= 5 && !lvl.getBlockState(col.below(dy)).isSolid(); dy++) set(lvl, col.below(dy), Blocks.COBBLESTONE.defaultBlockState());
                set(lvl, col.below(), floor(r));

                int wallHeight = military ? 1 : 4;
                for (int dy = 0; dy < 5; dy++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (edge && !doorway && dy < wallHeight) {
                        // Corners stay intact; other wall blocks are missing more often the higher up they are.
                        boolean broken = !corner && r.nextFloat() < (military ? 0.2f : 0.12f + dy * 0.14f);
                        boolean window = !military && !corner && dy == 1 && (dx == 0 || dz == 0);
                        if (!broken && !window) s = wall(r);
                    }
                    set(lvl, col.above(dy), s);
                }
            }

        ResourceLocation loot = military ? MILITARY_LOOT : HOUSE_LOOT;
        chest(lvl, r, o.offset(R - 1, 0, R - 1), Blocks.CHEST.defaultBlockState(), loot);
        if (military) {
            chest(lvl, r, o.offset(-R + 1, 0, R - 1), Blocks.CHEST.defaultBlockState(), loot);
            chest(lvl, r, o.offset(0, 0, R - 1), Blocks.BARREL.defaultBlockState(), HOUSE_LOOT);
            set(lvl, o, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
            for (int dx = -1; dx <= 1; dx += 2) { // two soldiers on guard
                Gunman guard = Deadzone.SOLDIER.get().create(lvl.getLevel());
                if (guard == null) continue;
                BlockPos at = o.offset(dx, 0, -1);
                guard.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360f, 0f);
                guard.finalizeSpawn(lvl, lvl.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null, null);
                guard.setPersistenceRequired();
                lvl.addFreshEntityWithPassengers(guard);
            }
        } else {
            set(lvl, o.offset(-R + 1, 0, R - 1), Blocks.CRAFTING_TABLE.defaultBlockState());
            set(lvl, o.offset(-R + 1, 2, -R + 1), Blocks.COBWEB.defaultBlockState());
            set(lvl, o.offset(R - 1, 2, -R + 1), Blocks.COBWEB.defaultBlockState());
        }
        return true;
    }

    private BlockState floor(RandomSource r) {
        if (military) return (r.nextInt(4) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
        return (r.nextInt(5) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.SPRUCE_PLANKS).defaultBlockState();
    }

    private BlockState wall(RandomSource r) {
        if (military) return Blocks.MUD_BRICKS.defaultBlockState(); // sandbag line
        return (r.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState();
    }

    private static void chest(WorldGenLevel lvl, RandomSource r, BlockPos pos, BlockState state, ResourceLocation loot) {
        set(lvl, pos, state);
        RandomizableContainerBlockEntity.setLootTable(lvl, r, pos, loot);
    }

    private static void set(WorldGenLevel lvl, BlockPos pos, BlockState state) {
        lvl.setBlock(pos, state, 2);
    }
}
