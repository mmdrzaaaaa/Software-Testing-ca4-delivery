package edu.university.enrollment.blackbox;

import static edu.university.enrollment.blackbox.Fixtures.ID;
import static edu.university.enrollment.blackbox.Fixtures.LOCKED_UNTIL;
import static edu.university.enrollment.blackbox.Fixtures.PAID_AT;
import static edu.university.enrollment.blackbox.Fixtures.courseWith;
import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.blackbox.Fixtures.State;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PaymentLockBvaTest {

    @ParameterizedTest(name = "failure #{0} -> {1}, status {2}")
    @CsvSource({"1, FAILED, PENDING_PAYMENT", "2, FAILED, PENDING_PAYMENT", "3, LOCKED, LOCKED"})
    void thirdConsecutiveFailureLocks(int failures, PaymentResult expected, Status status) {
        CourseEnrollment course = courseWith(State.PENDING_0);
        PaymentResult last = null;
        for (int i = 0; i < failures; i++) last = course.pay(ID, false, PAID_AT);
        assertEquals(expected, last);
        assertEquals(status, course.getStatus(ID));
        assertEquals(failures, course.getFailedAttempts(ID));
        assertEquals("PAYMENT_FAILED:p:" + failures, course.getAuditLog().get(failures));
    }

    @ParameterizedTest(name = "lock starts at {0} and lasts 15 minutes")
    @ValueSource(longs = {0, 10, 1000})
    void lockEndsFifteenMinutesAfterTheThirdFailure(long now) {
        CourseEnrollment course = courseWith(State.PENDING_2);
        course.pay(ID, false, now);
        assertEquals(now + 15, course.getLockedUntil(ID));
        assertEquals("LOCKED:p:" + (now + 15), course.getAuditLog().get(4));
    }

    @ParameterizedTest(name = "pay(accepted={1}) at until{0} is still locked")
    @CsvSource({"-15, true", "-1, true", "-1, false"})
    void paymentBeforeTheLockExpiresIsRefusedWithoutSideEffects(long offset, boolean accepted) {
        CourseEnrollment course = courseWith(State.LOCKED);
        List<String> before = List.copyOf(course.getAuditLog());
        assertEquals(PaymentResult.LOCKED, course.pay(ID, accepted, LOCKED_UNTIL + offset));
        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(3, course.getFailedAttempts(ID));
        assertEquals(LOCKED_UNTIL, course.getLockedUntil(ID));
        assertEquals(before, course.getAuditLog());
    }

    @ParameterizedTest(name = "accepted payment at until+{0} unlocks and enrols")
    @ValueSource(longs = {0, 1, 100})
    void acceptedPaymentFromTheLockEndUnlocksAndEnrols(long offset) {
        CourseEnrollment course = courseWith(State.LOCKED);
        assertEquals(PaymentResult.PAID, course.pay(ID, true, LOCKED_UNTIL + offset));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
        List<String> log = course.getAuditLog();
        assertEquals(List.of("UNLOCKED:p", "PAYMENT_ACCEPTED:p"), log.subList(log.size() - 2, log.size()));
    }

    @ParameterizedTest(name = "declined payment at until+{0} relocks immediately")
    @ValueSource(longs = {0, 1})
    void declinedPaymentAfterTheLockEndRelocksBecauseTheCounterIsNotReset(long offset) {
        CourseEnrollment course = courseWith(State.LOCKED);
        long now = LOCKED_UNTIL + offset;
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, now));
        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(4, course.getFailedAttempts(ID));
        assertEquals(now + 15, course.getLockedUntil(ID));
        List<String> log = course.getAuditLog();
        assertEquals(List.of("UNLOCKED:p", "PAYMENT_FAILED:p:4", "LOCKED:p:" + (now + 15)),
                log.subList(log.size() - 3, log.size()));
    }

    @ParameterizedTest(name = "success after {0} failures resets the counter")
    @ValueSource(ints = {0, 1, 2})
    void successfulPaymentResetsTheFailureCounter(int failures) {
        CourseEnrollment course = courseWith(State.PENDING_0);
        for (int i = 0; i < failures; i++) course.pay(ID, false, PAID_AT);
        assertEquals(PaymentResult.PAID, course.pay(ID, true, PAID_AT));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals("PAYMENT_ACCEPTED:p", course.getAuditLog().get(failures + 1));
    }
}
