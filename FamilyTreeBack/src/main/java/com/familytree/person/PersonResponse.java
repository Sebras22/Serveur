package com.familytree.person;

import com.familytree.common.PartialDateDto;

import jakarta.validation.constraints.*;
import java.time.Instant;

public record PersonResponse(
        Long id,
        Long treeId,
        String firstName,
        String middleNames,
        String lastName,
        String birthName,
        String nickname,
        Sex sex,
        PartialDateDto birth,
        String birthPlace,
        PartialDateDto death,
        String deathPlace,
        boolean deceased,
        boolean living,
        BirthKind birthKind,
        String twinGroup,
        String occupation,
        String biography,
        String source,
        Reliability sourceReliability,
        boolean floating,
        Instant deletedAt) {

    public static PersonResponse from(Person p, boolean living, boolean floating) {
        return new PersonResponse(p.getId(), p.getTreeId(), p.getFirstName(), p.getMiddleNames(),
                p.getLastName(), p.getBirthName(), p.getNickname(), p.getSex(),
                PartialDateDto.from(p.getBirth()), p.getBirthPlace(),
                PartialDateDto.from(p.getDeath()), p.getDeathPlace(), p.isDeceased(), living,
                p.getBirthKind(), p.getTwinGroup(), p.getOccupation(), p.getBiography(), p.getSource(),
                p.getSourceReliability(), floating, p.getDeletedAt());
    }

    public static PersonResponse masked(Person p, boolean floating) {
        Integer year = p.getBirth().getYear();
        return new PersonResponse(p.getId(), p.getTreeId(), p.getFirstName(), null, p.getLastName(), null,
                null, Sex.UNKNOWN, year == null ? null : new PartialDateDto(year, null, null, false), null,
                null, null, false, true, BirthKind.LIVE, null, null, null, null, null, floating,
                null);
    }
}
