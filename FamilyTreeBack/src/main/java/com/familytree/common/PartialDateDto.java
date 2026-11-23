package com.familytree.common;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record PartialDateDto(
        @Min(1) @Max(9999) Integer year,
        @Min(1) @Max(12) Integer month,
        @Min(1) @Max(31) Integer day,
        boolean approximate) {

    public static PartialDateDto from(PartialDate d) {
        return d == null || d.isEmpty() ? null
                : new PartialDateDto(d.getYear(), d.getMonth(), d.getDay(), d.isApproximate());
    }

    public static PartialDate toEntity(PartialDateDto d) {
        if (d == null || (d.year == null && d.month == null && d.day == null)) {
            return PartialDate.empty();
        }
        return new PartialDate(d.year, d.month, d.day, d.approximate);
    }
}
