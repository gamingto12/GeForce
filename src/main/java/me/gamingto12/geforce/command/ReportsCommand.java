package me.gamingto12.geforce.command;

import java.util.Optional;

import me.gamingto12.api.minecraft.command.HexalonCommand;
import me.gamingto12.api.minecraft.helpers.TextUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import me.gamingto12.api.minecraft.command.annotation.CommandParameters;
import me.gamingto12.geforce.GeForce;
import me.gamingto12.geforce.config.Messages;
import me.gamingto12.geforce.model.Outcome;
import me.gamingto12.geforce.model.Report;
import me.gamingto12.geforce.service.ReportService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

@CommandParameters(name = "reports", description = "Manage player reports",
        usage = "/<command> [list|info|claim|close|dismiss|tp|reload]", permission = "geforce.staff")
public final class ReportsCommand extends HexalonCommand<GeForce>
{
    private static final int LIST_LIMIT = 20;

    private final ReportService service;

    public ReportsCommand(GeForce plugin, ReportService service)
    {
        super(plugin);
        this.service = service;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> id()
    {
        return argument("id", IntegerArgumentType.integer(1));
    }

    private static int id(CommandContext<CommandSourceStack> ctx)
    {
        return IntegerArgumentType.getInteger(ctx, "id");
    }

    private static @Nullable String note(CommandContext<CommandSourceStack> ctx)
    {
        try
        {
            return StringArgumentType.getString(ctx, "note").trim();
        }
        catch (IllegalArgumentException absent)
        {
            return null;
        }
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSourceStack> root)
    {
        root.executes(executes(ctx -> list(sender(ctx))));
        root.then(literal("list").executes(executes(ctx -> list(sender(ctx)))));
        root.then(literal("info").then(id().executes(executes(ctx -> info(sender(ctx), id(ctx))))));
        root.then(literal("claim").then(id().executes(executes(ctx -> claim(sender(ctx), id(ctx))))));
        root.then(literal("tp").then(id().executes(executes(ctx -> teleport(sender(ctx), id(ctx))))));
        root.then(literal("reload").executes(executes(ctx ->
        {
            plugin.reloadConfig();
            sender(ctx).sendMessage(plugin.messages().get("reloaded"));
        })));

        root.then(literal("close").then(id()
                .executes(executes(ctx -> resolve(sender(ctx), id(ctx), true, null)))
                .then(argument("note", StringArgumentType.greedyString())
                        .executes(executes(ctx -> resolve(sender(ctx), id(ctx), true, note(ctx)))))));
        root.then(literal("dismiss").then(id()
                .executes(executes(ctx -> resolve(sender(ctx), id(ctx), false, null)))
                .then(argument("note", StringArgumentType.greedyString())
                        .executes(executes(ctx -> resolve(sender(ctx), id(ctx), false, note(ctx)))))));
    }

    private void list(CommandSender sender)
    {
        service.listActive(LIST_LIMIT).thenAccept(reports ->
        {
            if (reports.isEmpty())
            {
                sender.sendMessage(plugin.messages().get("reports-empty"));
                return;
            }
            sender.sendMessage(plugin.messages().get("reports-header",
                    TextUtils.placeholder("count", Integer.toString(reports.size()))));
            for (final Report report : reports)
                sender.sendMessage(plugin.messages().get("reports-line", Messages.report(report, 50)));
        }).exceptionally(error -> failed(sender, error));
    }

    private void info(CommandSender sender, int id)
    {
        service.find(id).thenAccept(found ->
        {
            if (found.isEmpty())
            {
                sender.sendMessage(plugin.messages().get("not-found", TextUtils.placeholder("id", Integer.toString(id))));
                return;
            }
            final Report report = found.get();
            sender.sendMessage(plugin.messages().get("info", Messages.report(report)));
            if (report.status().isActive())
                sender.sendMessage(plugin.messages().get("info-actions", Messages.report(report)));
        }).exceptionally(error -> failed(sender, error));
    }

    private void claim(CommandSender sender, int id)
    {
        service.claim(id, sender.getName())
                .thenAccept(outcome -> reply(sender, id, outcome, "claimed"))
                .exceptionally(error -> failed(sender, error));
    }

    private void resolve(CommandSender sender, int id, boolean close, @Nullable String note)
    {
        var action = close ? service.close(id, sender.getName(), note) : service.dismiss(id, sender.getName(), note);
        action.thenAccept(outcome -> reply(sender, id, outcome, close ? "closed" : "dismissed"))
                .exceptionally(error -> failed(sender, error));
    }

    private void teleport(CommandSender sender, int id)
    {
        if (!(sender instanceof Player staff))
        {
            sender.sendMessage(plugin.messages().get("players-only"));
            return;
        }
        service.find(id).thenAccept(found ->
        {
            if (found.isEmpty())
            {
                staff.sendMessage(plugin.messages().get("not-found", TextUtils.placeholder("id", Integer.toString(id))));
                return;
            }
            final Report report = found.get();
            final World world = Bukkit.getWorld(report.world());
            if (world == null)
            {
                staff.sendMessage(plugin.messages().get("teleport-failed"));
                return;
            }
            staff.teleportAsync(new Location(world, report.x(), report.y(), report.z()));
            staff.sendMessage(plugin.messages().get("teleported", TextUtils.placeholder("id", Integer.toString(id))));
        }).exceptionally(error -> failed(staff, error));
    }

    private void reply(CommandSender sender, int id, Outcome outcome, String successKey)
    {
        Optional<Report> report = Optional.ofNullable(outcome.report());
        switch (outcome.result())
        {
            case OK -> sender.sendMessage(plugin.messages().get(successKey, TextUtils.placeholder("id", Integer.toString(id))));
            case NOT_FOUND -> sender.sendMessage(plugin.messages().get("not-found",
                    TextUtils.placeholder("id", Integer.toString(id))));
            case ALREADY_HANDLED ->
            {
                final Component message = report.isPresent()
                        ? plugin.messages().get("already-handled", Messages.report(report.get()))
                        : plugin.messages().get("error");
                sender.sendMessage(message);
            }
        }
    }

    private Void failed(CommandSender sender, Throwable error)
    {
        plugin.getSLF4JLogger().error("Report command failed", error);
        sender.sendMessage(plugin.messages().get("error"));
        return null;
    }
}
