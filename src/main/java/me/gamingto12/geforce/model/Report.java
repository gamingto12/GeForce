package me.gamingto12.geforce.model;

import java.time.Instant;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

/** A stored report. Immutable: a change of status produces a new instance. */
public record Report(
        int id,
        UUID reporterId,
        String reporterName,
        UUID targetId,
        String targetName,
        String reason,
        String world,
        double x,
        double y,
        double z,
        String evidence,
        Instant createdAt,
        ReportStatus status,
        @Nullable String handledBy,
        @Nullable Instant handledAt,
        @Nullable String note,
        @Nullable Long discordMessageId)
{}
