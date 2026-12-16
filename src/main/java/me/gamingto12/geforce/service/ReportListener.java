package me.gamingto12.geforce.service;

import me.gamingto12.geforce.model.Report;

/**
 * Notified after a report was stored or changed. Always called on the server thread, so Bukkit can be used freely;
 * do slow work (network, disk) elsewhere.
 */
public interface ReportListener
{
    default void onCreated(Report report) {}

    default void onUpdated(Report report) {}
}
