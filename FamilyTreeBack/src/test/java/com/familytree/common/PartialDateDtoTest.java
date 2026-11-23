package com.familytree.common;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartialDateDtoTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void emptyDateMapsToNull() {
        assertNull(PartialDateDto.from(PartialDate.empty()));
        assertNull(PartialDateDto.from(null));
    }

    @Test
    void emptyDtoMapsToEmptyEntity() {
        assertTrue(PartialDateDto.toEntity(null).isEmpty());
        assertTrue(PartialDateDto.toEntity(new PartialDateDto(null, null, null, true)).isEmpty());
    }

    @Test
    void yearOnlyIsKept() {
        PartialDate date = PartialDateDto.toEntity(new PartialDateDto(1850, null, null, true));
        assertFalse(date.isEmpty());
        assertEquals(1850, date.getYear());
        assertTrue(date.isApproximate());
        assertEquals(new PartialDateDto(1850, null, null, true), PartialDateDto.from(date));
    }

    @Test
    void rejectsOutOfRangeFields() {
        assertEquals(0, validator.validate(new PartialDateDto(1850, 12, 31, false)).size());
        assertEquals(1, validator.validate(new PartialDateDto(1850, 13, 1, false)).size());
        assertEquals(1, validator.validate(new PartialDateDto(1850, 1, 32, false)).size());
        assertEquals(1, validator.validate(new PartialDateDto(0, 1, 1, false)).size());
    }
}
