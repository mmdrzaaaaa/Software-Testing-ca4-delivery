package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ScholarshipParticipant")
class ScholarshipParticipantTest {

    @Test
    @DisplayName("is a Participant and exposes scholarship fields")
    void exposesInheritedAndOwnFields() {
        ScholarshipParticipant s = new ScholarshipParticipant(" s1 ", 22, 1, false, true, 40, true);

        assertInstanceOf(Participant.class, s);
        assertEquals("s1", s.getId());
        assertEquals(22, s.getAge());
        assertEquals(1, s.getCompletedCourses());
        assertFalse(s.isBlacklisted());
        assertTrue(s.hasPassedPlacementTest());
        assertEquals(40, s.getScholarshipPercent());
        assertTrue(s.hasPrerequisiteWaiver());
    }

    @Test
    @DisplayName("null id is still rejected by the superclass")
    void nullIdThrows() {
        assertThrows(NullPointerException.class,
                () -> new ScholarshipParticipant(null, 20, 0, false, false, 10, false));
    }

    @ParameterizedTest(name = "completed={0}, scholarship={1}% -> max discount {2}%")
    @CsvSource({
            "0, 0,   5",
            "0, 4,   5",
            "0, 5,   5",
            "0, 6,   6",
            "1, 14,  15",
            "1, 15,  15",
            "1, 16,  16",
            "0, 100, 100",
            "0, -10, 5",
            "0, 150, 150"
    })
    void maximumDiscountIsMaxOfRegularAndScholarship(int completed, int scholarshipPercent, int expected) {
        ScholarshipParticipant s = new ScholarshipParticipant("s", 20, completed, false, false,
                scholarshipPercent, false);
        assertEquals(expected, s.getMaximumDiscountPercent());
    }

    @ParameterizedTest(name = "advanced={0}, placement={1}, waiver={2} -> {3}")
    @CsvSource({
            "false, false, false, true",
            "false, false, true,  true",
            "true,  false, false, false",
            "true,  true,  false, true",
            "true,  false, true,  true",
            "true,  true,  true,  true"
    })
    void prerequisiteIsSatisfiedByPlacementOrWaiver(boolean advanced, boolean placement,
                                                    boolean waiver, boolean expected) {
        ScholarshipParticipant s = new ScholarshipParticipant("s", 20, 0, false, placement, 0, waiver);
        assertEquals(expected, s.satisfiesCoursePrerequisite(advanced));
    }

    @Test
    @DisplayName("overrides are dispatched through a Participant reference")
    void polymorphicDispatch() {
        Participant p = new ScholarshipParticipant("s", 20, 0, false, false, 60, true);
        assertEquals(60, p.getMaximumDiscountPercent());
        assertTrue(p.satisfiesCoursePrerequisite(true));
    }
}
