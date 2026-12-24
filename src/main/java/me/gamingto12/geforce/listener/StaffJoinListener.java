package me.gamingto12.geforce.listener;

import me.gamingto12.api.minecraft.helpers.TextUtils;
import me.gamingto12.api.minecraft.listener.HexalonListener;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;
import me.gamingto12.geforce.GeForce;
import me.gamingto12.geforce.service.ReportService;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/** Tells staff how many reports are waiting when they join. */
public final class StaffJoinListener extends HexalonListener<GeForce>
{
    private static final long DELAY_TICKS = 60L;

    private final ReportService service;

    public StaffJoinListener(GeForce plugin, ReportService service)
    {
        super(plugin);
        this.service = service;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event)
    {
        final Player player = event.getPlayer();
        if (!player.hasPermission("geforce.staff"))
            return;

        plugin.getServer().getScheduler().runTaskLater(plugin, () ->
                service.countActive().thenAccept(count ->
                {
                    if (count > 0 && player.isOnline())
                        player.sendMessage(plugin.messages().get("staff-join",
                                TextUtils.placeholder("count", Integer.toString(count))));
                }).exceptionally(error ->
                {
                    plugin.getSLF4JLogger().warn("Could not count open reports", error);
                    return null;
                }), DELAY_TICKS);
    }
}
