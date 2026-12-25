package com.adxis.utilitys.esp;

import com.adxis.utilitys.config.EspConfig;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public enum CreatureKind {
    MONSTER, ANIMAL, OTHER, NONE;

    // Diese Kreaturen führt Minecraft in der Gruppe MISC, zusammen mit Booten, Items usw.
    private static final Set<String> MISC_CREATURES = Set.of(
            "minecraft:villager", "minecraft:iron_golem", "minecraft:snow_golem", "minecraft:copper_golem");

    private static final Map<EntityType<?>, CreatureKind> CACHE = new IdentityHashMap<>();

    public static CreatureKind of(EntityType<?> type) {
        return CACHE.computeIfAbsent(type, CreatureKind::classify);
    }

    private static CreatureKind classify(EntityType<?> type) {
        SpawnGroup group = type.getSpawnGroup();
        if (group == SpawnGroup.MONSTER) return MONSTER;
        if (group != SpawnGroup.MISC) return ANIMAL;
        return MISC_CREATURES.contains(EntityType.getId(type).toString()) ? OTHER : NONE;
    }

    public EspConfig.Group settings(EspConfig config) {
        return switch (this) {
            case MONSTER -> config.monsters;
            case ANIMAL -> config.animals;
            case OTHER -> config.others;
            case NONE -> null;
        };
    }
}
