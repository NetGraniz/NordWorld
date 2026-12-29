package com.netgraniz.nordworld;

import com.destroystokyo.paper.event.player.PlayerElytraBoostEvent;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

final class FireworkFeature implements Listener {
    private volatile FireworkSettings settings;

    FireworkFeature(FireworkSettings settings) {
        this.settings = settings;
    }

    void updateSettings(FireworkSettings settings) {
        this.settings = settings;
    }

    private boolean limited(Player player) {
        return settings.cooldownTicks() > 0 && !player.hasPermission("nordworld.fireworks.bypass");
    }

    private boolean coolingDown(Player player, ItemStack item) {
        return player.hasCooldown(Material.FIREWORK_ROCKET) || player.hasCooldown(item);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null
                || item.getType() != Material.FIREWORK_ROCKET
                || (event.getAction() != Action.RIGHT_CLICK_AIR
                        && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        if (limited(event.getPlayer()) && coolingDown(event.getPlayer(), item)) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBoost(PlayerElytraBoostEvent event) {
        if (limited(event.getPlayer()) && coolingDown(event.getPlayer(), event.getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLaunch(PlayerLaunchProjectileEvent event) {
        if (event.getItemStack().getType() == Material.FIREWORK_ROCKET
                && limited(event.getPlayer())
                && coolingDown(event.getPlayer(), event.getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterBoost(PlayerElytraBoostEvent event) {
        if (!event.isCancelled()) {
            apply(event.getPlayer(), event.getItemStack());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterLaunch(PlayerLaunchProjectileEvent event) {
        if (!event.isCancelled() && event.getItemStack().getType() == Material.FIREWORK_ROCKET) {
            apply(event.getPlayer(), event.getItemStack());
        }
    }

    private void apply(Player player, ItemStack item) {
        int ticks = settings.cooldownTicks();
        if (ticks == 0 || player.hasPermission("nordworld.fireworks.bypass")) {
            return;
        }
        if (player.getCooldown(Material.FIREWORK_ROCKET) < ticks) {
            player.setCooldown(Material.FIREWORK_ROCKET, ticks);
        }
        if (player.getCooldown(item) < ticks) {
            player.setCooldown(item, ticks);
        }
    }
}
