package me.gamingto12.geforce.listener;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** The last few chat lines of each online player, so a report can include what the reported player just said. */
public final class ChatBuffer
{
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Map<UUID, Deque<String>> lines = new ConcurrentHashMap<>();

    public void add(UUID player, String message, int limit)
    {
        if (limit <= 0)
            return;

        final Deque<String> deque = lines.computeIfAbsent(player, id -> new ArrayDeque<>());
        synchronized (deque)
        {
            deque.addLast("[" + LocalTime.now().format(TIME) + "] " + message);
            while (deque.size() > limit)
                deque.removeFirst();
        }
    }

    public String snapshot(UUID player)
    {
        final Deque<String> deque = lines.get(player);
        if (deque == null)
            return "";
        synchronized (deque)
        {
            return String.join("\n", deque);
        }
    }

    public void clear(UUID player)
    {
        lines.remove(player);
    }
}
