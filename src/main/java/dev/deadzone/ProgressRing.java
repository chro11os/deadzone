package dev.deadzone;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/** A ring around the crosshair that fills while you reload or eat/drink, and disappears when it's done. */
final class ProgressRing {
    private static final int SEGMENTS = 64, RADIUS = 16, RELOAD = 0xFFE8E8E8, EAT = 0xFF6AD04A;

    // TaCZ is reflection-only (see Tacz.java). The reload state only gives the time left in the current stage, not the total.
    private static Method from, getState, getType, getCount, isReloading, isFinishing, isEmptyReload;
    private static boolean tried, ok;

    // Reload tracking. Stage 1 is feeding the mags, stage 2 is finishing. Durations come from the first sample of each stage.
    private static final Map<String, long[]> LEARNED = new HashMap<>(); // gun + reload kind -> {feeding ms, finishing ms}
    private static int stage;
    private static long stageStart, stageDur;
    private static long[] seen = new long[2];
    private static String key = "";

    static void render(GuiGraphics g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.options.hideGui || mc.screen != null) return;
        float progress = reloadProgress(p);
        int color = RELOAD;
        if (progress < 0 && p.isUsingItem()) {
            ItemStack s = p.getUseItem();
            UseAnim anim = s.getUseAnimation();
            if (anim == UseAnim.EAT || anim == UseAnim.DRINK) {
                int total = s.getUseDuration();
                progress = total <= 0 ? 0 : (total - p.getUseItemRemainingTicks() + partialTick) / total;
                color = EAT;
            }
        }
        if (progress < 0) return;
        draw(g, g.guiWidth() / 2f, g.guiHeight() / 2f, Mth.clamp(progress, 0, 1), color);
    }

    private static void draw(GuiGraphics g, float cx, float cy, float progress, int color) {
        int lit = Math.round(progress * SEGMENTS);
        for (int i = 0; i < SEGMENTS; i++) {
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(i * 360f / SEGMENTS));
            g.fill(-1, -RADIUS - 1, 1, -RADIUS + 2, i < lit ? color : 0x50000000);
            g.pose().popPose();
        }
    }

    /** 0 to 1 while reloading, -1 when not (or TaCZ is missing). */
    private static float reloadProgress(Player p) {
        if (!init()) return -1;
        try {
            Object state = getState.invoke(from.invoke(null, p));
            Object type = getType.invoke(state);
            if (!(boolean) isReloading.invoke(type)) {
                // Only learn from a reload that ran through its whole finishing stage.
                if (stage == 2 && System.currentTimeMillis() - stageStart >= stageDur * 0.9 && seen[0] > 0 && seen[1] > 0) LEARNED.put(key, seen.clone());
                stage = 0;
                return -1;
            }
            long now = System.currentTimeMillis();
            int nowStage = (boolean) isFinishing.invoke(type) ? 2 : 1;
            if (nowStage != stage) {
                if (stage == 0) {
                    seen = new long[2];
                    key = gunId(p) + ((boolean) isEmptyReload.invoke(type) ? "/empty" : "/tactical");
                }
                stage = nowStage;
                stageStart = now;
                long cd = (long) getCount.invoke(state);
                stageDur = cd > 0 ? cd : 500;
                seen[stage - 1] = stageDur;
            }
            long[] known = LEARNED.get(key);
            float feeding = known != null ? known[0] : seen[0], finishing = known != null ? known[1] : seen[1] > 0 ? seen[1] : feeding * 0.4f;
            float w = feeding / (feeding + finishing); // share of the ring the feeding stage takes
            float frac = Mth.clamp((now - stageStart) / (float) stageDur, 0, 1);
            return stage == 1 ? w * frac : w + (1 - w) * frac;
        } catch (ReflectiveOperationException e) {
            ok = false;
            return -1;
        }
    }

    private static String gunId(Player p) {
        ItemStack s = p.getMainHandItem();
        return s.hasTag() ? s.getTag().getString("GunId") : "";
    }

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        try {
            Class<?> op = Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Class<?> rs = Class.forName("com.tacz.guns.api.entity.ReloadState");
            Class<?> st = Class.forName("com.tacz.guns.api.entity.ReloadState$StateType");
            from = op.getMethod("fromLivingEntity", net.minecraft.world.entity.LivingEntity.class);
            getState = op.getMethod("getSynReloadState");
            getType = rs.getMethod("getStateType");
            getCount = rs.getMethod("getCountDown");
            isReloading = st.getMethod("isReloading");
            isFinishing = st.getMethod("isReloadFinishing");
            isEmptyReload = st.getMethod("isReloadingEmpty");
            ok = true;
        } catch (ReflectiveOperationException e) {
            ok = false;
        }
        return ok;
    }

    private ProgressRing() {}
}
