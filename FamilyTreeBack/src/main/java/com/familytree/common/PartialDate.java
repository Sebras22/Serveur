package com.familytree.common;

import jakarta.persistence.Embeddable;

@Embeddable
public class PartialDate {

    private Integer year;
    private Integer month;
    private Integer day;
    private boolean approximate;

    protected PartialDate() {}

    public PartialDate(Integer year, Integer month, Integer day, boolean approximate) {
        this.year = year;
        this.month = month;
        this.day = day;
        this.approximate = approximate;
    }

    public static PartialDate empty() {
        return new PartialDate();
    }

    public Integer getYear() { return year; }
    public Integer getMonth() { return month; }
    public Integer getDay() { return day; }
    public boolean isApproximate() { return approximate; }
    public boolean isEmpty() { return year == null && month == null && day == null; }
}
