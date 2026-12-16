package me.gamingto12.geforce.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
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
 * Stores reports in a single SQLite file. One connection is shared and every method is synchronized, which is plenty
 * for a report system. The SQLite driver is provided by the server, so nothing is bundled.
 */
public final class SqliteReportStore implements ReportStore
{
    private static final String ACTIVE = "('OPEN','CLAIMED')";
    private static final String COLUMNS = "id, reporter_id, reporter_name, target_id, target_name, reason, world, x, y, z, "
            + "evidence, created_at, status, handled_by, handled_at, note, discord_message_id";

    private final Connection connection;

    public SqliteReportStore(Path file) throws SQLException, IOException
    {
        final Path parent = file.toAbsolutePath().getParent();
        if (parent != null)
            Files.createDirectories(parent);

        connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        try (Statement statement = connection.createStatement())
        {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS reports (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        reporter_id TEXT NOT NULL,
                        reporter_name TEXT NOT NULL,
                        target_id TEXT NOT NULL,
                        target_name TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        world TEXT NOT NULL,
                        x REAL NOT NULL,
                        y REAL NOT NULL,
                        z REAL NOT NULL,
                        evidence TEXT NOT NULL DEFAULT '',
                        created_at INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        handled_by TEXT,
                        handled_at INTEGER,
                        note TEXT,
                        discord_message_id INTEGER
                    )""");
            statement.execute("CREATE INDEX IF NOT EXISTS reports_status ON reports (status)");
        }
    }

    @Override
    public synchronized Report insert(NewReport report) throws SQLException
    {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO reports (reporter_id, reporter_name, target_id, target_name, reason, world, x, y, z, "
                        + "evidence, created_at, status) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)"))
        {
            statement.setString(1, report.reporterId().toString());
            statement.setString(2, report.reporterName());
            statement.setString(3, report.targetId().toString());
            statement.setString(4, report.targetName());
            statement.setString(5, report.reason());
            statement.setString(6, report.world());
            statement.setDouble(7, report.x());
            statement.setDouble(8, report.y());
            statement.setDouble(9, report.z());
            statement.setString(10, report.evidence());
            statement.setLong(11, System.currentTimeMillis());
            statement.setString(12, ReportStatus.OPEN.name());
            statement.executeUpdate();
        }

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT last_insert_rowid()"))
        {
            result.next();
            return findLocked(result.getInt(1)).orElseThrow(() -> new SQLException("Inserted report is missing"));
        }
    }

    @Override
    public synchronized Optional<Report> find(int id) throws SQLException
    {
        return findLocked(id);
    }

    private Optional<Report> findLocked(int id) throws SQLException
    {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT " + COLUMNS + " FROM reports WHERE id = ?"))
        {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery())
            {
                return result.next() ? Optional.of(read(result)) : Optional.empty();
            }
        }
    }

    @Override
    public synchronized List<Report> listActive(int limit) throws SQLException
    {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT " + COLUMNS + " FROM reports WHERE status IN " + ACTIVE + " ORDER BY id ASC LIMIT ?"))
        {
            statement.setInt(1, limit);
            try (ResultSet result = statement.executeQuery())
            {
                List<Report> reports = new ArrayList<>();
                while (result.next())
                    reports.add(read(result));
                return reports;
            }
        }
    }

    @Override
    public synchronized int countActive() throws SQLException
    {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM reports WHERE status IN " + ACTIVE))
        {
            return result.next() ? result.getInt(1) : 0;
        }
    }

    @Override
    public synchronized boolean hasActive(UUID reporterId, UUID targetId) throws SQLException
    {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM reports WHERE reporter_id = ? AND target_id = ? AND status IN " + ACTIVE + " LIMIT 1"))
        {
            statement.setString(1, reporterId.toString());
            statement.setString(2, targetId.toString());
            try (ResultSet result = statement.executeQuery())
            {
                return result.next();
            }
        }
    }

    @Override
    public synchronized Outcome transition(int id, Set<ReportStatus> allowedFrom, ReportStatus status, String handler,
                                           @Nullable String note) throws SQLException
    {
        final Optional<Report> current = findLocked(id);
        if (current.isEmpty())
            return new Outcome(Outcome.Result.NOT_FOUND, null);
        if (!allowedFrom.contains(current.get().status()))
            return new Outcome(Outcome.Result.ALREADY_HANDLED, current.get());

        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE reports SET status = ?, handled_by = ?, handled_at = ?, note = COALESCE(?, note) WHERE id = ?"))
        {
            statement.setString(1, status.name());
            statement.setString(2, handler);
            statement.setLong(3, System.currentTimeMillis());
            statement.setString(4, note);
            statement.setInt(5, id);
            statement.executeUpdate();
        }
        return new Outcome(Outcome.Result.OK, findLocked(id).orElse(null));
    }

    @Override
    public synchronized void setDiscordMessage(int id, long messageId) throws SQLException
    {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE reports SET discord_message_id = ? WHERE id = ?"))
        {
            statement.setLong(1, messageId);
            statement.setInt(2, id);
            statement.executeUpdate();
        }
    }

    @Override
    public synchronized void close()
    {
        try
        {
            connection.close();
        }
        catch (SQLException ignored)
        {
            // shutting down anyway
        }
    }

    private static Report read(ResultSet result) throws SQLException
    {
        final long handledAt = result.getLong("handled_at");
        final boolean hasHandledAt = !result.wasNull();
        final long messageId = result.getLong("discord_message_id");
        final boolean hasMessage = !result.wasNull();

        return new Report(
                result.getInt("id"),
                UUID.fromString(result.getString("reporter_id")),
                result.getString("reporter_name"),
                UUID.fromString(result.getString("target_id")),
                result.getString("target_name"),
                result.getString("reason"),
                result.getString("world"),
                result.getDouble("x"),
                result.getDouble("y"),
                result.getDouble("z"),
                result.getString("evidence"),
                Instant.ofEpochMilli(result.getLong("created_at")),
                ReportStatus.valueOf(result.getString("status")),
                result.getString("handled_by"),
                hasHandledAt ? Instant.ofEpochMilli(handledAt) : null,
                result.getString("note"),
                hasMessage ? messageId : null);
    }
}
