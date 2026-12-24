package me.gamingto12.geforce.listener;

import discord4j.core.object.entity.PartialMember;
import discord4j.core.object.entity.User;
import discord4j.core.GatewayDiscordClient;
import discord4j.core.event.domain.message.MessageCreateEvent;
import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.event.DiscordReadyEvent;
import me.gamingto12.api.event.DiscordShutdownEvent;
import me.gamingto12.api.event.Subscribe;
import me.gamingto12.api.minecraft.helpers.TextUtils;
import me.gamingto12.api.minecraft.listener.HexalonListener;
import me.gamingto12.geforce.GeForce;
import me.gamingto12.geforce.model.StaffChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;

import java.util.Objects;

public final class StaffChatFormatter extends HexalonListener<GeForce>
{
    private static final String CHAT_FORMAT =
            "<dark_gray>[<red>Staff</red>] <gold><name><tag> <dark_gray>-> <red><message>";

    private final HexalonApi api;
    private volatile Disposable discordMessages;

    public StaffChatFormatter()
    {
        this.api = HexalonApi.get();
        api.events().subscribe(plugin, this);
        api.client().ifPresent(this::attachDiscord);
    }

    @EventHandler
    public void onAdminChat(StaffChatEvent event)
    {
        final String senderName = event.getSenderName() != null
                ? event.getSenderName()
                : (event.getCommandSender() != null ? event.getCommandSender().getName() : "Console");

        final Component senderDisplay = event.getSenderDisplay() != null
                ? event.getSenderDisplay()
                : Component.text(senderName);

        final Component formatted = mmDeserialize(CHAT_FORMAT,
                TextUtils.placeholder("name", senderName),
                TextUtils.placeholder("display_name", senderDisplay),
                TextUtils.placeholder("tag", resolveTag(event)),
                TextUtils.placeholder("message", event.getMessage()));

        Bukkit.broadcast(formatted, "geforce.staff");
    }

    @Subscribe
    public void onDiscordReady(DiscordReadyEvent event)
    {
        attachDiscord(event.getClient());
    }

    @Subscribe
    public void onDiscordShutdown(DiscordShutdownEvent event)
    {
        final Disposable current = discordMessages;
        if (current != null)
        {
            current.dispose();
            discordMessages = null;
        }
    }

    private void attachDiscord(GatewayDiscordClient client)
    {
        final Disposable previous = discordMessages;
        if (previous != null)
            previous.dispose();

        discordMessages = client.on(MessageCreateEvent.class, event ->
        {
            if (event.getMessage().getWebhookId().isPresent()
                    || event.getMessage().getAuthor().map(User::isBot).orElse(true))
                return Mono.empty();

            if (api.channels().id("adminchat")
                    .filter(event.getMessage().getChannelId()::equals)
                    .isEmpty())
                return Mono.empty();

            final String content = event.getMessage().getContent().trim();
            if (content.isEmpty())
                return Mono.empty();

            final String senderName = event.getMember()
                    .map(PartialMember::getDisplayName)
                    .orElseGet(() -> event.getMessage().getAuthor()
                            .map(User::getUsername)
                            .orElse("Discord"));

            Bukkit.getScheduler().runTask(plugin, () ->
                    new StaffChatEvent(false, null, Component.text(senderName), senderName,
                            Component.text(content), StaffChatEvent.DISCORD_SOURCE).callEvent());
            return Mono.empty();
        }).subscribe();
    }

    @EventHandler
    public void discordToAdminChat(StaffChatEvent event)
    {
        // Don't echo what we forwarded from Discord, and do nothing without a dedicated channel (staff only!)
        if (event.getSource().equals(StaffChatEvent.DISCORD_SOURCE) || api.channels().id("adminchat").isEmpty())
            return;

        final CommandSender sender = event.getCommandSender();
        final String senderName = event.getSenderName() != null ? event.getSenderName() : Objects.requireNonNull(sender).getName();
        final String message = TextUtils.toPlainText(event.getMessage());

        if (sender instanceof Player player && api.webhooks().isEnabled())
        {
            api.webhooks().sendAsPlayer("adminchat", player, message).exceptionally(error ->
            {
                api.channels().send("adminchat", "**" + escape(player.getName()) + "** » " + message).subscribe();
                return null;
            });
            return;
        }

        final String displayName = getSenderDisplayName(sender, event.getSenderDisplay(), senderName);
        api.channels().send("adminchat", "**" + escape(displayName) + "** » " + message).subscribe();
    }

    /**
     * @return " <prefix>" for an in-game player with a LuckPerms prefix, " [Discord]" for a
     *         Discord-origin message, or an empty component otherwise. The leading space is baked
     *         in here (rather than in the format string) so the tag disappears cleanly when empty.
     */
    private Component resolveTag(StaffChatEvent event)
    {
        if (event.getSource().equals(StaffChatEvent.DISCORD_SOURCE))
        {
            return mmDeserialize(" <dark_gray>[<blue>Discord</blue>]");
        }

        if (event.getCommandSender() instanceof ConsoleCommandSender)
        {
            return mmDeserialize(" <dark_gray>[<dark_purple>Console</dark_purple>]");
        }

        return Component.empty();
    }

    private String getSenderDisplayName(CommandSender sender, Component fallback, String senderName)
    {
        if (sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender)
            return sender.getName();

        if (sender instanceof Mob mob && mob.customName() != null)
            return TextUtils.toPlainText(mob.customName());

        if (fallback != null)
            return TextUtils.toPlainText(fallback);

        return sender != null ? sender.getName() : senderName;
    }

    /** Stops names from formatting Discord messages. */
    private static String escape(String text)
    {
        return text.replaceAll("([\\\\*_~`|>])", "\\\\$1");
    }
}
