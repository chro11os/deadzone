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
            "sk_rewind", "sk_swap", "sk_yank", "sk_anchor_set", "sk_anchor_snap", "sk_slam_dive", "sk_slam_hit", "sk_disguise",
            "sk_turncoat", "sk_hologram", "sk_flare", "sk_bait", "sk_debt", "sk_debt_collect", "sk_blood", "sk_one_arm",
            "sk_one_miss", "sk_double_arm", "sk_double_win", "sk_double_lose", "sk_home", "sk_ready",
            "pa_thick", "pa_light", "pa_vampire", "pa_scavenger", "pa_recharge", "pa_quick",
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
