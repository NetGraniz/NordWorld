package com.netgraniz.nordworld;

record FireworkSettings(int cooldownTicks) {
    FireworkSettings {
        if (cooldownTicks < 0 || cooldownTicks > 12_000) {
            throw new IllegalArgumentException("cooldown-ticks must be an integer from 0 to 12000");
        }
    }
}
