package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("CourseEnrollment.calculatePayableAmount")
class PricingTest {

    private final CourseEnrollment course = new CourseEnrollment(10, 1000, false);

    private long price(Participant p) {
        return course.calculatePayableAmount(p);
    }

    @Test
    void nullParticipantThrows() {
        NullPointerException ex = assertThrows(NullPointerException.class,
                () -> course.calculatePayableAmount(null));
        assertEquals("participant", ex.getMessage());
    }

    @ParameterizedTest(name = "regular age={0}, completed={1}, placement={2} -> {3}")
    @CsvSource({
            "25,  0, false, 950",   // 5%
            "25,  0, true,  950",   // completed=0 -> no loyalty
            "30,  1, true,  750",   // 15% + 10% loyalty, age at upper bound
            "16,  1, true,  750",
            "31,  1, true,  850",   // age just above loyalty bound
            "25,  1, false, 850",   // no placement -> no loyalty
            "100, 7, true,  850",
            "30, -1, true,  950"    // invalid history still priced at 5% when called directly
    })
    void regularParticipantPricing(int age, int completed, boolean placement, long expected) {
        assertEquals(expected, price(new Participant("r", age, completed, false, placement)));
    }

    @ParameterizedTest(name = "scholarship age={0}, completed={1}, placement={2}, pct={3} -> {4}")
    @CsvSource({
            "31, 1, true,  0,   750",  // instanceof clause grants loyalty even with age > 30
            "31, 1, false, 0,   850",
            "40, 0, false, 20,  800",
            "40, 0, true,  20,  800",
            "40, 2, true,  50,  400",  // 50 + 10
            "25, 3, true,  85,  50",   // 85 + 10 = 95
            "25, 3, true,  90,  0",    // 90 + 10 = 100
            "25, 3, true,  95,  0",    // capped at 100
            "25, 0, false, 100, 0",
            "25, 0, false, 4,   950",  // below regular 5% -> 5% wins
            "25, 0, false, 5,   950",
            "25, 0, false, 6,   940",
            "25, 1, false, 15,  850",
            "25, 1, false, 16,  840",
            "25, 0, false, -10, 950",  // out-of-range values only reachable via direct call
            "25, 0, false, 150, 0"
    })
    void scholarshipParticipantPricing(int age, int completed, boolean placement, int pct, long expected) {
        assertEquals(expected, price(new ScholarshipParticipant("s", age, completed, false, placement, pct, false)));
    }

    @ParameterizedTest(name = "basePrice={0} at 5% -> {1} (integer division truncates the discount)")
    @CsvSource({
            "0,    0",
            "1,    1",
            "19,   19",
            "20,   19",
            "999,  950",
            "1000, 950",
            "1001, 951"
    })
    void discountIsTruncatedByIntegerDivision(long basePrice, long expected) {
        CourseEnrollment c = new CourseEnrollment(1, basePrice, false);
        assertEquals(expected, c.calculatePayableAmount(new Participant("r", 25, 0, false, false)));
    }

    @Test
    @DisplayName("course difficulty does not influence the price")
    void advancedFlagDoesNotAffectPrice() {
        CourseEnrollment advanced = new CourseEnrollment(1, 1000, true);
        Participant p = new Participant("r", 30, 1, false, true);
        assertEquals(price(p), advanced.calculatePayableAmount(p));
    }

    @Test
    @DisplayName("amount computed at registration is stored on the record")
    void registrationStoresComputedAmount() {
        ScholarshipParticipant s = new ScholarshipParticipant("s", 40, 2, false, true, 50, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(s, 0));
        assertEquals(400L, course.getPayableAmount("s"));
    }

    // ------------------------------------------------------------------
    // CACC for: completed>0 (a) && placement (b) && (age<=30 (c) || scholarship (d))
    // Each pair keeps the minor clauses fixed so that only the major clause flips the predicate,
    // and the base discount is identical on both sides so the 10-point difference isolates it.
    // ------------------------------------------------------------------

    @Test
    @DisplayName("CACC a: completedCourses>0 determines the predicate (b=T, c=T, d=T)")
    void caccCompletedCourses() {
        // scholarship 15% keeps the base discount at 15 for completed 0 and completed 1
        assertEquals(750L, price(new ScholarshipParticipant("a", 30, 1, false, true, 15, false)));
        assertEquals(850L, price(new ScholarshipParticipant("a", 30, 0, false, true, 15, false)));
    }

    @Test
    @DisplayName("CACC b: placementTestPassed determines the predicate (a=T, c=T, d=F)")
    void caccPlacement() {
        assertEquals(750L, price(new Participant("b", 30, 1, false, true)));
        assertEquals(850L, price(new Participant("b", 30, 1, false, false)));
    }

    @Test
    @DisplayName("CACC c: age<=30 determines the predicate (a=T, b=T, d=F)")
    void caccAge() {
        assertEquals(750L, price(new Participant("c", 30, 1, false, true)));
        assertEquals(850L, price(new Participant("c", 31, 1, false, true)));
    }

    @Test
    @DisplayName("CACC d: instanceof ScholarshipParticipant determines the predicate (a=T, b=T, c=F)")
    void caccScholarshipType() {
        assertEquals(750L, price(new ScholarshipParticipant("d", 31, 1, false, true, 0, false)));
        assertEquals(850L, price(new Participant("d", 31, 1, false, true)));
    }
}
