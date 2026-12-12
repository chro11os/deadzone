package dev.deadzone;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** Third person (Shoulder Surfing) is the default view; aiming a gun switches to first person until you let go, and one key jumps straight to first person and back, skipping F5's cycle. */
final class CameraKey {
    /** The view to return to when you stop aiming; null while not aiming from third person. */
    private static CameraType beforeAim;

    static void register() {
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.deadzone.firstperson", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.deadzone"));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean aim = mc.player != null && mc.screen == null && Enchanter.isGun(mc.player.getMainHandItem()) && DeadzoneClient.aiming();
            if (aim && beforeAim == null && mc.options.getCameraType() != CameraType.FIRST_PERSON) {
                beforeAim = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            } else if (!aim && beforeAim != null) {
                if (mc.options.getCameraType() == CameraType.FIRST_PERSON) mc.options.setCameraType(beforeAim);
                beforeAim = null;
            }
            while (key.consumeClick())
                mc.options.setCameraType(mc.options.getCameraType() == CameraType.FIRST_PERSON ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        });
    }
}
