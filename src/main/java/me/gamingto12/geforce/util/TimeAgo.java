package me.gamingto12.geforce.util;

import java.time.Duration;
import java.time.Instant;

public final class TimeAgo
{
    /** "45s", "12m", "3h" or "2d". */
    public static String since(Instant time)
    {
        long seconds = Math.max(0, Duration.between(time, Instant.now()).getSeconds());
        if (seconds < 60)
            return seconds + "s";
        if (seconds < 3600)
            return seconds / 60 + "m";
        if (seconds < 86400)
            return seconds / 3600 + "h";
        return seconds / 86400 + "d";
    }
}
