package com.familytree.share;

import com.familytree.common.PartialDate;
import com.familytree.person.BirthKind;
import com.familytree.person.Person;
import org.junit.jupiter.api.Test;

import java.time.Year;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrivacyTest {

    private Person person(Integer birthYear) {
        Person p = new Person();
        p.setBirthKind(BirthKind.LIVE);
        p.setBirth(birthYear == null ? PartialDate.empty() : new PartialDate(birthYear, null, null, false));
        return p;
    }

    @Test
    void recentBirthWithoutDeathIsLiving() {
        assertTrue(Privacy.isLiving(person(Year.now().getValue() - 30)));
    }

    @Test
    void unknownBirthWithoutDeathIsLiving() {
        assertTrue(Privacy.isLiving(person(null)));
    }

    @Test
    void veryOldBirthIsNotLiving() {
        assertFalse(Privacy.isLiving(person(Year.now().getValue() - 111)));
    }

    @Test
    void deceasedFlagMeansNotLiving() {
        Person p = person(Year.now().getValue() - 30);
        p.setDeceased(true);
        assertFalse(Privacy.isLiving(p));
    }

    @Test
    void deathDateMeansNotLiving() {
        Person p = person(Year.now().getValue() - 30);
        p.setDeath(new PartialDate(Year.now().getValue() - 2, null, null, false));
        assertFalse(Privacy.isLiving(p));
    }

    @Test
    void stillbornIsNotLiving() {
        Person p = person(Year.now().getValue() - 1);
        p.setBirthKind(BirthKind.STILLBORN);
        assertFalse(Privacy.isLiving(p));
    }
}
