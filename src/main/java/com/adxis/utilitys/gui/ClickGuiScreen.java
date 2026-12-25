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
    private static final String[] TABS = {"Allgemein", "Spieler", "Monster", "Tiere", "Sonstige", "Kampf"};
    private static final int ROW = 18;
    private static final int TAB_WIDTH = 80;
    private static final int ACCENT = 0xFF4F8CFF;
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

    public ClickGuiScreen(KeyBinding menuKey) {
        super(Text.literal("adxi´s utility´s"));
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
        panelWidth = Math.min(380, width - 16);
        panelHeight = Math.min(280, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x70000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        areas.clear();
        context.fill(left, top, left + panelWidth, top + panelHeight, 0xF0161A22);
        context.fill(left, top, left + panelWidth, top + 20, 0xFF202634);
        context.drawTextWithShadow(textRenderer, title, left + 8, top + 6, 0xFFFFFFFF);

        for (int i = 0; i < TABS.length; i++) {
            int y = top + 24 + i * ROW;
            int index = i;
            Area area = new Area(left + 4, y, TAB_WIDTH, x -> {
                selectedTab = index;
                scroll = 0;
                search = "";
            }, false);
            areas.add(area);
            if (selectedTab == i) context.fill(area.x, y, area.x + TAB_WIDTH, y + ROW - 2, ACCENT);
            context.drawTextWithShadow(textRenderer, TABS[i], area.x + 6, y + 4, 0xFFFFFFFF);
        }

        int x = left + TAB_WIDTH + 12;
        int w = panelWidth - TAB_WIDTH - 20;
        int viewTop = top + 24;
        int viewBottom = top + panelHeight - 4;
        scroll = Math.max(0, Math.min(scroll, contentHeight - (viewBottom - viewTop)));

        int tabAreas = areas.size();
        context.enableScissor(x, viewTop, x + w, viewBottom);
        int end = drawContent(context, x, viewTop - scroll, w);
        context.disableScissor();
        contentHeight = end - (viewTop - scroll);
        // Weggescrollte Elemente dürfen nicht anklickbar sein.
        areas.subList(tabAreas, areas.size()).removeIf(a -> a.y < viewTop - 4 || a.y + ROW - 6 > viewBottom);
    }

    private int drawContent(DrawContext context, int x, int y, int w) {
        EspConfig config = EspConfig.get();
        if (selectedTab == 0) {
            y = toggle(context, x, y, w, "ESP insgesamt", config.master, () -> config.master = !config.master);
            y = toggle(context, x, y, w, "Spielernamen", config.showNames, () -> config.showNames = !config.showNames);
            y = toggle(context, x, y, w, "Entfernung", config.showDistance, () -> config.showDistance = !config.showDistance);
            y = toggle(context, x, y, w, "Boxen füllen", config.fill, () -> config.fill = !config.fill);
            y = slider(context, x, y, w, "Max. Entfernung", config.maxDistance, 8, 512, v -> config.maxDistance = v);
            y = slider(context, x, y, w, "Linienbreite", config.lineWidth, 1, 6, v -> config.lineWidth = v);
            return slider(context, x, y, w, "Textgröße %", config.textSize, 50, 200, v -> config.textSize = v);
        }

        if (selectedTab == 5) {
            y = toggle(context, x, y, w, "T-Bot (Spieler & Monster)", config.tBot, () -> config.tBot = !config.tBot);
            y = slider(context, x, y, w, "Reichweite x0,1", config.tBotRange, 10, 30, v -> config.tBotRange = v);
            y = slider(context, x, y, w, "Chance %", config.tBotChance, 1, 100, v -> config.tBotChance = v);
            y = toggle(context, x, y, w, "Mace-Swap (Density)", config.maceSwap, () -> config.maceSwap = !config.maceSwap);
            return slider(context, x, y, w, "Min. Fallhöhe", config.maceFall, 2, 30, v -> config.maceFall = v);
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

    private void button(DrawContext context, int x, int y, int w, String label, Runnable action) {
        context.fill(x, y, x + w, y + ROW - 2, 0xFF2D3548);
        context.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + 4, 0xFFFFFFFF);
        areas.add(new Area(x, y, w, v -> action.run(), false));
    }

    private int toggle(DrawContext context, int x, int y, int w, String label, boolean on, Runnable action) {
        context.fill(x, y, x + w, y + ROW - 2, 0xFF202634);
        context.drawTextWithShadow(textRenderer, label, x + 6, y + 4, 0xFFFFFFFF);
        int sx = x + w - 28;
        context.fill(sx, y + 3, sx + 22, y + 13, on ? ACCENT : 0xFF555C6B);
        int knob = on ? sx + 13 : sx + 1;
        context.fill(knob, y + 4, knob + 8, y + 12, 0xFFFFFFFF);
        areas.add(new Area(x, y, w, v -> action.run(), false));
        return y + ROW;
    }

    private int slider(DrawContext context, int x, int y, int w, String label, int value, int min, int max,
                       IntConsumer setter) {
        context.fill(x, y, x + w, y + ROW - 2, 0xFF202634);
        int filled = (int) ((long) (value - min) * w / (max - min));
        context.fill(x, y, x + filled, y + ROW - 2, 0xFF34508A);
        context.drawTextWithShadow(textRenderer, label + ": " + value, x + 6, y + 4, 0xFFFFFFFF);
        areas.add(new Area(x, y, w, mouseX -> {
            double part = Math.max(0.0, Math.min(1.0, (mouseX - x) / w));
            setter.accept(min + (int) Math.round(part * (max - min)));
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
