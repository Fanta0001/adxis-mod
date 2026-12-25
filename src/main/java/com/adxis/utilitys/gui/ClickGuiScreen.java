package com.adxis.utilitys.gui;

import com.adxis.utilitys.config.EspConfig;
import com.adxis.utilitys.esp.CreatureKind;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

public class ClickGuiScreen extends Screen {
    private static final String[] TABS = {"Allgemein", "Spieler", "Monster", "Tiere", "Sonstige", "Mace Swap", "T-Bot", "Stun Slam", "Pearl Catch"};
    private static boolean espExpanded = true;
    private static boolean combatExpanded = true;
    private static final int ROW = 24;
    private static final int TAB_WIDTH = 112;
    private static final int ACCENT = 0xFF8B5CF6;
    private static final int BG = 0xFF0B0F19;
    private static final int PANEL = 0xFF111827;
    private static final int SURFACE = 0xFF1A2232;
    private static final int SURFACE_HOVER = 0xFF253047;
    private static final int TEXT = 0xFFF3F4F6;
    private static final int MUTED = 0xFF9CA3AF;
    private static int selectedTab = 0;

    private record Creature(String id, String name, CreatureKind kind) {
    }

    /** Ein anklickbarer Bereich, wird in jedem Frame neu aufgebaut. */
    private record Area(int x, int y, int width, java.util.function.DoubleConsumer action, boolean slider) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + ROW - 2;
        }
    }

    private final KeyBinding menuKey;
    private final List<Creature> creatures = new ArrayList<>();
    private final List<Area> areas = new ArrayList<>();
    private Area dragged;
    private String search = "";
    private int scroll;
    private int contentHeight;
    private int left, top, panelWidth, panelHeight;
    private int renderMouseX, renderMouseY;
    private String waitingForKey = null;

    public ClickGuiScreen(KeyBinding menuKey) {
        super(Text.literal("AdxiS Utilitys"));
        this.menuKey = menuKey;
    }

    @Override
    protected void init() {
        creatures.clear();
        for (EntityType<?> type : Registries.ENTITY_TYPE) {
            CreatureKind kind = CreatureKind.of(type);
            if (kind != CreatureKind.NONE) {
                creatures.add(new Creature(EntityType.getId(type).toString(), type.getName().getString(), kind));
            }
        }
        creatures.sort(Comparator.comparing(Creature::name));
        panelWidth = Math.min(540, width - 24);
        panelHeight = Math.min(360, height - 24);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xB8000000);
        context.fill(0, 0, width, 2, 0x443B82F6);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        renderMouseX = mouseX;
        renderMouseY = mouseY;
        areas.clear();

        // Modern dark window with a purple accent and a compact status header.
        context.fill(left, top, left + panelWidth, top + panelHeight, BG);
        context.fill(left, top, left + panelWidth, top + 32, 0xFF151C2B);
        context.fill(left, top, left + 3, top + panelHeight, ACCENT);
        context.fill(left + 3, top + 32, left + panelWidth, top + 33, 0xFF2A3448);
        context.drawTextWithShadow(textRenderer, "ADXiS", left + 12, top + 7, TEXT);
        context.drawText(textRenderer, "UTILITYS  /  CLIENT MENU", left + 59, top + 10, MUTED, false);
        int pillX = left + panelWidth - 68;
        context.fill(pillX, top + 7, pillX + 56, top + 24, 0xFF202C3D);
        context.fill(pillX + 6, top + 13, pillX + 11, top + 18, 0xFF34D399);
        context.drawText(textRenderer, "READY", pillX + 15, top + 11, 0xFFB7F7D8, false);

        // Hierarchical sidebar: ESP and Kampf are expandable profile groups.
        context.fill(left + 3, top + 33, left + TAB_WIDTH, top + panelHeight, PANEL);
        context.drawText(textRenderer, "PROFILE", left + 12, top + 43, 0xFF778399, false);
        int navX = left + 8;
        int navW = TAB_WIDTH - 14;
        int navY = top + 58;
        navY = profileHeader(context, navX, navY, navW, "ESP", espExpanded, true, mouseX, mouseY);
        if (espExpanded) {
            String[] espTabs = {"Allgemein", "Spieler", "Monster", "Tiere", "Sonstige"};
            for (int i = 0; i < espTabs.length; i++) {
                int tab = i;
                navY = navItem(context, navX + 8, navY, navW - 8, espTabs[i], selectedTab == tab, mouseX, mouseY, () -> {
                    selectedTab = tab;
                    scroll = 0;
                    search = "";
                });
            }
        }
        navY += 4;
        navY = profileHeader(context, navX, navY, navW, "Kampf", combatExpanded, false, mouseX, mouseY);
        if (combatExpanded) {
            navY = navItem(context, navX + 8, navY, navW - 8, "Mace Swap", selectedTab == 5, mouseX, mouseY, () -> {
                selectedTab = 5;
                scroll = 0;
                search = "";
            });
            navY = navItem(context, navX + 8, navY, navW - 8, "T-Bot", selectedTab == 6, mouseX, mouseY, () -> {
                selectedTab = 6;
                scroll = 0;
                search = "";
            });
            navY = navItem(context, navX + 8, navY, navW - 8, "Stun Slam", selectedTab == 7, mouseX, mouseY, () -> {
                selectedTab = 7; scroll = 0; search = "";
            });
            navY = navItem(context, navX + 8, navY, navW - 8, "Pearl Catch", selectedTab == 8, mouseX, mouseY, () -> {
                selectedTab = 8; scroll = 0; search = "";
            });
        }
        context.drawText(textRenderer, "RIGHT SHIFT", left + 12, top + panelHeight - 22, 0xFF778399, false);
        context.drawText(textRenderer, "zum Schließen", left + 12, top + panelHeight - 12, 0xFF778399, false);

        int x = left + TAB_WIDTH + 12;
        int w = panelWidth - TAB_WIDTH - 22;
        context.drawTextWithShadow(textRenderer, TABS[selectedTab], x, top + 43, TEXT);
        String[] hints = {"ESP / Übersicht und Darstellung", "ESP / Spieler hervorheben", "ESP / Feindliche Kreaturen", "ESP / Passive Kreaturen", "ESP / Weitere Entities", "Kampf / Mace Swap", "Kampf / T-Bot", "Kampf / Stun Slam", "Kampf / Pearl Catch"};
        context.drawText(textRenderer, hints[selectedTab], x, top + 56, MUTED, false);
        context.fill(x, top + 72, x + w, top + 73, 0xFF2A3448);

        int viewTop = top + 80;
        int viewBottom = top + panelHeight - 8;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - (viewBottom - viewTop))));
        int tabAreas = areas.size();
        context.enableScissor(x, viewTop, x + w, viewBottom);
        int end = drawContent(context, x, viewTop - scroll, w);
        context.disableScissor();
        contentHeight = end - (viewTop - scroll);
        areas.subList(tabAreas, areas.size()).removeIf(a -> a.y < viewTop || a.y + ROW - 2 > viewBottom);
    }

    private int profileHeader(DrawContext context, int x, int y, int w, String label, boolean expanded,
                              boolean espProfile, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + ROW - 2;
        context.fill(x, y, x + w, y + ROW - 2, hover ? SURFACE_HOVER : SURFACE);
        context.fill(x, y, x + 2, y + ROW - 2, espProfile ? ACCENT : 0xFF38BDF8);
        context.drawText(textRenderer, expanded ? "▾" : "▸", x + 8, y + 6, TEXT, false);
        context.drawText(textRenderer, label, x + 21, y + 6, TEXT, false);
        areas.add(new Area(x, y, w, v -> {
            if (espProfile) espExpanded = !espExpanded;
            else combatExpanded = !combatExpanded;
        }, false));
        return y + ROW;
    }

    private int navItem(DrawContext context, int x, int y, int w, String label, boolean selected,
                        int mouseX, int mouseY, Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + ROW - 2;
        context.fill(x, y, x + w, y + ROW - 2, selected ? 0xFF292342 : hover ? SURFACE_HOVER : PANEL);
        if (selected) context.fill(x, y + 3, x + 2, y + ROW - 5, ACCENT);
        context.drawText(textRenderer, label, x + 8, y + 6, selected ? TEXT : 0xFFD0D5DF, false);
        areas.add(new Area(x, y, w, v -> action.run(), false));
        return y + ROW - 1;
    }

    private int drawContent(DrawContext context, int x, int y, int w) {
        EspConfig config = EspConfig.get();
        if (selectedTab == 0) {
            y = toggle(context, x, y, w, "ESP insgesamt", config.master, () -> config.master = !config.master);
            y = keybind(context, x, y, w, "ESP Ein/Aus", config.espToggleKey, "esp");
            y = toggle(context, x, y, w, "Spielernamen", config.showNames, () -> config.showNames = !config.showNames);
            y = toggle(context, x, y, w, "Entfernung", config.showDistance, () -> config.showDistance = !config.showDistance);
            y = toggle(context, x, y, w, "Boxen füllen", config.fill, () -> config.fill = !config.fill);
            y = slider(context, x, y, w, "Max. Entfernung", config.maxDistance, 8, 512, v -> config.maxDistance = v);
            y = slider(context, x, y, w, "Linienbreite", config.lineWidth, 1, 6, v -> config.lineWidth = v);
            return slider(context, x, y, w, "Textgröße %", config.textSize, 50, 200, v -> config.textSize = v);
        }

        if (selectedTab == 5) {
            y = toggle(context, x, y, w, "Mace-Swap aktivieren", config.maceSwap, () -> config.maceSwap = !config.maceSwap);
            y = keybind(context, x, y, w, "Mace Swap Ein/Aus", config.maceSwapToggleKey, "mace");
            y = slider(context, x, y, w, "Min. Fallhöhe", config.maceFall, 2, 30, v -> config.maceFall = v);
            context.drawText(textRenderer, "Modul: Mace Swap", x + 8, y + 3, MUTED, false);
            return y + ROW;
        }
        if (selectedTab == 6) {
            y = toggle(context, x, y, w, "T-Bot aktivieren", config.tBot, () -> config.tBot = !config.tBot);
            y = slider(context, x, y, w, "Reichweite x0,1", config.tBotRange, 10, 30, v -> config.tBotRange = v);
            return slider(context, x, y, w, "Chance %", config.tBotChance, 1, 100, v -> config.tBotChance = v);
        }
        if (selectedTab == 7) {
            y = toggle(context, x, y, w, "Stun Slam aktivieren", config.stunSlam, () -> config.stunSlam = !config.stunSlam);
            y = keybind(context, x, y, w, "Stun Slam Ein/Aus", config.stunSlamToggleKey, "stun");
            y += ROW;
            y = slider(context, x, y, w, "Switch-Verzögerung (ms)", config.stunSlamSwitchMs, 0, 1000, v -> config.stunSlamSwitchMs = v);
            context.drawText(textRenderer, "Axt-Angriff → Mace-Angriff", x + 8, y + 3, MUTED, false);
            return y + ROW;
        }
        if (selectedTab == 8) {
            y = toggle(context, x, y, w, "Pearl Catch aktivieren", config.pearlCatch, () -> config.pearlCatch = !config.pearlCatch);
            y = keybind(context, x, y, w, "Pearl Catch Ein/Aus", config.pearlCatchToggleKey, "pearl");
            y += ROW;
            y = slider(context, x, y, w, "Switch-Verzögerung (ms)", config.pearlCatchSwitchMs, 0, 1000, v -> config.pearlCatchSwitchMs = v);
            context.drawText(textRenderer, "Ender Pearl → Wind Charge", x + 8, y + 3, MUTED, false);
            return y + ROW;
        }

        EspConfig.Group group = switch (selectedTab) {
            case 1 -> config.players;
            case 2 -> config.monsters;
            case 3 -> config.animals;
            default -> config.others;
        };
        y = toggle(context, x, y, w, TABS[selectedTab] + " markieren", group.enabled, () -> group.enabled = !group.enabled);
        y = slider(context, x, y, w, "Rot", group.red, 0, 255, v -> group.red = v);
        y = slider(context, x, y, w, "Grün", group.green, 0, 255, v -> group.green = v);
        y = slider(context, x, y, w, "Blau", group.blue, 0, 255, v -> group.blue = v);
        y = slider(context, x, y, w, "Deckkraft", group.alpha, 10, 255, v -> group.alpha = v);
        context.fill(x, y, x + w, y + 8, group.argb());
        y += 14;
        if (selectedTab == 1) return y;

        CreatureKind kind = CreatureKind.values()[selectedTab - 2];
        String query = search.toLowerCase(Locale.ROOT);
        List<Creature> shown = creatures.stream()
                .filter(c -> c.kind == kind && c.name.toLowerCase(Locale.ROOT).contains(query))
                .toList();

        context.drawTextWithShadow(textRenderer, search.isEmpty() ? "Tippen zum Suchen..." : "Suche: " + search,
                x + 2, y + 4, 0xFF9AA4B8);
        y += ROW;
        int half = w / 2 - 2;
        button(context, x, y, half, "Alle an", () -> shown.forEach(c -> config.disabledTypes.remove(c.id)));
        button(context, x + half + 4, y, half, "Alle aus", () -> shown.forEach(c -> config.disabledTypes.add(c.id)));
        y += ROW;

        for (Creature creature : shown) {
            y = toggle(context, x, y, w, creature.name, !config.disabledTypes.contains(creature.id), () -> {
                if (!config.disabledTypes.remove(creature.id)) config.disabledTypes.add(creature.id);
            });
        }
        return y;
    }

    private int keybind(DrawContext context, int x, int y, int w, String label, int key, String target) {
        boolean waiting = target.equals(waitingForKey);
        context.fill(x, y, x + w, y + ROW - 2, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.drawText(textRenderer, label, x + 8, y + 7, TEXT, false);
        String keyName = waiting ? "Taste drücken…" : keyName(key);
        context.drawText(textRenderer, keyName, x + w - textRenderer.getWidth(keyName) - 8, y + 7,
                waiting ? 0xFFFBBF24 : 0xFFC4B5FD, false);
        areas.add(new Area(x, y, w, v -> waitingForKey = target, false));
        return y + ROW;
    }

    private String keyName(int key) {
        if (key == 0) return "Nicht belegt";
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null) return name.toUpperCase(Locale.ROOT);
        return switch (key) {
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RIGHT SHIFT";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LEFT SHIFT";
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            case GLFW.GLFW_KEY_ESCAPE -> "ESC";
            default -> "Taste " + key;
        };
    }

    private boolean hovered(int x, int y, int w) {
        return renderMouseX >= x && renderMouseX < x + w && renderMouseY >= y && renderMouseY < y + ROW - 2;
    }

    private void button(DrawContext context, int x, int y, int w, String label, Runnable action) {
        context.fill(x, y, x + w, y + ROW - 2, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.fill(x, y, x + w, y + 1, 0xFF303B50);
        context.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + 7, TEXT);
        areas.add(new Area(x, y, w, v -> action.run(), false));
    }

    private int toggle(DrawContext context, int x, int y, int w, String label, boolean on, Runnable action) {
        context.fill(x, y, x + w, y + ROW - 2, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.drawText(textRenderer, label, x + 8, y + 7, TEXT, false);
        int sx = x + w - 34;
        context.fill(sx, y + 5, sx + 25, y + 18, on ? 0xFF5B3FC4 : 0xFF3B4557);
        int knob = on ? sx + 14 : sx + 2;
        context.fill(knob, y + 7, knob + 9, y + 16, 0xFFF9FAFB);
        if (on) context.fill(sx + 3, y + 2, sx + 22, y + 3, 0xFFB7A7FF);
        areas.add(new Area(x, y, w, v -> action.run(), false));
        return y + ROW;
    }

    private int slider(DrawContext context, int x, int y, int w, String label, int value, int min, int max,
                       IntConsumer setter) {
        context.fill(x, y, x + w, y + ROW - 2, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.drawText(textRenderer, label, x + 8, y + 4, TEXT, false);
        String valueText = Integer.toString(value);
        context.drawText(textRenderer, valueText, x + w - textRenderer.getWidth(valueText) - 8, y + 4, 0xFFC4B5FD, false);
        int trackX = x + 8;
        int trackW = Math.max(1, w - 16);
        int trackY = y + 17;
        context.fill(trackX, trackY, trackX + trackW, trackY + 3, 0xFF354155);
        double part = max == min ? 0 : (double) (value - min) / (max - min);
        int filled = (int) Math.round(trackW * Math.max(0, Math.min(1, part)));
        context.fill(trackX, trackY, trackX + filled, trackY + 3, ACCENT);
        int knobX = trackX + Math.max(0, Math.min(trackW - 5, filled - 2));
        context.fill(knobX, trackY - 2, knobX + 5, trackY + 5, 0xFFEDE9FE);
        areas.add(new Area(x, y, w, mouseX -> {
            double p = Math.max(0.0, Math.min(1.0, (mouseX - trackX) / trackW));
            setter.accept(min + (int) Math.round(p * (max - min)));
        }, true));
        return y + ROW;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (Area area : areas) {
                if (area.contains(click.x(), click.y())) {
                    area.action.accept(click.x());
                    if (area.slider) dragged = area;
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragged != null) {
            dragged.action.accept(click.x());
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragged = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll -= (int) (verticalAmount * ROW * 2);
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (selectedTab >= 2 && selectedTab <= 4 && input.isValidChar() && search.length() < 30) {
            search += input.asString();
            scroll = 0;
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (waitingForKey != null) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                waitingForKey = null;
                return true;
            }
            EspConfig config = EspConfig.get();
            if (waitingForKey.equals("esp")) config.espToggleKey = input.key();
            else if (waitingForKey.equals("mace")) config.maceSwapToggleKey = input.key();
            else if (waitingForKey.equals("stun")) config.stunSlamToggleKey = input.key();
            else if (waitingForKey.equals("pearl")) config.pearlCatchToggleKey = input.key();
            waitingForKey = null;
            EspConfig.save();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            return true;
        }
        // Menütaste schließt auch wieder, solange nicht gerade gesucht wird.
        if (search.isEmpty() && menuKey.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void removed() {
        EspConfig.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
