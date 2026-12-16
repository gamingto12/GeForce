package me.gamingto12.geforce.config;

import java.util.HashSet;
import java.util.Set;

import me.gamingto12.geforce.GeForce;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.FileConfiguration;

/** Typed access to config.yml. Values are read on demand, so {@code /reports reload} takes effect immediately. */
public final class Settings
{
    private final GeForce plugin;

    public Settings(GeForce plugin)
    {
        this.plugin = plugin;
    }

    private FileConfiguration config()
    {
        return plugin.getConfig();
    }

    public Component staffChatFormat()
    {
        return plugin.messages().get("staff-chat");
    }

    public int cooldownSeconds()
    {
        return Math.max(0, config().getInt("settings.report-cooldown-seconds", 60));
    }

    public int minReasonLength()
    {
        return Math.max(1, config().getInt("settings.min-reason-length", 3));
    }

    public int maxReasonLength()
    {
        return Math.max(minReasonLength(), config().getInt("settings.max-reason-length", 200));
    }

    public int chatLines()
    {
        return Math.max(0, config().getInt("evidence.chat-lines", 10));
    }

    public boolean alertsEnabled()
    {
        return config().getBoolean("alerts.enabled", true);
    }

    public String alertSound()
    {
        return config().getString("alerts.sound", "");
    }

    public boolean discordEnabled()
    {
        return config().getBoolean("discord.enabled", true);
    }

    public String discordChannel()
    {
        return config().getString("discord.channel", "reports");
    }

    public Set<String> discordStaffRoleIds()
    {
        return new HashSet<>(config().getStringList("discord.staff-role-ids"));
    }
}
