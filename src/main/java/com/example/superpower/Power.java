package com.example.superpower;

import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public enum Power {
    SPEED("Super Speed", PotionEffectType.SPEED, 2),
    JUMP("Mega Jump", PotionEffectType.JUMP_BOOST, 3),
    STRENGTH("Super Strength", PotionEffectType.STRENGTH, 1),
    RESISTANCE("Iron Skin", PotionEffectType.RESISTANCE, 1),
    REGEN("Regeneration", PotionEffectType.REGENERATION, 0),
    FIRE("Fire Immunity", PotionEffectType.FIRE_RESISTANCE, 0),
    NIGHT("Night Vision", PotionEffectType.NIGHT_VISION, 0),
    HASTE("Super Mining", PotionEffectType.HASTE, 2),
    WATER("Water Breathing", PotionEffectType.WATER_BREATHING, 0),
    DOLPHIN("Swimmer", PotionEffectType.DOLPHINS_GRACE, 0),
    FEATHER("Feather Fall", PotionEffectType.SLOW_FALLING, 0),
    HEALTH("Extra Hearts", PotionEffectType.HEALTH_BOOST, 2);

    private final String display;
    private final PotionEffectType type;
    private final int amplifier;

    Power(String display, PotionEffectType type, int amplifier) {
        this.display = display;
        this.type = type;
        this.amplifier = amplifier;
    }

    public String display() { return display; }
    public PotionEffectType type() { return type; }

    public PotionEffect effect() {
        return new PotionEffect(type, PotionEffect.INFINITE_DURATION, amplifier, true, false, true);
    }
}
