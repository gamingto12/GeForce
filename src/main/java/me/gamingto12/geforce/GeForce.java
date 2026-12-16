package me.gamingto12.geforce;

import java.io.IOException;
import java.sql.SQLException;

import lombok.Getter;
import me.gamingto12.geforce.command.StaffChatCommand;
import me.gamingto12.geforce.config.Messages;
import me.gamingto12.geforce.config.Settings;
import me.gamingto12.geforce.listener.StaffChatFormatter;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import me.gamingto12.api.minecraft.command.CommandLoader;
import me.gamingto12.api.minecraft.listener.ListenerLoader;
import me.gamingto12.geforce.alert.ReportNotifier;
import me.gamingto12.geforce.command.ReportCommand;
import me.gamingto12.geforce.command.ReportsCommand;
import me.gamingto12.geforce.discord.DiscordHook;
import me.gamingto12.geforce.listener.ChatBuffer;
import me.gamingto12.geforce.listener.ChatEvidenceListener;
import me.gamingto12.geforce.listener.StaffJoinListener;
import me.gamingto12.geforce.service.ReportService;
import me.gamingto12.geforce.storage.SqliteReportStore;

public final class GeForce extends JavaPlugin
{
    @Getter private static GeForce instance;
    private Settings settings;
    private Messages messages;
    private @Nullable ReportService service;
    private @Nullable ListenerLoader listeners;
    private @Nullable Runnable stopDiscord;

    @Override
    public void onLoad()
    {
        instance = this;
    }

    @Override
    public void onEnable()
    {
        saveDefaultConfig();
        settings = new Settings(this);
        messages = new Messages(this);

        try
        {
            service = new ReportService(this, new SqliteReportStore(getDataFolder().toPath().resolve("reports.db")));
        }
        catch (SQLException | IOException error)
        {
            getSLF4JLogger().error("Could not open the reports database. Is the server's SQLite driver available?", error);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        final ChatBuffer chat = new ChatBuffer();
        service.addListener(new ReportNotifier(this));

        listeners = new ListenerLoader(this)
                .add(
                        new ChatEvidenceListener(this, chat),
                        new StaffJoinListener(this, service),
                        new StaffChatFormatter());
        listeners.loadListeners();

        new CommandLoader(this).add(
                        new ReportCommand(this, service, chat),
                        new ReportsCommand(this, service),
                        new StaffChatCommand()).registerOn();

        enableDiscord();
    }

    @Override
    public void onDisable()
    {
        if (stopDiscord != null)
            stopDiscord.run();
        if (listeners != null)
            listeners.unloadListeners();
        if (service != null)
            service.shutdown();
    }

    private void enableDiscord()
    {
        if (!settings.discordEnabled())
            return;
        if (!getServer().getPluginManager().isPluginEnabled("Hexalon"))
        {
            getSLF4JLogger().info("Hexalon is not installed; reports will not be posted to Discord.");
            return;
        }

        try
        {
            stopDiscord = DiscordHook.start(this);
            getSLF4JLogger().info("Hexalon found; reports will be posted to Discord.");
        }
        catch (Throwable error)
        {
            getSLF4JLogger().warn("Could not enable the Discord integration: {}", error.toString());
        }
    }

    public Settings settings()
    {
        return settings;
    }

    public Messages messages()
    {
        return messages;
    }

    public ReportService service()
    {
        if (service == null)
            throw new IllegalStateException("GeForce is not enabled");
        return service;
    }
}
