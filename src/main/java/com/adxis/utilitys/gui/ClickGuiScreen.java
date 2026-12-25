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
import java.util.Properties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.function.IntConsumer;

public class ClickGuiScreen extends Screen {
    private static final String[] TABS = {"Allgemein", "Spieler", "Monster", "Tiere", "Sonstige", "Mace Swap", "T-Bot", "Stun Slam", "Pearl Catch"};
    private static boolean espExpanded = true;
    private static boolean combatExpanded = true;
    private static final int ROW = 29;
    private static final int TAB_WIDTH = 148;
    private static int ACCENT = 0xFF7C5CFC;
    private static final int BG = 0xFF0A0D16;
    private static final int PANEL = 0xFF101725;
    private static final int SURFACE = 0xFF151E2E;
    private static final int SURFACE_HOVER = 0xFF222D43;
    private static final int TEXT = 0xFFF3F4F6;
    private static final int MUTED = 0xFF9CA3AF;
    private static int selectedTab = -1; // Dashboard beim Öffnen
    private static int combatFilter = 0;
    private static final Properties UI = new Properties();
    private static final List<String> FRIENDS = new ArrayList<>();
    private static final String[] THEMES = {"Midnight", "Purple", "Red", "Blue", "Emerald"};
    private static final int[] THEME_COLORS = {0xFF7C5CFC, 0xFF9B5CFC, 0xFFEF4444, 0xFF3B82F6, 0xFF10B981};
    private static int themeIndex = 1;
    private static int guiScale = 100;
    private static boolean animations = true;
    private static String profileName = "default";
    private static String friendInput = "";
    private static String profileInput = "";
    private static String soundSearch = "";
    private static final List<String> SOUND_NAMES = new ArrayList<>();
    private static final java.util.Map<String, Integer> SOUND_LEVELS = new java.util.LinkedHashMap<>();
    private static int settingsScroll;

    private record Creature(String id, String name, CreatureKind kind) {
    }

    /** Ein anklickbarer Bereich, wird in jedem Frame neu aufgebaut. */
    private record Area(int x, int y, int width, int height, java.util.function.DoubleConsumer action, boolean slider) {
        Area(int x, int y, int width, java.util.function.DoubleConsumer action, boolean slider) {
            this(x, y, width, ROW - 2, action, slider);
        }
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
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
        loadUi();
        panelWidth = Math.min(680, width - 24);
        panelHeight = Math.min(460, height - 24);
        if (SOUND_NAMES.isEmpty()) {
            Registries.SOUND_EVENT.forEach(sound -> {
                String id = Registries.SOUND_EVENT.getId(sound).toString();
                SOUND_NAMES.add(id);
                SOUND_LEVELS.putIfAbsent(id, 100);
            });
            SOUND_NAMES.sort(String::compareTo);
        }
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xD0070A12);
        context.fill(0, 0, width, 3, 0xFF7C5CFC);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        renderMouseX = mouseX;
        renderMouseY = mouseY;
        areas.clear();
        if (selectedTab == -1) {
            renderDashboard(context, mouseX, mouseY);
            return;
        }
        if (selectedTab == 12) {
            renderCombatOverview(context, mouseX, mouseY);
            return;
        }

        // Modern dark window with a purple accent and a compact status header.
        context.fill(left + 4, top + 5, left + panelWidth + 4, top + panelHeight + 5, 0x66000000);
        context.fill(left, top, left + panelWidth, top + panelHeight, BG);
        context.fill(left, top, left + panelWidth, top + 38, 0xFF131B2A);
        context.fill(left, top, left + 4, top + panelHeight, ACCENT);
        context.fill(left + 4, top + 37, left + panelWidth, top + 38, 0xFF2B3650);
        context.fill(left + 14, top + 10, left + 34, top + 29, ACCENT);
        context.drawCenteredTextWithShadow(textRenderer, "A", left + 24, top + 15, TEXT);
        context.drawTextWithShadow(textRenderer, "ADXiS", left + 42, top + 7, TEXT);
        context.drawText(textRenderer, "UTILITY SUITE  /  CLIENT SETTINGS", left + 91, top + 11, MUTED, false);
        int pillX = left + panelWidth - 82;
        // Schnellzugriff: Einstellungen, Friends und Sound-Mixer
        context.fill(pillX - 88, top + 9, pillX - 64, top + 28, hovered(pillX - 88, top + 9, 24) ? SURFACE_HOVER : SURFACE);
        context.drawCenteredTextWithShadow(textRenderer, "⚙", pillX - 76, top + 14, TEXT);
        areas.add(new Area(pillX - 88, top + 9, 24, v -> { selectedTab = 9; scroll = 0; }, false));
        context.fill(pillX - 59, top + 9, pillX - 35, top + 28, hovered(pillX - 59, top + 9, 24) ? SURFACE_HOVER : SURFACE);
        context.drawCenteredTextWithShadow(textRenderer, "F", pillX - 47, top + 14, TEXT);
        areas.add(new Area(pillX - 59, top + 9, 24, v -> { selectedTab = 10; scroll = 0; }, false));
        context.fill(pillX - 30, top + 9, pillX - 6, top + 28, hovered(pillX - 30, top + 9, 24) ? SURFACE_HOVER : SURFACE);
        context.drawCenteredTextWithShadow(textRenderer, "♪", pillX - 18, top + 14, TEXT);
        areas.add(new Area(pillX - 30, top + 9, 24, v -> { selectedTab = 11; scroll = 0; }, false));
        context.fill(pillX, top + 9, pillX + 68, top + 28, 0xFF1D2D35);
        context.fill(pillX + 7, top + 16, pillX + 12, top + 21, 0xFF34D399);
        context.drawText(textRenderer, "ONLINE", pillX + 17, top + 14, 0xFFB7F7D8, false);

        // Hierarchical sidebar: ESP and Kampf are expandable profile groups.
        context.fill(left + 4, top + 38, left + TAB_WIDTH + 4, top + panelHeight, PANEL);
        context.drawText(textRenderer, "WORKSPACE", left + 14, top + 49, 0xFF778399, false);
        int navX = left + 10;
        int navW = TAB_WIDTH - 16;
        int navY = top + 65;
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
        context.fill(left + 12, top + panelHeight - 38, left + TAB_WIDTH - 8, top + panelHeight - 37, 0xFF2B3650);
        context.drawText(textRenderer, "RIGHT SHIFT", left + 14, top + panelHeight - 29, 0xFFB8C2D6, false);
        context.drawText(textRenderer, "Menü schließen", left + 14, top + panelHeight - 16, 0xFF778399, false);

        int x = left + TAB_WIDTH + 12;
        int w = panelWidth - TAB_WIDTH - 22;
        String[] pageNames = {"Allgemein", "Spieler", "Monster", "Tiere", "Sonstige", "Mace Swap", "T-Bot", "Stun Slam", "Pearl Catch", "Einstellungen", "Friends", "Sound Muffler"};
        String[] hints = {"ESP / Übersicht und Darstellung", "ESP / Spieler hervorheben", "ESP / Feindliche Kreaturen", "ESP / Passive Kreaturen", "ESP / Weitere Entities", "Kampf / Mace Swap", "Kampf / T-Bot", "Kampf / Stun Slam", "Kampf / Pearl Catch", "Theme, Profile, Keybinds und GUI", "Spieler von automatischen Zielen ausschließen", "Lautstärke einzelner Sounds einstellen"};
        context.drawTextWithShadow(textRenderer, pageNames[Math.max(0, Math.min(selectedTab, pageNames.length - 1))], x, top + 48, TEXT);
        context.drawText(textRenderer, hints[Math.max(0, Math.min(selectedTab, hints.length - 1))], x, top + 62, MUTED, false);
        context.fill(x, top + 78, x + w, top + 79, 0xFF2A3448);
        context.fill(x, top + 84, x + 44, top + 86, ACCENT);

        int viewTop = top + 92;
        int viewBottom = top + panelHeight - 8;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - (viewBottom - viewTop))));
        int tabAreas = areas.size();
        context.enableScissor(x, viewTop, x + w, viewBottom);
        int end = drawContent(context, x, viewTop - scroll, w);
        context.disableScissor();
        contentHeight = end - (viewTop - scroll);
        areas.subList(tabAreas, areas.size()).removeIf(a -> a.y < viewTop || a.y + ROW - 2 > viewBottom);
    }


    /** Hauptmenü im Stil des vom Nutzer gelieferten Screenshots. */
    private void renderDashboard(DrawContext c, int mouseX, int mouseY) {
        int x = 20;
        int w = Math.max(100, width - 40);
        int headerY = 30;
        c.fill(0, 0, width, height, 0xFF000000);
        c.drawTextWithShadow(textRenderer, "AdxiS Utilitys", x, headerY, 0xFFF5F5F5);
        c.drawText(textRenderer, "Hauptmenü – Beispielaufbau", x, headerY + 34, 0xFFBDBDBD, false);

        // Theme-Auswahl oben rechts, dezent wie im Referenzdesign.
        int paletteX = x + w - 22;
        int paletteY = headerY - 5;
        c.fill(paletteX, paletteY, paletteX + 22, paletteY + 22,
                hovered(paletteX, paletteY, 22) ? 0xFF292929 : 0xFF101010);
        c.drawCenteredTextWithShadow(textRenderer, "●", paletteX + 11, paletteY + 6, ACCENT);
        areas.add(new Area(paletteX, paletteY, 22, 22, v -> {
            themeIndex = (themeIndex + 1) % THEMES.length;
            ACCENT = THEME_COLORS[themeIndex]; saveUi();
        }, false));

        int startY = headerY + 57;
        int gap = 8;
        int tileGap = 8;
        int tileW = (w - tileGap) / 2;
        int tileH = 74;
        int friendsH = 104;
        int friendsY = height - friendsH - 24;
        int gridBottom = startY + tileH * 2 + gap;
        int maxScroll = Math.max(0, gridBottom - (friendsY - 18));
        settingsScroll = Math.max(0, Math.min(settingsScroll, maxScroll));
        c.enableScissor(x, startY, x + w, friendsY - 18);
        dashboardTile(c, x, startY - settingsScroll, tileW, tileH, "ESP", "◉", mouseX, mouseY, () -> openTab(0));
        dashboardTile(c, x + tileW + tileGap, startY - settingsScroll, tileW, tileH, "Combat", "⚔", mouseX, mouseY, () -> openTab(12));
        dashboardTile(c, x, startY + tileH + gap - settingsScroll, tileW, tileH, "Cosmetics", "◇", mouseX, mouseY, () -> openTab(9));
        dashboardTile(c, x + tileW + tileGap, startY + tileH + gap - settingsScroll, tileW, tileH, "Texturen", "♢", mouseX, mouseY, () -> openTab(13));
        c.disableScissor();

        c.fill(x, friendsY - 18, x + w, friendsY - 17, 0xFF202020);
        dashboardTile(c, x, friendsY, w, friendsH, "FRIENDS", "♧", mouseX, mouseY, () -> openTab(10));
        c.drawCenteredTextWithShadow(textRenderer, "Eigenständiger Menüpunkt", x + w / 2, friendsY + 78, 0xFFBDBDBD);
    }

    /** Combat-Übersicht im Kartenlayout der Referenz. Die Karten öffnen echte vorhandene Module. */
    private void renderCombatOverview(DrawContext c, int mouseX, int mouseY) {
        c.fill(0, 0, width, height, 0xFF1B1C27);
        c.drawTextWithShadow(textRenderer, "Combat", 24, 22, 0xFFF4F3FA);
        c.drawText(textRenderer, "ESC  ·  Zurück zum Hauptmenü", 26, 48, 0xFF9293A7, false);

        String[] filters = {"All", "Sword", "Crystal", "Cart", "Mace", "Other"};
        int filterY = 16;
        int totalW = Math.min(width - 230, 620);
        int filterX = Math.max(190, width - totalW - 20);
        int chipW = totalW / filters.length;
        for (int i = 0; i < filters.length; i++) {
            int index = i;
            int bx = filterX + i * chipW;
            boolean active = combatFilter == i;
            c.fill(bx, filterY, bx + chipW - 4, filterY + 36, active ? 0xFF555968 : 0xFF20212D);
            c.drawCenteredTextWithShadow(textRenderer, filters[i], bx + (chipW - 4) / 2, filterY + 12,
                    active ? 0xFFF6D8F2 : 0xFFC1C0D0);
            areas.add(new Area(bx, filterY, chipW - 4, 36, v -> { combatFilter = index; }, false));
        }

        int leftPad = 24;
        int topY = 92;
        int gapX = 18;
        int gapY = 18;
        int cardW = Math.max(180, (width - leftPad * 2 - gapX - 20) / 2);
        int cardH = 100;
        int rightX = leftPad + cardW + gapX;
        int[] tabs = {5, 6, 7, 8};
        String[] names = {"Mace Swap", "T-Bot", "Stun Slam", "Pearl Catch"};
        String[] descriptions = {
            "Wechselt für den Mace-Angriff zum passenden Item.",
            "Vorhandenes T-Bot-Modul und seine Reichweitenoptionen.",
            "Mace-Slam-Ablauf mit konfigurierbarem Auslöser.",
            "Reagiert auf Ender Pearls und wechselt zur Wind Charge."
        };
        int[] categories = {4, 5, 4, 4}; // Mace, Other, Mace, Mace
        for (int i = 0; i < tabs.length; i++) {
            if (combatFilter != 0 && combatFilter != categories[i]) continue;
            int col = i % 2;
            int row = i / 2;
            int bx = col == 0 ? leftPad : rightX;
            int by = topY + row * (cardH + gapY);
            boolean hover = mouseX >= bx && mouseX < bx + cardW && mouseY >= by && mouseY < by + cardH;
            c.fill(bx, by, bx + cardW, by + cardH, hover ? 0xFF30313F : 0xFF292A36);
            c.fill(bx, by, bx + cardW, by + 1, 0xFF343543);
            c.drawTextWithShadow(textRenderer, names[i], bx + 24, by + 23, 0xFFF5F4FB);
            c.drawText(textRenderer, descriptions[i], bx + 24, by + 53, 0xFF9C9CAE, false);
            int buttonW = 62;
            int buttonH = 28;
            int buttonX = bx + cardW - buttonW - 20;
            int buttonY = by + 34;
            c.fill(buttonX, buttonY, buttonX + buttonW, buttonY + buttonH, 0xFF3A3B49);
            c.fill(buttonX, buttonY, buttonX + buttonW, buttonY + 1, 0xFF4A4B5B);
            c.drawCenteredTextWithShadow(textRenderer, "Bind", buttonX + buttonW / 2, buttonY + 9, 0xFFC9C8D7);
            int tab = tabs[i];
            String target = i == 0 ? "mace" : i == 3 ? "pearl" : null;
            // Button zuerst registrieren, damit sein Klick nicht von der Kartenfläche abgefangen wird.
            areas.add(new Area(buttonX, buttonY, buttonW, buttonH, v -> {
                if (target != null) waitingForKey = target;
                else openTab(tab);
            }, false));
            areas.add(new Area(bx, by, cardW, cardH, v -> openTab(tab), false));
        }
        if (combatFilter == 2 || combatFilter == 3) {
            c.drawText(textRenderer, "Für diese Kategorie sind aktuell keine eigenen Combat-Module vorhanden.",
                    leftPad, topY + 8, 0xFF9C9CAE, false);
        }
    }

    private void dashboardTile(DrawContext c, int x, int y, int w, int h, String label, String symbol,
                               int mouseX, int mouseY, Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        c.fill(x, y, x + w, y + h, hover ? 0xFF101010 : 0xFF050505);
        // feine, abgerundungsfreie Kontur im schlichten Look des Referenzbilds
        c.fill(x, y, x + w, y + 1, 0xFF292929);
        c.fill(x, y + h - 1, x + w, y + h, 0xFF292929);
        c.fill(x, y, x + 1, y + h, 0xFF292929);
        c.fill(x + w - 1, y, x + w, y + h, 0xFF292929);
        c.drawCenteredTextWithShadow(textRenderer, symbol, x + w / 2, y + 11, ACCENT);
        c.drawCenteredTextWithShadow(textRenderer, label.toUpperCase(Locale.ROOT), x + w / 2, y + 37, 0xFFF0F0F0);
        areas.add(new Area(x, y, w, h, v -> action.run(), false));
    }

    private void openTab(int tab) {
        selectedTab = tab;
        scroll = 0;
        search = "";
    }

    private int profileHeader(DrawContext context, int x, int y, int w, String label, boolean expanded,
                              boolean espProfile, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + ROW - 2;
        context.fill(x, y, x + w, y + ROW - 3, hover ? SURFACE_HOVER : SURFACE);
        context.fill(x, y, x + 3, y + ROW - 3, espProfile ? ACCENT : 0xFF38BDF8);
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
        context.fill(x, y, x + w, y + ROW - 3, selected ? 0xFF292342 : hover ? SURFACE_HOVER : PANEL);
        if (selected) { context.fill(x, y + 4, x + 3, y + ROW - 7, ACCENT); context.fill(x + 3, y, x + w, y + ROW - 3, 0x332D2455); }
        context.drawText(textRenderer, label, x + 8, y + 6, selected ? TEXT : 0xFFD0D5DF, false);
        areas.add(new Area(x, y, w, v -> action.run(), false));
        return y + ROW - 1;
    }

    private int drawContent(DrawContext context, int x, int y, int w) {
        EspConfig config = EspConfig.get();
        if (selectedTab == 9) return drawSettings(context, x, y, w);
        if (selectedTab == 10) return drawFriends(context, x, y, w);
        if (selectedTab == 11) return drawSounds(context, x, y, w);
        if (selectedTab == 13) {
            context.drawTextWithShadow(textRenderer, "Texturen", x + 8, y + 8, TEXT);
            context.drawText(textRenderer, "Eine eigene Texturen-Verwaltung ist noch nicht implementiert.", x + 8, y + 30, MUTED, false);
            return y + ROW * 2;
        }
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
            y = modeSelector(context, x, y, w, "Auslöser", config.maceSwapTriggerMode, v -> config.maceSwapTriggerMode = v);
            y = slider(context, x, y, w, "Min. Fallhöhe", config.maceFall, 2, 30, v -> config.maceFall = v);
            y = slider(context, x, y, w, "Switch-Verzögerung (ms)", config.maceSwapSwitchMs, 0, 1000, v -> config.maceSwapSwitchMs = v);
            y = slider(context, x, y, w, "Ziel-Toleranz (cm)", config.maceSwapTargetTolerance, 0, 100, v -> config.maceSwapTargetTolerance = v);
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
            y = modeSelector(context, x, y, w, "Auslöser", config.stunSlamTriggerMode, v -> config.stunSlamTriggerMode = v);
            y = slider(context, x, y, w, "Switch-Verzögerung (ms)", config.stunSlamSwitchMs, 0, 1000, v -> config.stunSlamSwitchMs = v);
            y = slider(context, x, y, w, "Ziel-Toleranz (cm)", config.stunSlamTargetTolerance, 0, 100, v -> config.stunSlamTargetTolerance = v);
            context.drawText(textRenderer, "Automatisch beim Fallen gegen Schildhalter", x + 8, y + 3, MUTED, false);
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

    private int drawSettings(DrawContext c, int x, int y, int w) {
        y = button(c, x, y, w, "Theme: " + THEMES[themeIndex] + "  (klicken zum Wechseln)", () -> { themeIndex = (themeIndex + 1) % THEMES.length; ACCENT = THEME_COLORS[themeIndex]; saveUi(); });
        y = slider(c, x, y, w, "GUI-Skalierung %", guiScale, 75, 125, v -> { guiScale = v; saveUi(); });
        y = toggle(c, x, y, w, "Sanfte Animationen", animations, () -> { animations = !animations; saveUi(); });
        y = button(c, x, y, w, "ESP-Toggle-Key: " + keyName(EspConfig.get().espToggleKey) + " (klicken, Entf = entfernen)", () -> { waitingForKey = "esp"; });
        y = button(c, x, y, w, "Mace-Swap-Toggle-Key: " + keyName(EspConfig.get().maceSwapToggleKey), () -> { waitingForKey = "mace"; });
        y = button(c, x, y, w, "Pearl-Catch-Toggle-Key: " + keyName(EspConfig.get().pearlCatchToggleKey), () -> { waitingForKey = "pearl"; });
        y = button(c, x, y, w, "Profil speichern: " + profileName, () -> { profileName = profileInput.isBlank() ? "default" : profileInput.trim(); EspConfig.save(); saveUi(); });
        y = button(c, x, y, w, "Profil laden: " + profileName, () -> { EspConfig.load(); loadUi(); });
        y = button(c, x, y, w, "Profil umbenennen (Name per Chat-Eingabe) / zurücksetzen", () -> { profileName = profileInput.isBlank() ? "default" : profileInput.trim(); saveUi(); });
        y = button(c, x, y, w, "GUI-Einstellungen zurücksetzen", () -> { themeIndex = 1; ACCENT = THEME_COLORS[themeIndex]; guiScale = 100; animations = true; profileName = "default"; saveUi(); });
        contextLabel(c, x, y, "Profilname eingeben: " + (profileInput.isBlank() ? "default" : profileInput) + " (Taste P zum Editieren)");
        y += ROW;
        boolean duplicate = EspConfig.get().espToggleKey != 0 && (EspConfig.get().espToggleKey == EspConfig.get().maceSwapToggleKey || EspConfig.get().espToggleKey == EspConfig.get().pearlCatchToggleKey) || EspConfig.get().maceSwapToggleKey != 0 && EspConfig.get().maceSwapToggleKey == EspConfig.get().pearlCatchToggleKey;
        contextLabel(c, x, y, duplicate ? "Warnung: Doppelte Keybinds erkannt." : "Keine doppelten Toggle-Keybinds erkannt.");
        return y + ROW;
    }

    private void contextLabel(DrawContext c, int x, int y, String label) { c.drawText(textRenderer, label, x + 8, y + 7, MUTED, false); }

    private int drawFriends(DrawContext c, int x, int y, int w) {
        y = button(c, x, y, w, "Spielernamen eingeben: " + (friendInput.isBlank() ? "Taste F2 zum Bearbeiten" : friendInput), () -> { });
        y = button(c, x, y, w, "Friend hinzufügen", () -> { if (!friendInput.isBlank() && !FRIENDS.contains(friendInput.trim())) FRIENDS.add(friendInput.trim()); friendInput = ""; saveUi(); });
        y = button(c, x, y, w, "Letzten Friend entfernen", () -> { if (!FRIENDS.isEmpty()) FRIENDS.remove(FRIENDS.size() - 1); saveUi(); });
        for (String friend : new ArrayList<>(FRIENDS)) y = button(c, x, y, w, "♥  " + friend + "  — klicken zum Entfernen", () -> { FRIENDS.remove(friend); saveUi(); });
        if (FRIENDS.isEmpty()) contextLabel(c, x, y, "Noch keine Friends gespeichert.");
        return y + ROW;
    }

    private int drawSounds(DrawContext c, int x, int y, int w) {
        y = button(c, x, y, w, "Sound-Suche: " + (soundSearch.isBlank() ? "Taste S zum Suchen" : soundSearch), () -> { });
        y = button(c, x, y, w, "Alle Sounds stumm (UI-Pegel auf 0)", () -> { SOUND_LEVELS.replaceAll((id, level) -> 0); saveUi(); });
        y = button(c, x, y, w, "Alle Sounds auf 100 %", () -> { SOUND_LEVELS.replaceAll((id, level) -> 100); saveUi(); });
        String q = soundSearch.toLowerCase(Locale.ROOT);
        int shown = 0;
        for (String id : SOUND_NAMES) {
            if (!id.toLowerCase(Locale.ROOT).contains(q)) continue;
            int level = SOUND_LEVELS.getOrDefault(id, 100);
            y = slider(c, x, y, w, id, level, 0, 100, v -> { SOUND_LEVELS.put(id, v); saveUi(); });
            if (++shown >= 8) { contextLabel(c, x, y, "Weitere Sounds über Suche eingrenzen."); break; }
        }
        return y;
    }

    private static Path uiPath() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("adxis-utilitys-ui.properties");
    }
    private static void loadUi() {
        try {
            Path p = uiPath(); if (Files.exists(p)) try (var in = Files.newInputStream(p)) { UI.load(in); }
            themeIndex = Math.max(0, Math.min(THEMES.length - 1, Integer.parseInt(UI.getProperty("theme", "1"))));
            ACCENT = THEME_COLORS[themeIndex]; guiScale = Integer.parseInt(UI.getProperty("scale", "100"));
            animations = Boolean.parseBoolean(UI.getProperty("animations", "true")); profileName = UI.getProperty("profile", "default");
            FRIENDS.clear(); String f = UI.getProperty("friends", ""); if (!f.isBlank()) FRIENDS.addAll(java.util.Arrays.asList(f.split("\\|")));
            for (String id : SOUND_NAMES) SOUND_LEVELS.put(id, Integer.parseInt(UI.getProperty("sound." + id, "100")));
        } catch (Exception ignored) { }
    }
    private static void saveUi() {
        try {
            UI.setProperty("theme", Integer.toString(themeIndex)); UI.setProperty("scale", Integer.toString(guiScale));
            UI.setProperty("animations", Boolean.toString(animations)); UI.setProperty("profile", profileName);
            UI.setProperty("friends", String.join("|", FRIENDS)); SOUND_LEVELS.forEach((id, level) -> UI.setProperty("sound." + id, Integer.toString(level)));
            Path p = uiPath(); Files.createDirectories(p.getParent()); try (var out = Files.newOutputStream(p)) { UI.store(out, "Adxi Utils UI settings"); }
        } catch (IOException ignored) { }
    }

    private int modeSelector(DrawContext context, int x, int y, int w, String label, int mode, IntConsumer setter) {
        context.fill(x, y, x + w, y + ROW - 3, SURFACE);
        context.drawText(textRenderer, label, x + 10, y + 8, TEXT, false);
        int buttonW = Math.max(72, (w - 132) / 2);
        int bx = x + 126;
        int by = y + 4;
        int bh = ROW - 11;
        boolean autoHover = renderMouseX >= bx && renderMouseX < bx + buttonW && renderMouseY >= by && renderMouseY < by + bh;
        boolean clickHover = renderMouseX >= bx + buttonW + 4 && renderMouseX < bx + buttonW * 2 + 4 && renderMouseY >= by && renderMouseY < by + bh;
        context.fill(bx, by, bx + buttonW, by + bh, mode == 0 ? ACCENT : autoHover ? SURFACE_HOVER : 0xFF202A3B);
        context.fill(bx + buttonW + 4, by, bx + buttonW * 2 + 4, by + bh, mode == 1 ? ACCENT : clickHover ? SURFACE_HOVER : 0xFF202A3B);
        context.drawCenteredTextWithShadow(textRenderer, "Auto", bx + buttonW / 2, by + 5, TEXT);
        context.drawCenteredTextWithShadow(textRenderer, "Linksklick", bx + buttonW + 4 + buttonW / 2, by + 5, TEXT);
        areas.add(new Area(bx, by, buttonW, v -> setter.accept(0), false));
        areas.add(new Area(bx + buttonW + 4, by, buttonW, v -> setter.accept(1), false));
        return y + ROW;
    }

    private int keybind(DrawContext context, int x, int y, int w, String label, int key, String target) {
        boolean waiting = target.equals(waitingForKey);
        context.fill(x, y, x + w, y + ROW - 3, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.fill(x, y, x + 2, y + ROW - 3, ACCENT);
        context.drawText(textRenderer, label, x + 10, y + 9, TEXT, false);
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

    private int button(DrawContext context, int x, int y, int w, String label, Runnable action) {
        context.fill(x, y, x + w, y + ROW - 2, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.fill(x, y, x + w, y + 1, 0xFF303B50);
        context.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + 7, TEXT);
        areas.add(new Area(x, y, w, v -> action.run(), false));
        return y + ROW;
    }

    private int toggle(DrawContext context, int x, int y, int w, String label, boolean on, Runnable action) {
        context.fill(x, y, x + w, y + ROW - 3, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.fill(x, y, x + 2, y + ROW - 3, on ? ACCENT : 0xFF344158);
        context.drawText(textRenderer, label, x + 10, y + 9, TEXT, false);
        int sx = x + w - 39;
        context.fill(sx, y + 7, sx + 29, y + 21, on ? 0xFF5140A8 : 0xFF354155);
        int knob = on ? sx + 16 : sx + 2;
        context.fill(knob, y + 9, knob + 11, y + 19, 0xFFF9FAFB);
        if (on) context.fill(sx + 3, y + 3, sx + 26, y + 4, 0xFFB7A7FF);
        areas.add(new Area(x, y, w, v -> action.run(), false));
        return y + ROW;
    }

    private int slider(DrawContext context, int x, int y, int w, String label, int value, int min, int max,
                       IntConsumer setter) {
        context.fill(x, y, x + w, y + ROW - 3, hovered(x, y, w) ? SURFACE_HOVER : SURFACE);
        context.drawText(textRenderer, label, x + 10, y + 5, TEXT, false);
        String valueText = Integer.toString(value);
        context.drawText(textRenderer, valueText, x + w - textRenderer.getWidth(valueText) - 8, y + 4, 0xFFC4B5FD, false);
        int trackX = x + 8;
        int trackW = Math.max(1, w - 16);
        int trackY = y + 21;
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
        if (selectedTab == -1) settingsScroll -= (int) (verticalAmount * ROW * 2);
        else scroll -= (int) (verticalAmount * ROW * 2);
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (selectedTab == 10 && input.isValidChar() && friendInput.length() < 32) { friendInput += input.asString(); return true; }
        if (selectedTab == 9 && input.isValidChar() && profileInput.length() < 24) { profileInput += input.asString(); return true; }
        if (selectedTab == 11 && input.isValidChar() && soundSearch.length() < 40) { soundSearch += input.asString(); scroll = 0; return true; }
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
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE || input.key() == GLFW.GLFW_KEY_DELETE) {
                // Backspace/Delete removes the selected trigger keybind entirely.
                if (waitingForKey.equals("esp")) config.espToggleKey = 0;
                else if (waitingForKey.equals("mace")) config.maceSwapToggleKey = 0;
                else if (waitingForKey.equals("pearl")) config.pearlCatchToggleKey = 0;
            } else {
                if (waitingForKey.equals("esp")) config.espToggleKey = input.key();
                else if (waitingForKey.equals("mace")) config.maceSwapToggleKey = input.key();
                else if (waitingForKey.equals("pearl")) config.pearlCatchToggleKey = input.key();
            }
            waitingForKey = null;
            EspConfig.save();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE && selectedTab != -1) { selectedTab = -1; settingsScroll = 0; return true; }
        if (input.key() == GLFW.GLFW_KEY_F2 && selectedTab == 10) { friendInput = ""; return true; }
        if (input.key() == GLFW.GLFW_KEY_P && selectedTab == 9) { profileInput = ""; return true; }
        if (input.key() == GLFW.GLFW_KEY_S && selectedTab == 11) { soundSearch = ""; return true; }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && selectedTab == 10 && !friendInput.isEmpty()) { friendInput = friendInput.substring(0, friendInput.length()-1); return true; }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && selectedTab == 9 && !profileInput.isEmpty()) { profileInput = profileInput.substring(0, profileInput.length()-1); return true; }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && selectedTab == 11 && !soundSearch.isEmpty()) { soundSearch = soundSearch.substring(0, soundSearch.length()-1); return true; }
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
        saveUi();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
