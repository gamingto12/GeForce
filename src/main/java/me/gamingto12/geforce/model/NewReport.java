package me.gamingto12.geforce.model;

import java.util.UUID;

/** A report that has been filled in but not yet stored (so it has no id). */
public record NewReport(
        UUID reporterId,
        String reporterName,
        UUID targetId,
        String targetName,
        String reason,
        String world,
        double x,
        double y,
        double z,
        String evidence)
{}
