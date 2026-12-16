package me.gamingto12.geforce.alert;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import me.gamingto12.geforce.GeForce;
import me.gamingto12.geforce.config.Messages;
import me.gamingto12.geforce.model.Report;
import me.gamingto12.geforce.service.ReportListener;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;

/** In-game side of the report flow: alerts staff about new reports and tells reporters what became of theirs. */
public final class ReportNotifier implements ReportListener
{
    private final GeForce plugin;

    public ReportNotifier(GeForce plugin)
    {
        this.plugin = plugin;
    }

    @Override
    public void onCreated(Report report)
    {
        if (!plugin.settings().alertsEnabled())
            return;

        final Component alert = plugin.messages().get("staff-alert", Messages.report(report));
        final Sound sound = sound();

        for (Player player : Bukkit.getOnlinePlayers())
        {
            if (!player.hasPermission("geforce.staff"))
                continue;
            player.sendMessage(alert);
            if (sound != null)
                player.playSound(sound);
        }
        Bukkit.getConsoleSender().sendMessage(alert);
    }

    @Override
    public void onUpdated(Report report)
    {
        final String key = switch (report.status())
        {
            case CLAIMED -> "notify-claimed";
            case CLOSED -> "notify-closed";
            case DISMISSED -> "notify-dismissed";
            default -> null;
        };
        if (key == null)
            return;

        final Player reporter = Bukkit.getPlayer(report.reporterId());
        if (reporter != null)
            reporter.sendMessage(plugin.messages().get(key, Messages.report(report)));
    }

    private Sound sound()
    {
        final String name;
        name = plugin.settings().alertSound();
        if (name == null || name.isBlank())
            return null;
        try
        {
            return Sound.sound(Key.key(name.trim()), Sound.Source.MASTER, 1f, 1f);
        }
        catch (RuntimeException error) // not a valid key
        {
            plugin.getSLF4JLogger().warn("alerts.sound '{}' is not a valid sound key", name);
            return null;
        }
    }
}
