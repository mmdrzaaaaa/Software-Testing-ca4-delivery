package edu.university.enrollment.blackbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.university.enrollment.CourseEnrollment;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CourseConstructionEpBvaTest {

    @ParameterizedTest(name = "capacity {0} is rejected")
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0})
    void capacityBelowOneIsInvalid(int capacity) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new CourseEnrollment(capacity, 1000, false));
        assertEquals("capacity must be positive", e.getMessage());
    }

    @ParameterizedTest(name = "capacity {0} is accepted")
    @ValueSource(ints = {1, 2, 500})
    void capacityFromOneIsValid(int capacity) {
        assertEquals(capacity, new CourseEnrollment(capacity, 1000, false).getCapacity());
    }

    @ParameterizedTest(name = "basePrice {0} is rejected")
    @ValueSource(longs = {Long.MIN_VALUE, -1})
    void negativeBasePriceIsInvalid(long basePrice) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new CourseEnrollment(1, basePrice, false));
        assertEquals("basePrice cannot be negative", e.getMessage());
    }

    @ParameterizedTest(name = "basePrice {0} is accepted, 5% discount leaves {1}")
    @CsvSource({"0, 0", "1, 1", "100, 95"})
    void nonNegativeBasePriceIsValid(long basePrice, long expectedAmount) {
        CourseEnrollment course = new CourseEnrollment(1, basePrice, false);
        assertEquals(expectedAmount, course.calculatePayableAmount(Fixtures.regular("p")));
    }
}
