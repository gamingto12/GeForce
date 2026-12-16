package me.gamingto12.geforce.model;

import org.jetbrains.annotations.Nullable;

/**
 * The result of trying to claim, close or dismiss a report.
 *
 * @param report the report as it is now ({@code null} only when it does not exist)
 */
public record Outcome(Result result, @Nullable Report report)
{
    public enum Result
    {
        OK,
        NOT_FOUND,
        ALREADY_HANDLED
    }

    public boolean ok()
    {
        return result == Result.OK;
    }
}
