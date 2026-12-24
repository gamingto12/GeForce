package me.gamingto12.geforce.config;

import java.util.Locale;

import me.gamingto12.api.minecraft.helpers.TextUtils;
import me.gamingto12.geforce.GeForce;
import org.jetbrains.annotations.Nullable;

import me.gamingto12.geforce.model.Report;
import me.gamingto12.geforce.util.TimeAgo;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** Messages from the {@code messages} section of config.yml, rendered with MiniMessage. */
public final class Messages
{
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
        return TextUtils.mm(raw, placeholders);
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
                TextUtils.placeholder("id", Integer.toString(report.id())),
                TextUtils.placeholder("status", report.status().name().toLowerCase(Locale.ROOT)),
                TextUtils.placeholder("status_color", report.status().color()),
                TextUtils.placeholder("reporter", report.reporterName()),
                TextUtils.placeholder("target", report.targetName()),
                TextUtils.placeholder("reason", reason),
                TextUtils.placeholder("world", report.world()),
                TextUtils.placeholder("x", Long.toString(Math.round(report.x()))),
                TextUtils.placeholder("y", Long.toString(Math.round(report.y()))),
                TextUtils.placeholder("z", Long.toString(Math.round(report.z()))),
                TextUtils.placeholder("ago", TimeAgo.since(report.createdAt())),
                TextUtils.placeholder("handler", orDash(report.handledBy())),
                TextUtils.placeholder("note", report.note() == null ? "" : report.note()),
                TextUtils.placeholder("note_dash", orDash(report.note())),
                TextUtils.placeholder("evidence", report.evidence().isBlank() ? "-" : report.evidence()));
    }

    private static String orDash(@Nullable String value)
    {
        return value == null || value.isBlank() ? "-" : value;
    }
}
