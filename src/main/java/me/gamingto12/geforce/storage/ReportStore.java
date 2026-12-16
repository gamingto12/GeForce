package me.gamingto12.geforce.storage;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import me.gamingto12.geforce.model.NewReport;
import me.gamingto12.geforce.model.Outcome;
import me.gamingto12.geforce.model.Report;
import me.gamingto12.geforce.model.ReportStatus;

/**
 * Where reports are kept. Every method blocks, so call them from a background thread; {@code ReportService} does
 * that. Implementations must be thread-safe.
 */
public interface ReportStore extends AutoCloseable
{
    Report insert(NewReport report) throws SQLException;

    Optional<Report> find(int id) throws SQLException;

    /** Open and claimed reports, oldest first. */
    List<Report> listActive(int limit) throws SQLException;

    int countActive() throws SQLException;

    boolean hasActive(UUID reporterId, UUID targetId) throws SQLException;

    Outcome transition(int id, Set<ReportStatus> allowedFrom, ReportStatus status, String handler, @Nullable String note)
            throws SQLException;

    void setDiscordMessage(int id, long messageId) throws SQLException;

    @Override
    void close();
}
