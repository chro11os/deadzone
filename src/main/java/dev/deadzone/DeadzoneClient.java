package dev.deadzone;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import org.lwjgl.glfw.GLFW;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import java.util.concurrent.ConcurrentHashMap;

/** Fabric client entrypoint: renderers, packet receivers, HUD and hotbar hooks. */
public final class DeadzoneClient implements ClientModInitializer {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitializeClient() {
        renderers();

        ClientPlayNetworking.registerGlobalReceiver(KillFeed.PACKET, (client, handler, buf, sender) -> {
            KillFeed.Kill kill = KillFeed.Kill.read(buf); // read on the network thread, apply on the client thread
            client.execute(() -> KillFeedHud.add(kill));
        });
        ClientPlayNetworking.registerGlobalReceiver(HitIndicator.PACKET, (client, handler, buf, sender) -> {
            HitIndicator.Hit hit = HitIndicator.Hit.read(buf);
            client.execute(() -> HitIndicator.Client.add(hit));
        });
        ClientPlayNetworking.registerGlobalReceiver(HitFeedback.PACKET, (client, handler, buf, sender) -> {
            byte kind = buf.readByte();
            boolean headshot = buf.readBoolean();
            byte result = buf.readByte();
            client.execute(() -> HitFeedback.Client.onPacket(kind, headshot, result));
        });
        ClientPlayNetworking.registerGlobalReceiver(Extraction.PACKET, (client, handler, buf, sender) -> {
            long[] exits = buf.readLongArray();
            client.execute(() -> Compass.exits = exits);
        });
        ClientPlayNetworking.registerGlobalReceiver(Bank.PACKET, (client, handler, buf, sender) -> {
            long balance = buf.readLong();
            client.execute(() -> Compass.balance = balance);
        });
        ClientPlayNetworking.registerGlobalReceiver(Ranks.PACKET, (client, handler, buf, sender) -> {
            long xp = buf.readLong(), pending = buf.readLong();
            boolean promoted = buf.readBoolean();
            long[] stats = new long[Ranks.Client.STAT_KEYS.length];
            for (int i = 0; i < stats.length; i++) stats[i] = buf.readLong();
            String clan = buf.readUtf();
            int season = buf.readVarInt(), n = buf.readVarInt();
            int[] seasons = new int[n];
            long[] peaks = new long[n];
            for (int i = 0; i < n; i++) { seasons[i] = buf.readVarInt(); peaks[i] = buf.readLong(); }
            client.execute(() -> {
                Ranks.Client.stats = stats;
                Ranks.Client.season = season;
                Ranks.Client.clan = clan;
                Ranks.Client.historySeasons = seasons;
                Ranks.Client.historyPeaks = peaks;
                Ranks.Client.onPacket(xp, pending, promoted);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(RaidEvents.SUMMARY, (client, handler, buf, sender) -> RaidEvents.Client.onPacket(buf));
        ClientPlayNetworking.registerGlobalReceiver(Contracts.PACKET, (client, handler, buf, sender) -> Contracts.Client.onPacket(buf));
        ClientPlayNetworking.registerGlobalReceiver(RaidEvents.AIRDROP, (client, handler, buf, sender) -> {
            long pos = buf.readLong();
            client.execute(() -> RaidEvents.Client.airdrop = pos);
        });
        ClientPlayNetworking.registerGlobalReceiver(Roulette.OPEN, (client, handler, buf, sender) -> client.execute(Roulette.Client::open));
        ClientPlayNetworking.registerGlobalReceiver(Faction.STATE, (client, handler, buf, sender) -> {
            boolean open = buf.readBoolean();
            Faction.FactionView view = Faction.FactionView.read(buf);
            client.execute(() -> FactionScreen.onState(open, view));
        });
        ClientPlayNetworking.registerGlobalReceiver(Roulette.RESULT, (client, handler, buf, sender) -> {
            int n = buf.readVarInt();
            boolean won = buf.readBoolean();
            long amount = buf.readLong();
            client.execute(() -> Roulette.Client.onResult(n, won, amount));
        });
        HudRenderCallback.EVENT.register(Ranks.Client::render);
        HudRenderCallback.EVENT.register(RaidEvents.Client::render);
        ExitBeams.register();
        AimAssist.register();
        AbilityClient.register();
        CardsClient.register();
        CameraKey.register();
        MoveSounds.register();
        StationLabels.register();
        net.minecraft.client.gui.screens.MenuScreens.register(Enchanter.TYPE, Enchanter.Screen::new);
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(Enchanter::tooltip);
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(Rarity::tooltip); // after Enchanter, so it ends up right under the name
        HudRenderCallback.EVENT.register(HitFeedback.Client::render);
        HudRenderCallback.EVENT.register(ProgressRing::render);
        ClientPlayNetworking.registerGlobalReceiver(Medals.PACKET, (client, handler, buf, sender) -> Medals.Client.onPacket(buf));
        HudRenderCallback.EVENT.register(Medals.Client::render);
        HudRenderCallback.EVENT.register(Career::render);

        HudRenderCallback.EVENT.register(KillFeedHud::render);
        HudRenderCallback.EVENT.register(HitIndicator.Client::render);
        HudRenderCallback.EVENT.register(Compass::render);
        // Auto sprint: act as if sprint is always held (vanilla only sprints while moving forward). Not mid-slide.
        ClientTickEvents.START_CLIENT_TICK.register(mc -> mc.options.keySprint.setDown(mc.player != null && !Slide.active(mc.player)));
        ClientTickEvents.START_CLIENT_TICK.register(DeadzoneClient::syncAimKey);
        ClientTickEvents.START_CLIENT_TICK.register(TwoSlotHotbar::swallowHiddenSlotKeys);
        ClientTickEvents.END_CLIENT_TICK.register(TwoSlotHotbar::clampSelection);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null) return;
            StepUp.tickClient(mc.player);
            GrappleGrace.update(mc.player);
        });
        ClientTickEvents.END_CLIENT_TICK.register(Stamina::tick);        // The hotbar and the hearts/food/armor are replaced through GuiMixin, the scroll wheel through MouseHandlerMixin.
    }

    private static void renderers() {
        EntityRendererRegistry.register(Deadzone.LOOT_BOX.get(), ctx -> new EntityRenderer<LootBox>(ctx) {
            private final ItemStack icon = new ItemStack(Items.BARREL);

            @Override
            public ResourceLocation getTextureLocation(LootBox box) { return InventoryMenu.BLOCK_ATLAS; }

            @Override
            public void render(LootBox box, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
                pose.pushPose();
                pose.translate(0, 0.25, 0);
                pose.mulPose(Axis.YP.rotationDegrees(-yaw));
                pose.scale(2f, 2f, 2f); // the "ground" item transform is a quarter block; bring it up to half a block
                ctx.getItemRenderer().renderStatic(icon, ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffers, box.level(), box.getId());
                pose.popPose();
                super.render(box, yaw, partialTick, pose, buffers, light); // name tag
            }
        });
        gunman(Deadzone.SOLDIER.get());
        gunman(Deadzone.BANDIT.get());
        // Base bots: a stock skin per worker, fixed ones for the trader and the quest giver.
        EntityRendererRegistry.register(Deadzone.BASE_BOT.get(), ctx -> new HumanoidMobRenderer<BaseBot, HumanoidModel<BaseBot>>(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f) {
            @Override
            public ResourceLocation getTextureLocation(BaseBot b) {
                String role = b.role();
                String[] workers = {"steve", "kai", "noor", "sunny", "ari", "efe"};
                String name = role.equals("trader") ? "makena" : role.equals("quest") ? "zuri" : workers[Math.floorMod(b.getUUID().hashCode(), workers.length)];
                return new ResourceLocation("textures/entity/player/wide/" + name + ".png");
            }
        });
        // The Hologram skill: you, in your own skin and gear.
        EntityRendererRegistry.register(Deadzone.HOLOGRAM.get(), ctx -> new HumanoidMobRenderer<Hologram, HumanoidModel<Hologram>>(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f) {
            {
                addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                        new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
            }

            @Override
            public ResourceLocation getTextureLocation(Hologram h) {
                return Minecraft.getInstance().player.getSkinTextureLocation();
            }
        });
    }

    /** The skin a soldier or bandit wears: a PNG from the faction's folder if there is one, else its username's skin. */
    static ResourceLocation gunmanSkin(boolean bandit, java.util.UUID id, String username) {
        List<ResourceLocation> files = folderSkins(bandit ? "bandit" : "soldier");
        if (!files.isEmpty()) return files.get(Math.floorMod(id.hashCode(), files.size())); // stable per enemy, no syncing needed
        ResourceLocation fallback = new ResourceLocation("textures/entity/player/wide/" + (bandit ? "kai" : "steve") + ".png");
        return username.isEmpty() ? fallback : skin(username, fallback);
    }

    /** Soldiers and bandits: player-shaped model, vanilla skins, dyed armor on top, gun raised while fighting. */
    private static void gunman(EntityType<Gunman> type) {
        EntityRendererRegistry.register(type, ctx -> new HumanoidMobRenderer<Gunman, HumanoidModel<Gunman>>(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f) {
            {
                addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                        new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
            }

            @Override
            public ResourceLocation getTextureLocation(Gunman g) { return gunmanSkin(g.bandit(), g.getUUID(), g.skin()); }

            @Override
            public void render(Gunman g, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
                model.rightArmPose = g.isAggressive() ? HumanoidModel.ArmPose.BOW_AND_ARROW : HumanoidModel.ArmPose.ITEM;
                super.render(g, yaw, partialTick, pose, buffers, light);
            }

            /** Downed (swimming pose on land): lie flat like a crawling player. Same as PlayerRenderer's crawl. */
            @Override
            protected void setupRotations(Gunman g, PoseStack pose, float age, float yaw, float partialTick) {
                super.setupRotations(g, pose, age, yaw, partialTick);
                if (g.sliding()) { // lean back onto the ground, feet first
                    pose.translate(0f, 0.15f, 0f);
                    pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(60f));
                }
                float swim = g.getSwimAmount(partialTick);
                if (swim <= 0) return;
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(net.minecraft.util.Mth.lerp(swim, 0f, -90f)));
                if (g.isVisuallySwimming()) pose.translate(0f, -1f, 0.3f);
            }
        });
    }

    private static final Map<String, List<ResourceLocation>> FOLDER_SKINS = new ConcurrentHashMap<>();

    /**
     * The PNGs in config/deadzone/skins/&lt;faction&gt;/, uploaded as textures the first time they're needed (render thread).
     * Makes the folder so players can find it. ponytail: read once per game start; restart to pick up new files.
     */
    private static List<ResourceLocation> folderSkins(String faction) {
        return FOLDER_SKINS.computeIfAbsent(faction, f -> {
            List<ResourceLocation> out = new ArrayList<>();
            Path dir = FabricLoader.getInstance().getConfigDir().resolve("deadzone/skins/" + f);
            try {
                Files.createDirectories(dir);
                List<Path> pngs;
                try (Stream<Path> files = Files.list(dir)) {
                    pngs = files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).sorted().toList();
                }
                for (Path png : pngs) {
                    try (InputStream in = Files.newInputStream(png)) {
                        NativeImage img = NativeImage.read(in);
                        if (img.getWidth() != 64 || img.getHeight() != 64) { // old 64x32 skins would be drawn scrambled
                            LOGGER.warn("Deadzone: skipping skin {}: it is {}x{}, needs 64x64", png, img.getWidth(), img.getHeight());
                            img.close();
                            continue;
                        }
                        ResourceLocation id = new ResourceLocation(Deadzone.MODID, "skins/" + f + "/" + out.size());
                        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
                        out.add(id);
                    } catch (IOException e) {
                        LOGGER.warn("Deadzone: can't read skin {}: {}", png, e.getMessage());
                    }
                }
            } catch (IOException e) {
                LOGGER.warn("Deadzone: can't read skin folder {}: {}", dir, e.getMessage());
            }
            LOGGER.info("Deadzone: {} {} skins from {}", out.size(), f, dir);
            return out;
        });
    }

    private static final GameProfile PENDING = new GameProfile(null, "pending");
    private static final Map<String, GameProfile> PROFILES = new ConcurrentHashMap<>();

    /**
     * Skin for a Minecraft username, fetched the same way player heads do it. Returns the fallback until it has loaded.
     * ponytail: always drawn on the wide-arm model, so slim (Alex-style) skins show a thin stripe on the arms.
     */
    private static ResourceLocation skin(String username, ResourceLocation fallback) {
        GameProfile profile = PROFILES.get(username);
        if (profile == null) {
            PROFILES.put(username, PENDING);
            SkullBlockEntity.updateGameprofile(new GameProfile(null, username), filled -> PROFILES.put(username, filled));
            return fallback;
        }
        return profile == PENDING ? fallback : Minecraft.getInstance().getSkinManager().getInsecureSkinLocation(profile);
    }

    static boolean aiming() { return aimKey != null && aimKey.isDown(); }

    private static KeyMapping aimKey;
    private static boolean aimKeySearched;

    /**
     * TaCZ hold-to-aim reads its aim key's isDown(). Vanilla only tracks held state for one binding per key, and right
     * mouse also belongs to "use item", so the aim key never reads as held on Fabric (Forge allows sharing). Feed it the
     * raw button state instead.
     */
    private static void syncAimKey(Minecraft mc) {
        if (!aimKeySearched) {
            aimKeySearched = true;
            for (KeyMapping k : mc.options.keyMappings) if (k.getName().equals("key.tacz.aim.desc")) aimKey = k;
        }
        if (aimKey == null) return;
        InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(aimKey);
        long win = mc.getWindow().getWindow();
        boolean down = mc.screen == null && key.getValue() != -1 && (key.getType() == InputConstants.Type.MOUSE
                ? GLFW.glfwGetMouseButton(win, key.getValue()) == GLFW.GLFW_PRESS
                : InputConstants.isKeyDown(win, key.getValue()));
        // Only clear what we set, so a controller (Controlify) holding the aim binding isn't cancelled every tick.
        if (down) { aimKey.setDown(true); aimKeyOurs = true; }
        else if (aimKeyOurs) { aimKey.setDown(false); aimKeyOurs = false; }
    }

    private static boolean aimKeyOurs;
}
