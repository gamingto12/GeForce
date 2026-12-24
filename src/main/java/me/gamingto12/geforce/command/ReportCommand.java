package me.gamingto12.geforce.command;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import me.gamingto12.api.minecraft.command.HexalonCommand;
import me.gamingto12.api.minecraft.helpers.TextUtils;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import me.gamingto12.api.minecraft.command.annotation.CommandParameters;
import me.gamingto12.geforce.GeForce;
import me.gamingto12.geforce.config.Settings;
import me.gamingto12.geforce.listener.ChatBuffer;
import me.gamingto12.geforce.model.NewReport;
import me.gamingto12.geforce.service.ReportService;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

@CommandParameters(name = "report", description = "Report a player to the staff", usage = "/<command> <player> <reason>",
        permission = "geforce.report")
public final class ReportCommand extends HexalonCommand<GeForce>
{
    private final ReportService service;
    private final ChatBuffer chat;
    private final Map<UUID, Long> lastReport = new ConcurrentHashMap<>();

    public ReportCommand(GeForce plugin, ReportService service, ChatBuffer chat)
    {
        super(plugin);
        this.service = service;
        this.chat = chat;
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSourceStack> root)
    {
        root.then(argument("target", ArgumentTypes.player())
                .then(argument("reason", StringArgumentType.greedyString())
                        .executes(executes(this::submit))));
    }

    private void submit(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException
    {
        final Player reporter = playerSender(ctx);
        if (reporter == null)
        {
            sender(ctx).sendMessage(plugin.messages().get("players-only"));
            return;
        }

        final Player target = player(ctx, "target");
        final String reason = StringArgumentType.getString(ctx, "reason").trim();
        final Settings settings = plugin.settings();

        if (reporter.getUniqueId().equals(target.getUniqueId()))
        {
            reporter.sendMessage(plugin.messages().get("report-self"));
            return;
        }
        if (reason.length() < settings.minReasonLength())
        {
            reporter.sendMessage(plugin.messages().get("report-reason-short",
                    TextUtils.placeholder("min", Integer.toString(settings.minReasonLength()))));
            return;
        }
        if (reason.length() > settings.maxReasonLength())
        {
            reporter.sendMessage(plugin.messages().get("report-reason-long",
                    TextUtils.placeholder("max", Integer.toString(settings.maxReasonLength()))));
            return;
        }

        final long remaining = cooldownRemaining(reporter, settings);
        if (remaining > 0)
        {
            reporter.sendMessage(plugin.messages().get("report-cooldown",
                    TextUtils.placeholder("seconds", Long.toString(remaining))));
            return;
        }

        // Everything that reads from Bukkit is captured here, on the server thread.
        final Location where = target.getLocation();
        final NewReport report = new NewReport(
                reporter.getUniqueId(), reporter.getName(),
                target.getUniqueId(), target.getName(),
                reason,
                where.getWorld().getName(), where.getX(), where.getY(), where.getZ(),
                chat.snapshot(target.getUniqueId()));

        service.hasActive(reporter.getUniqueId(), target.getUniqueId())
                .thenCompose(duplicate ->
                {
                    if (duplicate)
                    {
                        reporter.sendMessage(plugin.messages().get("report-duplicate",
                                TextUtils.placeholder("target", report.targetName())));
                        return CompletableFuture.<Void>completedFuture(null);
                    }
                    lastReport.put(reporter.getUniqueId(), System.currentTimeMillis());
                    return service.create(report).thenAccept(stored -> reporter.sendMessage(
                            plugin.messages().get("report-sent",
                                    TextUtils.placeholder("id", Integer.toString(stored.id())),
                                    TextUtils.placeholder("target", stored.targetName()))));
                })
                .exceptionally(error ->
                {
                    plugin.getSLF4JLogger().error("Could not save a report", error);
                    reporter.sendMessage(plugin.messages().get("report-failed"));
                    return null;
                });
    }

    private long cooldownRemaining(Player reporter, Settings settings)
    {
        if (reporter.hasPermission("geforce.bypass-cooldown"))
            return 0;
        final Long last = lastReport.get(reporter.getUniqueId());
        if (last == null)
            return 0;
        final long waitMillis = settings.cooldownSeconds() * 1000L - (System.currentTimeMillis() - last);
        return waitMillis <= 0 ? 0 : (waitMillis + 999) / 1000;
    }
}
