package dev.lumenar;

import dev.lumenar.config.LumenarConfig;
import dev.lumenar.gui.LumenarScreen;
import dev.lumenar.gui.LumenarTitle;
import dev.lumenar.module.Accounts;
import dev.lumenar.module.Effects;
import dev.lumenar.module.Modules;
import dev.lumenar.module.Zoom;
import dev.lumenar.render.HudRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class LumenarClient implements ClientModInitializer {
    public static final String MOD_ID = "lumenar";

    private static KeyBinding openMenu;
    private static KeyBinding addWaypoint;
    private static KeyBinding clearWaypoints;
    private static KeyBinding zoomKey;
    private static boolean startApplied;

    public static boolean zoomDown() {
        return zoomKey != null && zoomKey.isPressed();
    }

    @Override
    public void onInitializeClient() {
        LumenarConfig.load();
        Modules.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lumenar.open_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        addWaypoint = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lumenar.add_waypoint", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
        clearWaypoints = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lumenar.clear_waypoints", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category));

        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lumenar.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!startApplied) {
                startApplied = true;
                String nick = LumenarConfig.get().lastNick;
                if (nick != null && !nick.isEmpty()) Accounts.apply(client, nick);
            }
            while (openMenu.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new LumenarScreen());
            }
            while (addWaypoint.wasPressed()) {
                Effects.addWaypoint(client, "WP " + (LumenarConfig.get().waypoints.size() + 1));
            }
            while (clearWaypoints.wasPressed()) {
                LumenarConfig.get().waypoints.clear();
                LumenarConfig.save();
            }
            if (client.currentScreen instanceof TitleScreen && !LumenarTitle.useVanilla) {
                Modules.Mod ui = Modules.get("Interface");
                if (ui != null && ui.bool("Custom main menu")) {
                    client.setScreen(new LumenarTitle());
                }
            }
        });

        Effects.init();
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            Effects.restore(client);
            Zoom.restore(client);
            Modules.save();
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.MISC_OVERLAYS,
                Identifier.of(MOD_ID, "hud"),
                HudRenderer::render
        );

        HudElementRegistry.replaceElement(
                VanillaHudElements.CROSSHAIR,
                original -> (ctx, tickCounter) -> {
                    if (Modules.on("Crosshair")) HudRenderer.crosshair(ctx);
                    else original.render(ctx, tickCounter);
                }
        );
    }
}
