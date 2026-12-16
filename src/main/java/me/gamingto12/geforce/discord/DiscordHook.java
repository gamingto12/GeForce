package me.gamingto12.geforce.discord;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import me.gamingto12.geforce.util.TextUtils;
import net.kyori.adventure.key.Namespaced;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.entity.Mob;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import discord4j.common.util.Snowflake;
import discord4j.core.GatewayDiscordClient;
import discord4j.core.event.domain.interaction.ButtonInteractionEvent;
import discord4j.core.object.component.ActionRow;
import discord4j.core.object.component.Button;
import discord4j.core.object.component.TopLevelMessageComponent;
import discord4j.core.object.entity.Member;
import discord4j.core.spec.EmbedCreateFields;
import discord4j.core.spec.EmbedCreateSpec;
import discord4j.core.spec.MessageCreateSpec;
import discord4j.core.spec.MessageEditMono;
import discord4j.rest.util.Color;
import me.gamingto12.api.HexalonApi;
import me.gamingto12.api.event.DiscordReadyEvent;
import me.gamingto12.api.event.Subscribe;
import me.gamingto12.geforce.GeForce;
import me.gamingto12.geforce.model.Outcome;
import me.gamingto12.geforce.model.Report;
import me.gamingto12.geforce.model.ReportStatus;
import me.gamingto12.geforce.service.ReportListener;
import me.gamingto12.geforce.service.ReportService;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;

/**
 * Posts reports to a Discord channel through Hexalon, and lets staff claim, close or dismiss them with buttons.
 */
public final class DiscordHook implements ReportListener
{
    private static final String PREFIX = "geforce";
    private static final int FIELD_LIMIT = 1000;

    private final GeForce plugin;
    private final ReportService service;
    private final Logger logger;
    private final HexalonApi api;
    private final Map<Integer, Long> messages = new ConcurrentHashMap<>();
    private volatile @Nullable Disposable buttons;

    private DiscordHook(GeForce plugin)
    {
        this.plugin = plugin;
        this.service = plugin.service();
        this.api = HexalonApi.get();
        this.logger = plugin.getSLF4JLogger();
    }

    /**
     * Connects to Hexalon.
     *
     * @return a task that disconnects again
     * @throws IllegalStateException if Hexalon is not enabled
     */
    public static Runnable start(GeForce plugin)
    {
        DiscordHook hook = new DiscordHook(plugin);
        hook.enable();
        return hook::disable;
    }

    private void enable()
    {
        api.events().subscribe(plugin, this);
        service.addListener(this);
        api.client().ifPresent(this::attach);
    }

    private void disable()
    {
        service.removeListener(this);
        api.events().unsubscribe(this);
        Disposable current = buttons;
        if (current != null)
            current.dispose();
    }

    @Subscribe
    public void onReady(DiscordReadyEvent event)
    {
        attach(event.getClient());
    }

    private void attach(GatewayDiscordClient client)
    {
        Disposable previous = buttons;
        if (previous != null)
            previous.dispose();

        buttons = client.on(ButtonInteractionEvent.class, event -> handleButton(event)
                        .onErrorResume(error ->
                        {
                            logger.warn("Could not handle a report button: {}", error.toString());
                            return Mono.empty();
                        }))
                .subscribe();
    }

    @Override
    public void onCreated(Report report)
    {
        api.channels().get(plugin.settings().discordChannel())
                .flatMap(channel -> channel.createMessage(MessageCreateSpec.builder()
                        .embeds(List.of(embed(report)))
                        .components(rows(report))
                        .build()))
                .doOnNext(message ->
                {
                    long id = message.getId().asLong();
                    messages.put(report.id(), id);
                    service.setDiscordMessage(report.id(), id);
                })
                .doOnError(error -> logger.warn("Could not post report #{} to Discord: {}", report.id(), error.toString()))
                .onErrorResume(error -> Mono.empty())
                .switchIfEmpty(Mono.fromRunnable(() -> logger.debug(
                        "Report #{} was not posted: Discord channel '{}' is not configured in Hexalon or the bot is offline.",
                        report.id(), plugin.settings().discordChannel())))
                .subscribe();
    }

    @Override
    public void onUpdated(Report report)
    {
        Long messageId = messages.get(report.id());
        if (messageId == null)
            messageId = report.discordMessageId();
        if (messageId == null)
            return;

        Snowflake id = Snowflake.of(messageId);
        List<TopLevelMessageComponent> rows = rows(report);

        api.channels().get(plugin.settings().discordChannel())
                .flatMap(channel -> channel.getMessageById(id))
                .flatMap(message ->
                {
                    MessageEditMono edit = message.edit().withEmbeds(embed(report));
                    return rows.isEmpty()
                            ? edit.withComponents()
                            : edit.withComponents(rows.toArray(new TopLevelMessageComponent[0]));
                })
                .doOnError(error -> logger.warn("Could not update report #{} on Discord: {}", report.id(), error.toString()))
                .onErrorResume(error -> Mono.empty())
                .subscribe();
    }

    private Mono<Void> handleButton(ButtonInteractionEvent event)
    {
        final String[] parts = event.getCustomId().split(":");
        if (parts.length != 3 || !parts[0].equals(PREFIX))
            return Mono.empty(); // another plugin's button

        int id;
        try
        {
            id = Integer.parseInt(parts[2]);
        }
        catch (NumberFormatException error)
        {
            return Mono.empty();
        }

        final Member member = event.getInteraction().getMember().orElse(null);
        if (!isStaff(member))
            return event.reply("You are not allowed to handle reports.").withEphemeral(true);

        final String staff = staffName(member);
        final CompletableFuture<Outcome> change = switch (parts[1])
        {
            case "claim" -> service.claim(id, staff);
            case "close" -> service.close(id, staff, null);
            case "dismiss" -> service.dismiss(id, staff, null);
            default -> null;
        };
        if (change == null)
            return Mono.empty();

        return Mono.fromFuture(change).flatMap(outcome ->
        {
            final Mono<Void> response;
            if (outcome.ok())
                response = event.deferEdit(); // the message itself is updated by onUpdated
            else if (outcome.result() == Outcome.Result.NOT_FOUND)
                response = event.reply("That report no longer exists.").withEphemeral(true);
            else
                response = event.reply(alreadyHandled(outcome.report())).withEphemeral(true);
            return response;
        });
    }

    private String staffName(Member member)
    {
        return api.links().byDiscord(member.getId())
                .map(account -> Bukkit.getOfflinePlayer(account.minecraftId()).getName())
                .orElse(member.getDisplayName() + " (Discord)");
    }

    private boolean isStaff(@Nullable Member member)
    {
        if (member == null)
            return false;
        final Set<String> allowed = plugin.settings().discordStaffRoleIds();
        if (allowed.isEmpty())
            return false;
        final Set<String> actual = member.getRoleIds().stream()
                .map(Snowflake::asString)
                .collect(java.util.stream.Collectors.toSet());
        boolean allowedRole = actual.stream().anyMatch(allowed::contains);
        if (!allowedRole)
        {
            logger.debug("Discord report button denied for {}: configured role IDs={}, member role IDs={}",
                    member.getId().asString(), allowed, actual);
        }
        return allowedRole;
    }

    private static String alreadyHandled(@Nullable Report report)
    {
        if (report == null)
            return "That report was already handled.";
        final String by = report.handledBy() == null ? "someone" : report.handledBy();
        return "Report #" + report.id() + " is already " + report.status().name().toLowerCase() + " (" + by + ").";
    }

    private static EmbedCreateSpec embed(Report report)
    {
        final EmbedCreateSpec.Builder builder = EmbedCreateSpec.builder()
                .title("Report #" + report.id() + " · " + report.status().name().toLowerCase())
                .description(limit(report.reason(), 2000))
                .color(Color.of(colorOf(report.status())))
                .timestamp(report.createdAt())
                .footer(EmbedCreateFields.Footer.of("GeForce", null))
                .addField("Reported player", limit(report.targetName(), FIELD_LIMIT), true)
                .addField("Reporter", limit(report.reporterName(), FIELD_LIMIT), true)
                .addField("Location", String.format("%s %d, %d, %d", report.world(),
                        Math.round(report.x()), Math.round(report.y()), Math.round(report.z())), false);

        if (!report.evidence().isBlank())
        {
            final String lines = report.evidence().replace("```", "'''");
            builder.addField("Recent chat of " + limit(report.targetName(), 100),
                    "```\n" + limit(lines, FIELD_LIMIT - 10) + "\n```", false);
        }
        if (report.handledBy() != null)
            builder.addField(report.status() == ReportStatus.CLAIMED ? "Claimed by" : "Handled by",
                    limit(report.handledBy(), FIELD_LIMIT), true);
        if (report.note() != null && !report.note().isBlank())
            builder.addField("Note", limit(report.note(), FIELD_LIMIT), false);

        return builder.build();
    }

    private static List<TopLevelMessageComponent> rows(Report report)
    {
        final List<TopLevelMessageComponent> rows = new ArrayList<>();
        if (report.status() == ReportStatus.OPEN)
        {
            rows.add(ActionRow.of(
                    Button.success(PREFIX + ":claim:" + report.id(), "Claim"),
                    Button.primary(PREFIX + ":close:" + report.id(), "Close"),
                    Button.danger(PREFIX + ":dismiss:" + report.id(), "Dismiss")));
        }
        else if (report.status() == ReportStatus.CLAIMED)
        {
            rows.add(ActionRow.of(
                    Button.primary(PREFIX + ":close:" + report.id(), "Close"),
                    Button.danger(PREFIX + ":dismiss:" + report.id(), "Dismiss")));
        }
        return rows;
    }

    private static int colorOf(ReportStatus status)
    {
        return switch (status)
        {
            case OPEN -> 0xD64545;
            case CLAIMED -> 0xF59E0B;
            case CLOSED -> 0x22C55E;
            case DISMISSED -> 0x6B7280;
        };
    }

    private static String limit(String text, int max)
    {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}