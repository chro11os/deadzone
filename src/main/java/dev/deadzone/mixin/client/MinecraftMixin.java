package dev.deadzone.mixin.client;

import dev.deadzone.Lobby;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every time the game would show the title screen (startup, leaving a world), show the lobby instead. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen deadzone$lobby(Screen screen) {
        return screen instanceof TitleScreen ? new Lobby() : screen;
    }
}
