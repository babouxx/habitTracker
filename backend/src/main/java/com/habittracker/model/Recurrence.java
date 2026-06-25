package com.habittracker.model;

import jakarta.persistence.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;

@Embeddable
public class Recurrence {

    @Enumerated(EnumType.STRING)
    private RecurrenceType type = RecurrenceType.NONE;

    private String daysOfWeek;
    private Integer dayOfMonth;
    private Integer weekOfMonth;

    @Enumerated(EnumType.STRING)
    private DayOfWeek weekDay;

    public RecurrenceType getType() {
        return type;
    }

    public void setType(RecurrenceType type) {
        this.type = type;
    }

    public String getDaysOfWeek() {
        return daysOfWeek;
    }

    public void setDaysOfWeek(String daysOfWeek) {
        this.daysOfWeek = daysOfWeek;
    }

    public Integer getDayOfMonth() {
        return dayOfMonth;
    }

    public void setDayOfMonth(Integer dayOfMonth) {
        this.dayOfMonth = dayOfMonth;
    }

    public Integer getWeekOfMonth() {
        return weekOfMonth;
    }

    public void setWeekOfMonth(Integer weekOfMonth) {
        this.weekOfMonth = weekOfMonth;
    }

    public DayOfWeek getWeekDay() {
        return weekDay;
    }

    public void setWeekDay(DayOfWeek weekDay) {
        this.weekDay = weekDay;
    }

    public boolean occursOn(LocalDate date) {
        if (type == null || type == RecurrenceType.NONE) {
            return false;
        }
        switch (type) {
            case DAILY:
                return true;
            case BUSINESS_DAYS:
                return date.getDayOfWeek().getValue() >= DayOfWeek.MONDAY.getValue()
                        && date.getDayOfWeek().getValue() <= DayOfWeek.FRIDAY.getValue();
            case WEEKLY:
                if (daysOfWeek == null || daysOfWeek.isBlank()) {
                    return false;
                }
                return Arrays.stream(daysOfWeek.split(","))
                        .map(String::trim)
                        .map(String::toUpperCase)
                        .map(DayOfWeek::valueOf)
                        .anyMatch(day -> day == date.getDayOfWeek());
            case MONTHLY_FIXED:
                return dayOfMonth != null && date.getDayOfMonth() == dayOfMonth;
            case MONTHLY_WEEKDAY:
                if (weekOfMonth == null || weekDay == null) {
                    return false;
                }
                int occurrence = (date.getDayOfMonth() - 1) / 7 + 1;
                return occurrence == weekOfMonth && date.getDayOfWeek() == weekDay;
            default:
                return false;
        }
    }
}
