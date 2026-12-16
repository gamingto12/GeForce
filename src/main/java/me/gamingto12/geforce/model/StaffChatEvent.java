package me.gamingto12.geforce.model;

import java.util.Objects;

import me.gamingto12.geforce.GeForce;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import net.kyori.adventure.key.Namespaced;
import net.kyori.adventure.text.Component;

import lombok.Getter;
import lombok.NonNull;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Getter
public final class StaffChatEvent extends Event
{
    @Getter
    private static final HandlerList handlerList = new HandlerList();

    public static final Namespaced DISCORD_SOURCE = NamespacedKey.fromString("staffchat", GeForce.getInstance());

    private final @Nullable CommandSender commandSender;
    private final @Nullable Component senderDisplay;
    private final @Nullable String senderName;
    private final @NonNull Component message;
    private final @NonNull Namespaced source;

    /**
     * Creates an admin-chat event.
     *
     * @param async whether the event is asynchronous
     * @param commandSender the originating command sender, if sent in game
     * @param senderDisplay the display name for a non-player sender
     * @param senderName the plain name of the sender
     * @param message the chat message
     * @param source the platform or system that originated the message
     */
    public StaffChatEvent(boolean async, @Nullable CommandSender commandSender, @Nullable Component senderDisplay,
                          @Nullable String senderName, @NonNull Component message, @NonNull Namespaced source)
    {
        super(async);

        // Must have either a CommandSender, or both a display name and sender name explicitly provided.
        if (commandSender == null)
        {
            Objects.requireNonNull(senderName, "senderName must be non-null when commandSender is null");
            Objects.requireNonNull(senderDisplay, "senderDisplay must be non-null when commandSender is null");
        }
        else if (senderName == null && senderDisplay == null)
        {
            Objects.requireNonNull(commandSender);
        }

        this.commandSender = commandSender;
        this.senderDisplay = senderDisplay;
        this.senderName = senderName;
        this.message = message;
        this.source = source;
    }

    /** @return the handler list for this event */
    @Override
    public @NotNull HandlerList getHandlers()
    {
        return handlerList;
    }
}
