package dev.deadzone;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.Map;

/** Skill (sk_*), passive (pa_*) and movement (mv_*) sounds, made by deadzone/tools/sfx/pack.ts. Looked up by file name. */
final class AbilitySounds {
    private static final Map<String, SoundEvent> ALL = new HashMap<>();

    static final String[] NAMES = {
            "sk_rewind", "sk_swap", "sk_anchor_set", "sk_anchor_snap", "sk_slam_hit", "sk_ready",
            "ui_click", "ui_confirm", "ui_complete", "ui_tick", "ui_data",
            "pa_vampire",
            "mv_slide", "mv_jump", "mv_land", "mv_speed"};

    static void register() {
        for (String n : NAMES) {
            ResourceLocation rl = new ResourceLocation(Deadzone.MODID, n);
            ALL.put(n, Registry.register(BuiltInRegistries.SOUND_EVENT, rl, SoundEvent.createVariableRangeEvent(rl)));
        }
    }

    static SoundEvent get(String name) { return ALL.get(name); }

    private AbilitySounds() {}
}
