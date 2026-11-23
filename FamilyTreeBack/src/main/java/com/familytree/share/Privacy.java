package com.familytree.share;

import com.familytree.person.BirthKind;
import com.familytree.person.Person;

import java.time.Year;

public final class Privacy {

    private static final int MAX_AGE = 110;

    private Privacy() {}

    public static boolean isLiving(Person p) {
        if (p.isDeceased() || !p.getDeath().isEmpty() || p.getBirthKind() != BirthKind.LIVE) {
            return false;
        }
        Integer year = p.getBirth().getYear();
        return year == null || year >= Year.now().getValue() - MAX_AGE;
    }
}
