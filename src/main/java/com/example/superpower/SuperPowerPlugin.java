package com.example.superpower;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class SuperPowerPlugin extends JavaPlugin implements Listener {

    /** Seconds of online time before a player receives their power (24 minutes). */
    private static final int GRANT_SECONDS = 24 * 60;

    private final Map<UUID, Integer> playtime = new HashMap<>();
    private final Set<UUID> granted = new HashSet<>();
    private final Map<UUID, Set<Power>> powers = new HashMap<>();

    private File dataFile;
    private final Random random = new Random();

    @Override
    public void onEnable() {
        dataFile = new File(getDataFolder(), "data.yml");
        load();
        Bukkit.getPluginManager().registerEvents(this, this);

        // Runs once per second: counts online time and keeps effects applied.
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                UUID id = p.getUniqueId();
                if (!granted.contains(id)) {
                    int t = playtime.merge(id, 1, Integer::sum);
                    if (t >= GRANT_SECONDS) {
                        grantRandomPower(p);
                    }
                }
                applyPowers(p);
            }
        }, 20L, 20L);

        // Autosave every 2 minutes.
        Bukkit.getScheduler().runTaskTimer(this, this::save, 2400L, 2400L);
    }

    @Override
    public void onDisable() {
        save();
    }

    private void grantRandomPower(Player p) {
        UUID id = p.getUniqueId();
        granted.add(id);
        Power power = Power.values()[random.nextInt(Power.values().length)];
        powers.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(power);
        applyPowers(p);
        p.showTitle(Title.title(
                Component.text("SUPER POWER!", NamedTextColor.GOLD),
                Component.text("You got: " + power.display(), NamedTextColor.YELLOW)));
        p.sendMessage(Component.text("You've been online 24 minutes and received: " + power.display()
                + "! Kill another player to steal their power.", NamedTextColor.GOLD));
        save();
    }

    private void applyPowers(Player p) {
        Set<Power> set = powers.get(p.getUniqueId());
        if (set == null) return;
        for (Power power : set) {
            var current = p.getPotionEffect(power.type());
            if (current == null || !current.isInfinite()) {
                p.addPotionEffect(power.effect());
            }
        }
    }

    private void removeEffects(Player p, Set<Power> set) {
        for (Power power : set) {
            p.removePotionEffect(power.type());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        applyPowers(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        save();
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        // Death clears potion effects, so give powers back (natural deaths keep the power).
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> applyPowers(p), 2L);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller(); // null for natural deaths, mobs, fall, lava, etc.
        if (killer == null || killer.equals(victim)) return;

        Set<Power> stolen = powers.get(victim.getUniqueId());
        if (stolen == null || stolen.isEmpty()) return;

        Set<Power> copy = new LinkedHashSet<>(stolen);
        stolen.clear();
        removeEffects(victim, copy);

        Set<Power> killerSet = powers.computeIfAbsent(killer.getUniqueId(), k -> new LinkedHashSet<>());
        killerSet.addAll(copy);
        applyPowers(killer);

        StringBuilder names = new StringBuilder();
        for (Power power : copy) {
            if (names.length() > 0) names.append(", ");
            names.append(power.display());
        }
        killer.sendMessage(Component.text("You stole: " + names + " from " + victim.getName() + "!",
                NamedTextColor.GREEN));
        victim.sendMessage(Component.text(killer.getName() + " stole your power!", NamedTextColor.RED));
        save();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return true;
        }
        UUID id = p.getUniqueId();
        Set<Power> set = powers.get(id);
        if (set != null && !set.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (Power power : set) {
                if (names.length() > 0) names.append(", ");
                names.append(power.display());
            }
            p.sendMessage(Component.text("Your powers: " + names, NamedTextColor.GOLD));
        } else if (granted.contains(id)) {
            p.sendMessage(Component.text("You have no power. Kill a player to steal one!", NamedTextColor.RED));
        } else {
            int left = Math.max(0, GRANT_SECONDS - playtime.getOrDefault(id, 0));
            p.sendMessage(Component.text("Your power arrives in " + (left / 60) + "m " + (left % 60) + "s.",
                    NamedTextColor.YELLOW));
        }
        return true;
    }

    private void load() {
        if (!dataFile.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(dataFile);
        var sec = cfg.getConfigurationSection("players");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                playtime.put(id, sec.getInt(key + ".playtime"));
                if (sec.getBoolean(key + ".granted")) granted.add(id);
                Set<Power> set = new LinkedHashSet<>();
                for (String n : sec.getStringList(key + ".powers")) {
                    try { set.add(Power.valueOf(n)); } catch (IllegalArgumentException ignored) { }
                }
                powers.put(id, set);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        Set<UUID> all = new HashSet<>(playtime.keySet());
        all.addAll(powers.keySet());
        all.addAll(granted);
        for (UUID id : all) {
            String base = "players." + id;
            cfg.set(base + ".playtime", playtime.getOrDefault(id, 0));
            cfg.set(base + ".granted", granted.contains(id));
            List<String> names = new ArrayList<>();
            for (Power p : powers.getOrDefault(id, Collections.emptySet())) names.add(p.name());
            cfg.set(base + ".powers", names);
        }
        try {
            getDataFolder().mkdirs();
            cfg.save(dataFile);
        } catch (IOException ex) {
            getLogger().warning("Could not save data.yml: " + ex.getMessage());
        }
    }
}
