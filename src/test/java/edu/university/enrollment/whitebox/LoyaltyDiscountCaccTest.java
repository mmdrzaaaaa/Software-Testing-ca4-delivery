package edu.university.enrollment.whitebox;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

/**
 * CACC for the loyalty predicate in calculatePayableAmount (TARGET: CACC):
 * P = a && b && (c || d), a = completedCourses > 0, b = placement passed, c = age <= 30,
 * d = participant instanceof ScholarshipParticipant. With basePrice 1000 the amount is
 * 1000 - 10 * (maximum discount + (P ? 10 : 0)), so every assertion also fixes the value of P.
 */
class LoyaltyDiscountCaccTest {

    private final CourseEnrollment course = new CourseEnrollment(5, 1000, false);

    private long amount(Participant p) {
        return course.calculatePayableAmount(p);
    }

    private static Participant row1_TTTF() { return new Participant("r1", 30, 1, false, true); }
    private static Participant row2_FTTF() { return new Participant("r2", 30, 0, false, true); }
    private static Participant row3_TFTF() { return new Participant("r3", 30, 1, false, false); }
    private static Participant row4_TTFF() { return new Participant("r4", 31, 1, false, true); }
    private static Participant row5_TTFT() { return new ScholarshipParticipant("r5", 31, 1, false, true, 0, false); }

    @Test
    void majorClauseA_completedCourses_rows1and2() {
        assertEquals(1000 - 10 * (15 + 10), amount(row1_TTTF()));
        assertEquals(1000 - 10 * 5, amount(row2_FTTF()));
    }

    @Test
    void majorClauseB_placementPassed_rows1and3() {
        assertEquals(1000 - 10 * (15 + 10), amount(row1_TTTF()));
        assertEquals(1000 - 10 * 15, amount(row3_TFTF()));
    }

    @Test
    void majorClauseC_ageAtMostThirty_rows1and4() {
        assertEquals(1000 - 10 * (15 + 10), amount(row1_TTTF()));
        assertEquals(1000 - 10 * 15, amount(row4_TTFF()));
    }

    @Test
    void majorClauseD_scholarshipType_rows5and4() {
        assertEquals(1000 - 10 * (15 + 10), amount(row5_TTFT()));
        assertEquals(1000 - 10 * 15, amount(row4_TTFF()));
    }
}
