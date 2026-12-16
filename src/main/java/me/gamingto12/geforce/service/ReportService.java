package me.gamingto12.geforce.service;

import java.sql.SQLException;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import me.gamingto12.geforce.model.NewReport;
import me.gamingto12.geforce.model.Outcome;
import me.gamingto12.geforce.model.Report;
import me.gamingto12.geforce.model.ReportStatus;
import me.gamingto12.geforce.storage.ReportStore;

/**
 * The one place that changes reports. Database work runs on its own thread, and every returned future completes on
 * the server thread, so callers can use Bukkit in {@code thenAccept(...)} without hopping threads themselves.
 */
public final class ReportService
{
    private static final Set<ReportStatus> CLAIMABLE = EnumSet.of(ReportStatus.OPEN);
    private static final Set<ReportStatus> RESOLVABLE = EnumSet.of(ReportStatus.OPEN, ReportStatus.CLAIMED);

    @FunctionalInterface
    private interface SqlSupplier<T>
    {
        T get() throws SQLException;
    }

    private final Plugin plugin;
    private final ReportStore store;
    private final ExecutorService database = Executors.newSingleThreadExecutor(task ->
    {
        Thread thread = new Thread(task, "GeForce-Database");
        thread.setDaemon(true);
        return thread;
    });
    private final Executor mainThread;
    private final List<ReportListener> listeners = new CopyOnWriteArrayList<>();

    public ReportService(Plugin plugin, ReportStore store)
    {
        this.plugin = plugin;
        this.store = store;
        this.mainThread = task ->
        {
            if (Bukkit.isPrimaryThread())
                task.run();
            else if (plugin.isEnabled())
                Bukkit.getScheduler().runTask(plugin, task);
        };
    }

    public void addListener(ReportListener listener)
    {
        listeners.add(listener);
    }

    public void removeListener(ReportListener listener)
    {
        listeners.remove(listener);
    }

    public CompletableFuture<Report> create(NewReport report)
    {
        return db(() -> store.insert(report)).thenApplyAsync(stored ->
        {
            fire(listener -> listener.onCreated(stored));
            return stored;
        }, mainThread);
    }

    public CompletableFuture<Optional<Report>> find(int id)
    {
        return db(() -> store.find(id));
    }

    public CompletableFuture<List<Report>> listActive(int limit)
    {
        return db(() -> store.listActive(limit));
    }

    public CompletableFuture<Integer> countActive()
    {
        return db(store::countActive);
    }

    public CompletableFuture<Boolean> hasActive(UUID reporterId, UUID targetId)
    {
        return db(() -> store.hasActive(reporterId, targetId));
    }

    /** Only an open report can be claimed. */
    public CompletableFuture<Outcome> claim(int id, String staff)
    {
        return change(id, CLAIMABLE, ReportStatus.CLAIMED, staff, null);
    }

    public CompletableFuture<Outcome> close(int id, String staff, @Nullable String note)
    {
        return change(id, RESOLVABLE, ReportStatus.CLOSED, staff, note);
    }

    public CompletableFuture<Outcome> dismiss(int id, String staff, @Nullable String note)
    {
        return change(id, RESOLVABLE, ReportStatus.DISMISSED, staff, note);
    }

    public void setDiscordMessage(int id, long messageId)
    {
        db(() ->
        {
            store.setDiscordMessage(id, messageId);
            return null;
        });
    }

    public void shutdown()
    {
        database.shutdown();
        try
        {
            if (!database.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS))
                database.shutdownNow();
        }
        catch (InterruptedException error)
        {
            database.shutdownNow();
            Thread.currentThread().interrupt();
        }
        store.close();
    }

    private CompletableFuture<Outcome> change(int id, Set<ReportStatus> allowedFrom, ReportStatus status, String staff,
                                              @Nullable String note)
    {
        return db(() -> store.transition(id, allowedFrom, status, staff, note)).thenApplyAsync(outcome ->
        {
            if (outcome.ok() && outcome.report() != null)
                fire(listener -> listener.onUpdated(outcome.report()));
            return outcome;
        }, mainThread);
    }

    private <T> CompletableFuture<T> db(SqlSupplier<T> work)
    {
        final CompletableFuture<T> result = new CompletableFuture<>();
        try
        {
            database.execute(() ->
            {
                try
                {
                    T value = work.get();
                    mainThread.execute(() -> result.complete(value));
                }
                catch (Throwable error)
                {
                    mainThread.execute(() -> result.completeExceptionally(error));
                }
            });
        }
        catch (RuntimeException error) // rejected: shutting down
        {
            result.completeExceptionally(error);
        }
        return result;
    }

    private void fire(Consumer<ReportListener> call)
    {
        for (ReportListener listener : listeners)
        {
            try
            {
                call.accept(listener);
            }
            catch (Throwable error)
            {
                plugin.getSLF4JLogger().error("A report listener failed", error);
            }
        }
    }
}
