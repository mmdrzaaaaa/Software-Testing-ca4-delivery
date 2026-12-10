package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("CourseEnrollment payment and locking")
class PaymentAndLockingTest {

    private static final String ID = "p1";
    private CourseEnrollment course;

    @BeforeEach
    void setUp() {
        course = new CourseEnrollment(2, 1000, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant(ID, 20, 0, false, false), 0));
    }

    private void lockAt(long minute) {
        assertEquals(PaymentResult.FAILED, course.pay(ID, false, minute));
        assertEquals(PaymentResult.FAILED, course.pay(ID, false, minute));
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, minute));
    }

    private static List<String> lastN(List<String> log, int n) {
        return log.subList(log.size() - n, log.size());
    }

    @Test
    void acceptedPaymentEnrolls() {
        assertEquals(PaymentResult.PAID, course.pay(ID, true, 5));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals("PAYMENT_ACCEPTED:p1", lastN(course.getAuditLog(), 1).get(0));
    }

    @Test
    void firstAndSecondFailuresStayPending() {
        assertEquals(PaymentResult.FAILED, course.pay(ID, false, 1));
        assertEquals(1, course.getFailedAttempts(ID));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(ID));

        assertEquals(PaymentResult.FAILED, course.pay(ID, false, 2));
        assertEquals(2, course.getFailedAttempts(ID));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(ID));
        assertEquals(0L, course.getLockedUntil(ID));
    }

    @Test
    @DisplayName("third consecutive failure locks for 15 minutes")
    void thirdFailureLocks() {
        course.pay(ID, false, 10);
        course.pay(ID, false, 11);
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, 12));

        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(3, course.getFailedAttempts(ID));
        assertEquals(27L, course.getLockedUntil(ID));
        assertEquals(List.of("PAYMENT_FAILED:p1:1", "PAYMENT_FAILED:p1:2",
                "PAYMENT_FAILED:p1:3", "LOCKED:p1:27"), lastN(course.getAuditLog(), 4));
    }

    @Test
    void successAfterFailuresResetsCounter() {
        course.pay(ID, false, 1);
        course.pay(ID, false, 2);
        assertEquals(PaymentResult.PAID, course.pay(ID, true, 3));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
    }

    @ParameterizedTest(name = "locked at 100 (until 115): pay at {0} -> LOCKED")
    @ValueSource(longs = {0, 100, 114})
    void payBeforeLockExpiryIsRefused(long payAt) {
        lockAt(100);
        int auditSize = course.getAuditLog().size();

        assertEquals(PaymentResult.LOCKED, course.pay(ID, true, payAt));
        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(3, course.getFailedAttempts(ID));
        assertEquals(115L, course.getLockedUntil(ID));
        assertEquals(auditSize, course.getAuditLog().size());
    }

    @ParameterizedTest(name = "locked at 100 (until 115): pay at {0} -> PAID")
    @ValueSource(longs = {115, 116, 10_000})
    void payAtOrAfterLockExpiryUnlocksAndPays(long payAt) {
        lockAt(100);

        assertEquals(PaymentResult.PAID, course.pay(ID, true, payAt));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals(List.of("UNLOCKED:p1", "PAYMENT_ACCEPTED:p1"), lastN(course.getAuditLog(), 2));
    }

    @Test
    @DisplayName("a declined payment while locked is not counted as an attempt")
    void declinedWhileLockedDoesNotIncrement() {
        lockAt(100);
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, 110));
        assertEquals(3, course.getFailedAttempts(ID));
        assertEquals(115L, course.getLockedUntil(ID));
    }

    @Test
    @DisplayName("observed: counter is not reset on unlock, so one failure after expiry relocks")
    void failureAfterExpiryRelocksImmediately_observedBehaviour() {
        lockAt(100);

        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, 115));
        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(4, course.getFailedAttempts(ID));
        assertEquals(130L, course.getLockedUntil(ID));
        assertEquals(List.of("UNLOCKED:p1", "PAYMENT_FAILED:p1:4", "LOCKED:p1:130"),
                lastN(course.getAuditLog(), 3));
    }

    @Test
    void lockedParticipantKeepsSeat() {
        lockAt(5);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant("p2", 20, 0, false, false), 6));
        assertEquals(RegistrationResult.WAITLISTED,
                course.register(new Participant("p3", 20, 0, false, false), 6));
    }

    @Test
    void lockedParticipantCannotCancel() {
        lockAt(5);
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel(ID));
        assertEquals(Status.LOCKED, course.getStatus(ID));
    }

    @Test
    void unknownOrNullIdIsNotPayable() {
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay("ghost", true, 0));
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay(null, true, 0));
    }

    @Test
    void enrolledIsNotPayable() {
        course.pay(ID, true, 1);
        int auditSize = course.getAuditLog().size();
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay(ID, true, 2));
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay(ID, false, 2));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals(auditSize, course.getAuditLog().size());
    }

    @Test
    void waitlistedIsNotPayable() {
        course.register(new Participant("p2", 20, 0, false, false), 0);
        assertEquals(RegistrationResult.WAITLISTED, course.register(new Participant("w", 20, 0, false, false), 0));
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay("w", true, 1));
        assertEquals(Status.WAITLISTED, course.getStatus("w"));
    }

    @Test
    void rejectedIsNotPayable() {
        course.register(new Participant("kid", 10, 0, false, false), 0);
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay("kid", true, 1));
        assertEquals(Status.REJECTED, course.getStatus("kid"));
    }

    @Test
    void cancelledIsNotPayable() {
        assertEquals(CancelResult.CANCELLED, course.cancel(ID));
        assertEquals(PaymentResult.NOT_PAYABLE, course.pay(ID, true, 1));
        assertEquals(Status.CANCELLED, course.getStatus(ID));
    }
}
