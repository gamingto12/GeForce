package me.gamingto12.geforce.config;

import java.util.Locale;

import me.gamingto12.geforce.GeForce;
import org.jetbrains.annotations.Nullable;

import me.gamingto12.geforce.model.Report;
import me.gamingto12.geforce.util.TimeAgo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** Messages from the {@code messages} section of config.yml, rendered with MiniMessage. */
public final class Messages
{
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private final GeForce plugin;

    public Messages(GeForce plugin)
    {
        this.plugin = plugin;
    }

    public Component get(String key, TagResolver... placeholders)
    {
        final String raw = plugin.getConfig().getString("messages." + key);
        if (raw == null)
            return Component.text("Missing message: " + key);
        return MINI.deserialize(raw, placeholders);
    }

    public static TagResolver report(Report report)
    {
        return report(report, Integer.MAX_VALUE);
    }

    public static TagResolver report(Report report, int maxReason)
    {
        final String reason = report.reason().length() <= maxReason
                ? report.reason()
                : report.reason().substring(0, Math.max(0, maxReason - 1)) + "…";

        return TagResolver.resolver(
                Placeholder.parsed("id", Integer.toString(report.id())),
                Placeholder.parsed("status", report.status().name().toLowerCase(Locale.ROOT)),
                Placeholder.parsed("status_color", report.status().color()),
                Placeholder.unparsed("reporter", report.reporterName()),
                Placeholder.unparsed("target", report.targetName()),
                Placeholder.unparsed("reason", reason),
                Placeholder.unparsed("world", report.world()),
                Placeholder.unparsed("x", Long.toString(Math.round(report.x()))),
                Placeholder.unparsed("y", Long.toString(Math.round(report.y()))),
                Placeholder.unparsed("z", Long.toString(Math.round(report.z()))),
                Placeholder.unparsed("ago", TimeAgo.since(report.createdAt())),
                Placeholder.unparsed("handler", orDash(report.handledBy())),
                Placeholder.unparsed("note", report.note() == null ? "" : report.note()),
                Placeholder.unparsed("note_dash", orDash(report.note())),
                Placeholder.unparsed("evidence", report.evidence().isBlank() ? "-" : report.evidence()));
    }

    private static String orDash(@Nullable String value)
    {
        return value == null || value.isBlank() ? "-" : value;
    }
}
