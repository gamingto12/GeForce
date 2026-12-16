package me.gamingto12.geforce.model;

/** Where a report is in its life. {@link #isActive()} statuses are the ones staff still have to deal with. */
public enum ReportStatus
{
    OPEN("red"),
    CLAIMED("yellow"),
    CLOSED("green"),
    DISMISSED("gray");

    private final String color;

    ReportStatus(String color)
    {
        this.color = color;
    }

    public boolean isActive()
    {
        return this == OPEN || this == CLAIMED;
    }

    public String color()
    {
        return color;
    }
}
