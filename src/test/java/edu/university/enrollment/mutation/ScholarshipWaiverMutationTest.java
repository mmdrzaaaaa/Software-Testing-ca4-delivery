package edu.university.enrollment.mutation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

/**
 * Kills the baseline survivor "replaced boolean return with true" in
 * ScholarshipParticipant.hasPrerequisiteWaiver (line 17). The baseline only read the getter for a
 * participant that had a waiver, so the mutant's constant {@code true} was never different (no infection).
 */
class ScholarshipWaiverMutationTest {

    @Test
    void hasPrerequisiteWaiverIsFalseWhenNoWaiverWasGranted() {
        ScholarshipParticipant noWaiver = new ScholarshipParticipant("s", 20, 0, false, false, 30, false);
        assertFalse(noWaiver.hasPrerequisiteWaiver());
    }

    @Test
    void reportedWaiverAgreesWithTheRegistrationDecisionForAnAdvancedCourse() {
        CourseEnrollment advanced = new CourseEnrollment(2, 1000, true);
        ScholarshipParticipant noWaiver = new ScholarshipParticipant("s1", 20, 0, false, false, 30, false);
        ScholarshipParticipant waiver = new ScholarshipParticipant("s2", 20, 0, false, false, 30, true);
        assertEquals(RegistrationResult.REJECTED, advanced.register(noWaiver, 0));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, advanced.register(waiver, 0));
        assertFalse(noWaiver.hasPrerequisiteWaiver());
        assertTrue(waiver.hasPrerequisiteWaiver());
    }
}
