package com.adxis.utilitys.esp;

import com.adxis.utilitys.config.EspConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import net.minecraft.world.debug.gizmo.TextGizmo;

public final class EspRenderer {
    private EspRenderer() {
    }

    public static void render() {
        EspConfig config = EspConfig.get();
        MinecraftClient client = MinecraftClient.getInstance();
        if (!config.master || client.world == null || client.player == null) return;
        if (!config.players.enabled && !config.monsters.enabled
                && !config.animals.enabled && !config.others.enabled) return;

        float tickProgress = client.getRenderTickCounter().getTickProgress(false);
        double maxSquared = (double) config.maxDistance * config.maxDistance;

        for (Entity entity : client.world.getEntities()) {
            if (entity == client.player) continue;
            double squared = client.player.squaredDistanceTo(entity);
            if (squared > maxSquared) continue;

            boolean isPlayer = entity instanceof PlayerEntity;
            EspConfig.Group group;
            if (isPlayer) {
                if (entity.isSpectator()) continue;
                group = config.players;
            } else {
                group = CreatureKind.of(entity.getType()).settings(config);
            }
            if (group == null || !group.enabled) continue;
            if (!isPlayer && !config.disabledTypes.isEmpty()
                    && config.disabledTypes.contains(EntityType.getId(entity.getType()).toString())) continue;

            draw(config, group, entity, isPlayer, Math.sqrt(squared), tickProgress);
        }
    }

    private static void draw(EspConfig config, EspConfig.Group group, Entity entity,
                             boolean isPlayer, double distance, float tickProgress) {
        // Box auf die interpolierte Position verschieben, damit sie nicht ruckelt.
        Vec3d position = entity.getLerpedPos(tickProgress);
        Box box = entity.getBoundingBox().offset(position.subtract(entity.getX(), entity.getY(), entity.getZ()));

        int color = group.argb();
        DrawStyle style = config.fill
                ? DrawStyle.filledAndStroked(color, config.lineWidth, ((group.alpha / 4) << 24) | (color & 0xFFFFFF))
                : DrawStyle.stroked(color, config.lineWidth);
        GizmoDrawing.box(box, style).ignoreOcclusion();

        // Namen nur bei Spielern; bei Mobs nur die Entfernung.
        String label = isPlayer && config.showNames ? entity.getName().getString() : "";
        if (config.showDistance) {
            String meters = Math.round(distance) + " m";
            label = label.isEmpty() ? meters : label + " [" + meters + "]";
        }
        if (label.isEmpty()) return;

        // Schrift wächst mit der Entfernung, damit sie lesbar bleibt.
        float scale = (float) (0.4 * config.textSize / 100.0 * Math.max(1.0, distance / 12.0));
        Vec3d labelPos = position.add(0.0, entity.getHeight() + 0.5 + distance * 0.004, 0.0);
        GizmoDrawing.text(label, labelPos, TextGizmo.Style.centered(0xFF000000 | color).scaled(scale))
                .ignoreOcclusion();
    }
}
