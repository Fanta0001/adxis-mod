package com.adxis.utilitys;

import com.adxis.utilitys.combat.Combat;
import com.adxis.utilitys.config.EspConfig;
import com.adxis.utilitys.esp.EspRenderer;
import com.adxis.utilitys.gui.ClickGuiScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AdxiSUtilityS implements ClientModInitializer {
    public static final String MOD_ID = "adxis-utilitys";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        EspConfig.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
        KeyBinding menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.adxis-utilitys.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

        ClientTickEvents.START_CLIENT_TICK.register(Combat::tick);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new ClickGuiScreen(menuKey));
                }
            }
            EspConfig config = EspConfig.get();
            if (client.currentScreen == null) {
                long window = client.getWindow().getHandle();
                if (config.espToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.espToggleKey) == GLFW.GLFW_PRESS
                        && config.espKeyWasDown == false) {
                    config.master = !config.master;
                    config.espKeyWasDown = true;
                    EspConfig.save();
                } else if (config.espToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.espToggleKey) == GLFW.GLFW_RELEASE) {
                    config.espKeyWasDown = false;
                }
                if (config.maceSwapToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.maceSwapToggleKey) == GLFW.GLFW_PRESS
                        && !config.maceSwapKeyWasDown) {
                    config.maceSwap = !config.maceSwap;
                    config.maceSwapKeyWasDown = true;
                    EspConfig.save();
                } else if (config.maceSwapToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.maceSwapToggleKey) == GLFW.GLFW_RELEASE) {
                    config.maceSwapKeyWasDown = false;
                }
                if (config.stunSlamToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.stunSlamToggleKey) == GLFW.GLFW_PRESS
                        && !config.stunSlamKeyWasDown) {
                    config.stunSlamKeyWasDown = true;
                    if (config.stunSlam) Combat.startStunSlam();
                } else if (config.stunSlamToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.stunSlamToggleKey) == GLFW.GLFW_RELEASE) {
                    config.stunSlamKeyWasDown = false;
                }
                if (config.pearlCatchToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.pearlCatchToggleKey) == GLFW.GLFW_PRESS
                        && !config.pearlCatchKeyWasDown) {
                    config.pearlCatchKeyWasDown = true;
                    if (config.pearlCatch) Combat.startPearlCatch();
                } else if (config.pearlCatchToggleKey > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(window, config.pearlCatchToggleKey) == GLFW.GLFW_RELEASE) {
                    config.pearlCatchKeyWasDown = false;
                }
            }
        });

        // Gizmos, die hier erzeugt werden, gelten genau für den aktuellen Frame.
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> EspRenderer.render());
    }
}
