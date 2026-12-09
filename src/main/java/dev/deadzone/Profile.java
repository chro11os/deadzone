package dev.deadzone;

import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Data that follows the player across every world: money (Bank) and ranks and stats (Ranks), saved in
 * config/deadzone/<name>.dat instead of inside a world. Same file format as a world's data/ files.
 * Saved every 20 seconds when changed and when the world closes.
 */
final class Profile {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, SavedData> LOADED = new HashMap<>();

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> { if (server.getTickCount() % 400 == 0) saveAll(); });
        // world.lock (holding our PID) tells the market app a world is open: it goes view-only, because we'd overwrite
        // its money changes from memory. On close, drop the cache so edits it makes in between are read fresh.
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                File lock = file("world").toPath().resolveSibling("world.lock").toFile();
                lock.getParentFile().mkdirs();
                java.nio.file.Files.writeString(lock.toPath(), String.valueOf(ProcessHandle.current().pid()));
            } catch (IOException e) {
                LOGGER.warn("Couldn't write world.lock", e);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            saveAll();
            LOADED.clear();
            file("world").toPath().resolveSibling("world.lock").toFile().delete();
        });
    }

    @SuppressWarnings("unchecked")
    static <T extends SavedData> T get(String name, Function<CompoundTag, T> load, Supplier<T> create) {
        return (T) LOADED.computeIfAbsent(name, n -> {
            File file = file(n);
            if (file.exists()) {
                try {
                    return load.apply(NbtIo.readCompressed(file).getCompound("data"));
                } catch (IOException | RuntimeException e) {
                    // Don't start from zero over a bad read: that would overwrite the real file on the next save.
                    throw new IllegalStateException("Couldn't read " + file + "; fix or delete it", e);
                }
            }
            return create.get();
        });
    }

    private static void saveAll() {
        LOADED.forEach((name, data) -> {
            if (!data.isDirty()) return;
            File file = file(name);
            file.getParentFile().mkdirs();
            data.save(file); // writes {data: ..., DataVersion} and clears the dirty flag
            LOGGER.debug("Saved {}", file);
        });
    }

    private static File file(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve("deadzone/" + name + ".dat").toFile();
    }

    private Profile() {}
}
