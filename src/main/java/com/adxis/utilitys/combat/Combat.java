package com.adxis.utilitys.combat;

import com.adxis.utilitys.config.EspConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.EntityHitResult;

import java.util.concurrent.ThreadLocalRandom;

/** T-Bot und Mace-Swap für Spieler und Monster. Serverregeln und Servervalidierung gelten weiterhin. */
public final class Combat {
    private static int returnSlot = -1;
    private static int wait;

    private enum Sequence { NONE, STUN_WAIT, MACE_WAIT, PEARL_WAIT }
    private static Sequence sequence = Sequence.NONE;
    private static long sequenceAtNanos;
    private static int sequenceSlot = -1;
    private static Entity sequenceTarget;

    private Combat() {
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.interactionManager == null) {
            returnSlot = -1;
            return;
        }

        EspConfig config = EspConfig.get();
        if (sequence != Sequence.NONE) {
            if (System.nanoTime() < sequenceAtNanos) return;
            if (sequence == Sequence.STUN_WAIT) {
                int maceSlot = findItem(player, Items.MACE);
                if (maceSlot >= 0) {
                    player.getInventory().setSelectedSlot(maceSlot);
                    if (sequenceTarget != null && sequenceTarget.isAlive() && client.currentScreen == null) {
                        client.interactionManager.attackEntity(player, sequenceTarget);
                        player.swingHand(Hand.MAIN_HAND);
                    }
                }
                sequence = Sequence.NONE;
                sequenceTarget = null;
                return;
            }
            if (sequence == Sequence.MACE_WAIT) {
                if (sequenceTarget != null && sequenceTarget.isAlive() && client.currentScreen == null) {
                    client.interactionManager.attackEntity(player, sequenceTarget);
                    player.swingHand(Hand.MAIN_HAND);
                }
                sequence = Sequence.NONE;
                sequenceTarget = null;
                return;
            }
            if (sequence == Sequence.PEARL_WAIT) {
                int windSlot = findItem(player, Items.WIND_CHARGE);
                if (windSlot >= 0) {
                    player.getInventory().setSelectedSlot(windSlot);
                    client.interactionManager.interactItem(player, Hand.MAIN_HAND);
                    player.swingHand(Hand.MAIN_HAND);
                }
                sequence = Sequence.NONE;
                return;
            }
        }

        // Nach einem Swap im nächsten Tick zurückwechseln.
        if (returnSlot >= 0) {
            player.getInventory().setSelectedSlot(returnSlot);
            returnSlot = -1;
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }

        if (!config.tBot && !config.maceSwap && !config.stunSlam) return;
        if (client.currentScreen != null || player.isUsingItem() || player.isSpectator()) return;
        Entity target = null;
        if (client.crosshairTarget instanceof EntityHitResult hit) {
            target = hit.getEntity();
        }
        // If the crosshair is just beside the actual hitbox, optionally accept a
        // nearby target for Mace Swap / Stun Slam using the configured tolerance.
        int toleranceCm = Math.max(
                config.stunSlam ? config.stunSlamTargetTolerance : 0,
                config.maceSwap ? config.maceSwapTargetTolerance : 0);
        if (!isValidTarget(target, player) && toleranceCm > 0) {
            target = findTargetNearCrosshair(client, toleranceCm / 100.0);
        }
        if (!isValidTarget(target, player)) return;
        if (!(target instanceof PlayerEntity) && !(target instanceof Monster)) return;
        if (!target.isAlive() || target == player) return;

        // Automatic Stun Slam: while falling, prioritize targets holding a shield.
        if (config.stunSlam && (config.stunSlamTriggerMode == 0 || client.options.attackKey.isPressed())
                && !player.isOnGround() && player.fallDistance > 0.0f
                && !player.isGliding() && isHoldingShield(target)) {
            startStunSlam(client, target);
            return;
        }

        if (!isWeapon(player.getMainHandStack())) return;
        boolean smash = config.maceSwap
                && (config.maceSwapTriggerMode == 0 || client.options.attackKey.isPressed())
                && player.fallDistance >= config.maceFall
                && !player.isOnGround() && !player.isGliding();
        // Keep the normal cooldown requirement for T-Bot/ordinary attacks,
        // but do not block the Mace Swap sequence on the held item's cooldown.
        if (player.getAttackCooldownProgress(0.5f) < 1.0f && !smash) return;
        // Enchantment is optional: any mace in the hotbar can be selected.
        int maceSlot = smash ? findMace(player) : -1;

        if (maceSlot < 0) {
            if (!config.tBot) return;
            double range = config.tBotRange / 10.0;
            if (target.getBoundingBox().squaredMagnitude(player.getEyePos()) > range * range) return;
            if (ThreadLocalRandom.current().nextInt(100) >= config.tBotChance) {
                wait = 10;
                return;
            }
        } else if (maceSlot != player.getInventory().getSelectedSlot()) {
            returnSlot = player.getInventory().getSelectedSlot();
            player.getInventory().setSelectedSlot(maceSlot);
            sequenceTarget = target;
            sequence = Sequence.MACE_WAIT;
            sequenceAtNanos = System.nanoTime() + config.maceSwapSwitchMs * 1_000_000L;
            return;
        }

        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        wait = 2;
    }

    private static boolean isValidTarget(Entity target, ClientPlayerEntity player) {
        return target != null && target != player && target.isAlive()
                && (target instanceof PlayerEntity || target instanceof Monster);
    }

    /** Finds the closest eligible entity intersecting a slightly expanded view ray. */
    private static Entity findTargetNearCrosshair(MinecraftClient client, double tolerance) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) return null;
        Vec3d start = player.getEyePos();
        Vec3d end = start.add(player.getRotationVec(1.0f).multiply(4.5));
        Box search = player.getBoundingBox().stretch(player.getRotationVec(1.0f).multiply(4.5))
                .expand(1.0 + tolerance);
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity candidate : client.world.getOtherEntities(player, search,
                e -> e.isAlive() && (e instanceof PlayerEntity || e instanceof Monster))) {
            var intercept = candidate.getBoundingBox().expand(tolerance).raycast(start, end);
            if (intercept.isEmpty()) continue;
            double distance = start.squaredDistanceTo(intercept.get());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    /** Starts axe-hit then mace-hit against a shield holder while the player is falling. */
    private static void startStunSlam(MinecraftClient client, Entity target) {
        if (client.player == null || client.world == null || client.interactionManager == null
                || client.currentScreen != null || sequence != Sequence.NONE || !target.isAlive()) return;
        ClientPlayerEntity player = client.player;
        int axeSlot = findAxe(player);
        if (axeSlot < 0 || findItem(player, Items.MACE) < 0) return;
        // Remember the user's originally selected hotbar slot so it can be restored
        // after the mace hit completes.
        returnSlot = player.getInventory().getSelectedSlot();
        player.getInventory().setSelectedSlot(axeSlot);
        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
        EspConfig config = EspConfig.get();
        sequenceTarget = target;
        sequence = Sequence.STUN_WAIT;
        sequenceAtNanos = System.nanoTime() + config.stunSlamSwitchMs * 1_000_000L;
    }

    private static boolean isHoldingShield(Entity target) {
        if (!(target instanceof PlayerEntity player)) return false;
        return player.getMainHandStack().isOf(Items.SHIELD)
                || player.getOffHandStack().isOf(Items.SHIELD);
    }

    /** Throws an ender pearl, then switches to and throws a wind charge. */
    public static void startPearlCatch() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.interactionManager == null
                || client.currentScreen != null || sequence != Sequence.NONE) return;
        int pearlSlot = findItem(client.player, Items.ENDER_PEARL);
        if (pearlSlot < 0 || findItem(client.player, Items.WIND_CHARGE) < 0) return;
        client.player.getInventory().setSelectedSlot(pearlSlot);
        client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
        client.player.swingHand(Hand.MAIN_HAND);
        EspConfig config = EspConfig.get();
        sequence = Sequence.PEARL_WAIT;
        sequenceAtNanos = System.nanoTime() + config.pearlCatchSwitchMs * 1_000_000L;
    }

    private static int findItem(ClientPlayerEntity player, net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    private static int findAxe(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getStack(slot).isIn(ItemTags.AXES)) return slot;
        }
        return -1;
    }

    private static boolean isWeapon(ItemStack stack) {
        return stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES)
                || stack.isOf(Items.MACE) || stack.isOf(Items.TRIDENT);
    }

    private static int findMace(ClientPlayerEntity player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getStack(slot).isOf(Items.MACE)) {
                return slot;
            }
        }
        return -1;
    }
}
