package edu.university.enrollment.whitebox;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

/**
 * Minimal test paths for Edge-Pair coverage of CourseEnrollment.validateParticipant (TARGET: CFG).
 * Node numbers follow the hand-drawn CFG in the report; node 10 is the virtual call on line 83,
 * node 11 its Participant target and node 12 its ScholarshipParticipant target.
 */
class ValidateParticipantEdgePairTest {

    private final CourseEnrollment basic = new CourseEnrollment(5, 1000, false);
    private final CourseEnrollment advanced = new CourseEnrollment(5, 1000, true);

    private static void assertRejectedWith(CourseEnrollment course, Participant p, String reason) {
        assertEquals(RegistrationResult.REJECTED, course.register(p, 0));
        assertEquals("REJECTED:" + p.getId() + ":" + reason, course.getAuditLog().get(0));
    }

    private static void assertAccepted(CourseEnrollment course, Participant p) {
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(p, 0));
        assertEquals(CourseEnrollment.Status.PENDING_PAYMENT, course.getStatus(p.getId()));
    }

    @Test
    void path01_1_2_blankId() {
        assertRejectedWith(basic, new Participant("  ", 20, 0, false, true), "EMPTY_ID");
    }

    @Test
    void path02_1_3_5_ageBelowSixteen() {
        assertRejectedWith(basic, new Participant("a", 15, 0, false, true), "AGE_OUT_OF_RANGE");
    }

    @Test
    void path03_1_3_4_5_ageAboveHundred() {
        assertRejectedWith(basic, new Participant("a", 101, 0, false, true), "AGE_OUT_OF_RANGE");
    }

    @Test
    void path04_1_3_4_6_7_blacklisted() {
        assertRejectedWith(basic, new Participant("a", 20, 0, true, true), "BLACKLISTED");
    }

    @Test
    void path05_1_3_4_6_8_9_negativeHistory() {
        assertRejectedWith(basic, new Participant("a", 20, -1, false, true), "INVALID_HISTORY");
    }

    @Test
    void path06_1_3_4_6_8_10_11_13_regularMissingPrerequisite() {
        assertRejectedWith(advanced, new Participant("a", 20, 0, false, false), "PREREQUISITE");
    }

    @Test
    void path07_1_3_4_6_8_10_12_13_scholarshipMissingPrerequisite() {
        assertRejectedWith(advanced, new ScholarshipParticipant("a", 20, 0, false, false, 10, false), "PREREQUISITE");
    }

    @Test
    void path08_1_3_4_6_8_10_11_14_18_validRegularParticipant() {
        assertAccepted(advanced, new Participant("a", 20, 0, false, true));
    }

    @Test
    void path09_1_3_4_6_8_10_12_14_15_17_negativeScholarship() {
        assertRejectedWith(advanced, new ScholarshipParticipant("a", 20, 0, false, false, -1, true),
                "INVALID_SCHOLARSHIP");
    }

    @Test
    void path10_1_3_4_6_8_10_12_14_15_16_17_scholarshipAboveHundred() {
        assertRejectedWith(advanced, new ScholarshipParticipant("a", 20, 0, false, true, 101, false),
                "INVALID_SCHOLARSHIP");
    }

    @Test
    void path11_1_3_4_6_8_10_12_14_15_16_18_validScholarshipParticipant() {
        assertAccepted(advanced, new ScholarshipParticipant("a", 20, 0, false, false, 100, true));
    }
}
