package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("CourseEnrollment accessors, audit log and end-to-end lifecycle")
class AccessorsAndAuditTest {

    @Test
    void unknownIdAccessorsReturnDefaults() {
        CourseEnrollment course = new CourseEnrollment(3, 1000, false);
        assertNull(course.getStatus("ghost"));
        assertEquals(0, course.getFailedAttempts("ghost"));
        assertEquals(0L, course.getLockedUntil("ghost"));
        assertEquals(3, course.getCapacity());
    }

    @Test
    void payableAmountOfUnknownIdThrows() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> course.getPayableAmount("ghost"));
        assertEquals("unknown participant: ghost", ex.getMessage());
    }

    @Test
    @DisplayName("audit log is a read-only live view")
    void auditLogIsReadOnlyView() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        List<String> log = course.getAuditLog();
        assertThrows(UnsupportedOperationException.class, () -> log.add("forged"));

        course.register(new Participant("p1", 20, 0, false, false), 3);
        assertEquals(List.of("PAYMENT_REQUIRED:p1:950:3"), log);
    }

    @Test
    @DisplayName("wait-list snapshot is an immutable copy")
    void waitlistSnapshotIsImmutableCopy() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(new Participant("p1", 20, 0, false, false), 0);
        course.register(new Participant("w1", 20, 0, false, false), 0);

        List<String> snapshot = course.getWaitlistSnapshot();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add("x"));

        course.cancel("w1");
        assertEquals(List.of("w1"), snapshot);
        assertEquals(List.of(), course.getWaitlistSnapshot());
    }

    @Test
    @DisplayName("observed: lockedUntil is kept after unlock and payment")
    void lockedUntilRetained_observedBehaviour() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(new Participant("p1", 20, 0, false, false), 0);
        for (int i = 0; i < 3; i++) course.pay("p1", false, 0);

        assertEquals(PaymentResult.PAID, course.pay("p1", true, 15));
        assertEquals(15L, course.getLockedUntil("p1"));
    }

    @Test
    @DisplayName("full lifecycle path produces the expected audit trail")
    void completeLifecycleAuditTrail() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant("p1", 20, 0, false, false), 0));
        assertEquals(RegistrationResult.WAITLISTED,
                course.register(new Participant("p2", 25, 1, false, true), 1));
        assertEquals(PaymentResult.FAILED, course.pay("p1", false, 2));
        assertEquals(PaymentResult.FAILED, course.pay("p1", false, 3));
        assertEquals(PaymentResult.LOCKED, course.pay("p1", false, 4));
        assertEquals(PaymentResult.LOCKED, course.pay("p1", true, 10));
        assertEquals(PaymentResult.PAID, course.pay("p1", true, 19));
        assertEquals(CancelResult.REFUNDED, course.cancel("p1"));
        assertEquals(PaymentResult.PAID, course.pay("p2", true, 20));
        assertEquals(RegistrationResult.REJECTED,
                course.register(new Participant("kid", 12, 0, false, false), 21));
        assertEquals(CancelResult.REFUNDED, course.cancel("p2"));

        assertEquals(List.of(
                "PAYMENT_REQUIRED:p1:950:0",
                "WAITLISTED:p2",
                "PAYMENT_FAILED:p1:1",
                "PAYMENT_FAILED:p1:2",
                "PAYMENT_FAILED:p1:3",
                "LOCKED:p1:19",
                "UNLOCKED:p1",
                "PAYMENT_ACCEPTED:p1",
                "REFUNDED:p1",
                "PROMOTED:p2",
                "PAYMENT_ACCEPTED:p2",
                "REJECTED:kid:AGE_OUT_OF_RANGE",
                "REFUNDED:p2"), course.getAuditLog());

        assertEquals(Status.CANCELLED, course.getStatus("p1"));
        assertEquals(Status.CANCELLED, course.getStatus("p2"));
        assertEquals(Status.REJECTED, course.getStatus("kid"));
        assertEquals(750L, course.getPayableAmount("p2"));
    }
}
