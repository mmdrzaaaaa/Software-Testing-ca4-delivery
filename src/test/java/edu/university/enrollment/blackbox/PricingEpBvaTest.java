package edu.university.enrollment.blackbox;

import static edu.university.enrollment.blackbox.Fixtures.regular;
import static edu.university.enrollment.blackbox.Fixtures.scholar;
import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.Participant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingEpBvaTest {

    private final CourseEnrollment course = new CourseEnrollment(5, 1000, false);

    @ParameterizedTest(name = "regular completed={0} -> max discount {1}%")
    @CsvSource({"-1, 5", "0, 5", "1, 15", "2, 15"})
    void regularMaximumDiscountSwitchesAtOneCompletedCourse(int completed, int expected) {
        assertEquals(expected, regular("r", 40, completed, false, false).getMaximumDiscountPercent());
    }

    @ParameterizedTest(name = "scholarship completed={0} percent={1} -> max discount {2}%")
    @CsvSource({"0, 4, 5", "0, 5, 5", "0, 6, 6", "1, 14, 15", "1, 15, 15", "1, 16, 16", "1, 100, 100"})
    void scholarshipMaximumDiscountIsTheLargerOfRegularAndScholarship(int completed, int percent, int expected) {
        assertEquals(expected, scholar("s", 40, completed, false, percent, false).getMaximumDiscountPercent());
    }

    @ParameterizedTest(name = "regular age={0} completed={1} placement={2} -> {3}")
    @CsvSource({
            "25, 0, true,  950",
            "25, 1, false, 850",
            "29, 1, true,  750",
            "30, 1, true,  750",
            "31, 1, true,  850",
            "16, 1, true,  750",
            "100, 1, true, 850"
    })
    void loyaltyBonusForRegularParticipantsEndsAfterAgeThirty(int age, int completed, boolean placement,
                                                             long expected) {
        assertEquals(expected, course.calculatePayableAmount(regular("r", age, completed, false, placement)));
    }

    @ParameterizedTest(name = "scholarship age={0} -> {1} (age boundary does not apply to the subclass)")
    @CsvSource({"30, 750", "31, 750", "100, 750"})
    void loyaltyAgeBoundaryDisappearsForScholarshipParticipants(int age, long expected) {
        assertEquals(expected, course.calculatePayableAmount(scholar("s", age, 1, true, 0, false)));
    }

    @ParameterizedTest(name = "scholarship {0}% with loyalty -> {1}")
    @CsvSource({"14, 750", "15, 750", "16, 740", "89, 10", "90, 0", "91, 0", "100, 0"})
    void loyaltyBonusIsAddedOnTopOfTheScholarshipAndCappedAtHundred(int percent, long expected) {
        assertEquals(expected, course.calculatePayableAmount(scholar("s", 40, 1, true, percent, false)));
    }

    @ParameterizedTest(name = "scholarship {0}% without loyalty -> {1}")
    @CsvSource({"0, 950", "4, 950", "5, 950", "6, 940", "99, 10", "100, 0"})
    void scholarshipWithoutLoyaltyUsesTheLargerDiscount(int percent, long expected) {
        assertEquals(expected, course.calculatePayableAmount(scholar("s", 40, 0, true, percent, false)));
    }

    @ParameterizedTest(name = "unvalidated scholarship {0}% priced directly -> {1}")
    @CsvSource({"-1, 950", "101, 0", "1000, 0"})
    void directPricingClampsOutOfRangeScholarships(int percent, long expected) {
        assertEquals(expected, course.calculatePayableAmount(scholar("s", 40, 0, false, percent, false)));
    }

    @ParameterizedTest(name = "basePrice={0} with {1}% -> {2} (discount rounded down)")
    @CsvSource({"19, 5, 19", "20, 5, 19", "21, 5, 20", "999, 15, 850", "1001, 25, 751"})
    void discountAmountIsTruncatedSoTheParticipantPaysTheRemainder(long basePrice, int percent, long expected) {
        CourseEnrollment priced = new CourseEnrollment(1, basePrice, false);
        Participant p = percent == 5 ? regular("r", 40, 0, false, false)
                : percent == 15 ? regular("r", 40, 1, false, false)
                : regular("r", 25, 1, false, true);
        assertEquals(expected, priced.calculatePayableAmount(p));
    }

    @ParameterizedTest(name = "amount stored at registration for scholarship {0}%")
    @CsvSource({"0, 750", "50, 400"})
    void registrationStoresTheComputedAmount(int percent, long expected) {
        course.register(scholar("s", 40, 1, true, percent, false), 3);
        assertEquals(expected, course.getPayableAmount("s"));
        assertEquals("PAYMENT_REQUIRED:s:" + expected + ":3", course.getAuditLog().get(0));
    }
}
