package com.adxis.utilitys.combat;

import com.adxis.utilitys.config.EspConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

import java.util.concurrent.ThreadLocalRandom;

/** T-Bot und Mace-Swap für Spieler und Monster; Serverregeln und Servervalidierung gelten weiterhin. */
public final class Combat {
    private static int returnSlot = -1;
    private static int wait;

    private Combat() {
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) {
            returnSlot = -1;
            return;
        }
        // Zuerst nach einem Swap zurückwechseln.
        if (returnSlot >= 0) {
            player.getInventory().setSelectedSlot(returnSlot);
            returnSlot = -1;
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }

        EspConfig config = EspConfig.get();
        if (!config.tBot && !config.maceSwap) return;
        if (client.currentScreen != null || player.isUsingItem() || player.isSpectator()) return;

        if (!(client.crosshairTarget instanceof EntityHitResult hit)) return;
        Entity target = hit.getEntity();
        if (!(target instanceof PlayerEntity) && !(target instanceof Monster)) return;
        if (!target.isAlive() || target == player) return;
        if (!isWeapon(player.getMainHandStack())) return;
        if (player.getAttackCooldownProgress(0.5f) < 1.0f) return;

        boolean smash = config.maceSwap && player.fallDistance >= config.maceFall
                && !player.isOnGround() && !player.isGliding();
        int maceSlot = smash ? findDensityMace(player) : -1;

        if (maceSlot < 0) {
            if (!config.tBot) return;
            double range = config.tBotRange / 10.0;
            if (target.getBoundingBox().squaredMagnitude(player.getEyePos()) > range * range) return;
            // Bei einem Fehlwurf kurz warten, sonst würde jeden Tick neu gewürfelt.
            if (ThreadLocalRandom.current().nextInt(100) >= config.tBotChance) {
                wait = 10;
                return;
            }
        } else if (maceSlot != player.getInventory().getSelectedSlot()) {
            returnSlot = player.getInventory().getSelectedSlot();
            player.getInventory().setSelectedSlot(maceSlot);
        }

        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        wait = 2;
    }

    private static boolean isWeapon(ItemStack stack) {
        return stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES)
                || stack.isOf(Items.MACE) || stack.isOf(Items.TRIDENT);
    }

    private static int findDensityMace(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getStack(slot);
            if (stack.isOf(Items.MACE) && stack.getEnchantments().getEnchantments().stream()
                    .anyMatch(entry -> entry.matchesKey(Enchantments.DENSITY))) {
                return slot;
            }
        }
        return -1;
    }
}
