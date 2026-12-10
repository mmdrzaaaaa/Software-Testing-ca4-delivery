package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.Participant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Participant")
class ParticipantTest {

    @Test
    @DisplayName("constructor stores every field and trims the id")
    void constructorStoresFieldsAndTrimsId() {
        Participant p = new Participant("  p-1 \t", 25, 3, true, false);

        assertEquals("p-1", p.getId());
        assertEquals(25, p.getAge());
        assertEquals(3, p.getCompletedCourses());
        assertTrue(p.isBlacklisted());
        assertFalse(p.hasPassedPlacementTest());
    }

    @ParameterizedTest(name = "raw id \"{0}\" is trimmed to the empty string")
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    void whitespaceOnlyIdIsTrimmedToEmpty(String rawId) {
        assertEquals("", new Participant(rawId, 20, 0, false, false).getId());
    }

    @Test
    @DisplayName("null id is rejected with an NPE naming the field")
    void nullIdThrowsNullPointerException() {
        NullPointerException ex = assertThrows(NullPointerException.class,
                () -> new Participant(null, 20, 0, false, false));
        assertEquals("id", ex.getMessage());
    }

    @Test
    @DisplayName("constructor itself does not validate numeric fields")
    void constructorDoesNotValidateNumericFields() {
        Participant p = new Participant("x", -5, -1, false, false);
        assertEquals(-5, p.getAge());
        assertEquals(-1, p.getCompletedCourses());
    }

    @ParameterizedTest(name = "completedCourses={0} -> max discount {1}%")
    @CsvSource({
            "-2147483648, 5",
            "-1, 5",
            "0, 5",
            "1, 15",
            "2, 15",
            "2147483647, 15"
    })
    void maximumDiscountDependsOnCompletedCourses(int completedCourses, int expectedPercent) {
        Participant p = new Participant("p", 20, completedCourses, false, false);
        assertEquals(expectedPercent, p.getMaximumDiscountPercent());
    }

    @ParameterizedTest(name = "advanced={0}, placementPassed={1} -> prerequisite satisfied={2}")
    @CsvSource({
            "false, false, true",
            "false, true,  true",
            "true,  false, false",
            "true,  true,  true"
    })
    void prerequisiteTruthTable(boolean advancedCourse, boolean placementPassed, boolean expected) {
        Participant p = new Participant("p", 20, 0, false, placementPassed);
        assertEquals(expected, p.satisfiesCoursePrerequisite(advancedCourse));
    }
}
