package me.gamingto12.geforce.listener;

import me.gamingto12.api.minecraft.listener.HexalonListener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerQuitEvent;

import io.papermc.paper.event.player.AsyncChatEvent;
import me.gamingto12.geforce.GeForce;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Feeds {@link ChatBuffer}. Runs after other plugins, so messages that were cancelled are not recorded. */
public final class ChatEvidenceListener extends HexalonListener<GeForce>
{
    private final ChatBuffer buffer;

    public ChatEvidenceListener(GeForce plugin, ChatBuffer buffer)
    {
        super(plugin);
        this.buffer = buffer;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event)
    {
        final String text = PlainTextComponentSerializer.plainText().serialize(event.message());
        buffer.add(event.getPlayer().getUniqueId(), text, plugin.settings().chatLines());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event)
    {
        buffer.clear(event.getPlayer().getUniqueId());
    }
}
