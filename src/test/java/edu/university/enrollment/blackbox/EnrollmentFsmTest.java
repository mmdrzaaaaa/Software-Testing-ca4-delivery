package edu.university.enrollment.blackbox;

import static edu.university.enrollment.blackbox.Fixtures.HOLDER;
import static edu.university.enrollment.blackbox.Fixtures.ID;
import static edu.university.enrollment.blackbox.Fixtures.LOCKED_UNTIL;
import static edu.university.enrollment.blackbox.Fixtures.PAID_AT;
import static edu.university.enrollment.blackbox.Fixtures.courseWith;
import static edu.university.enrollment.blackbox.Fixtures.regular;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.blackbox.Fixtures.State;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Transition ids T1..T18 and I1..I3 follow the FSM table in the report. */
class EnrollmentFsmTest {

    private static Status statusOf(State state) {
        return switch (state) {
            case NEW -> null;
            case PENDING_0, PENDING_1, PENDING_2 -> Status.PENDING_PAYMENT;
            default -> Status.valueOf(state.name());
        };
    }

    @Test
    void t01_newToRejected_onInvalidRegistration() {
        CourseEnrollment course = courseWith(State.NEW);
        assertEquals(RegistrationResult.REJECTED, course.register(regular(ID, 101, 0, false, true), 0));
        assertEquals(Status.REJECTED, course.getStatus(ID));
    }

    @Test
    void t02_newToPending_whenASeatIsFree() {
        CourseEnrollment course = courseWith(State.NEW);
        assertNull(course.getStatus(ID));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(regular(ID), 5));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals(List.of("PAYMENT_REQUIRED:p:950:5"), course.getAuditLog());
    }

    @Test
    void t03_newToWaitlisted_whenTheCourseIsFull() {
        CourseEnrollment course = courseWith(State.NEW);
        course.register(regular(HOLDER), 0);
        assertEquals(RegistrationResult.WAITLISTED, course.register(regular(ID), 0));
        assertEquals(Status.WAITLISTED, course.getStatus(ID));
        assertEquals(950, course.getPayableAmount(ID));
    }

    @Test
    void t04_pending0ToEnrolled_onAcceptedPayment() {
        CourseEnrollment course = courseWith(State.PENDING_0);
        assertEquals(PaymentResult.PAID, course.pay(ID, true, PAID_AT));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
    }

    @Test
    void t05_pending0ToPending1_onDeclinedPayment() {
        CourseEnrollment course = courseWith(State.PENDING_0);
        assertEquals(PaymentResult.FAILED, course.pay(ID, false, PAID_AT));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(ID));
        assertEquals(1, course.getFailedAttempts(ID));
    }

    @Test
    void t06_pending1ToEnrolled_onAcceptedPayment() {
        CourseEnrollment course = courseWith(State.PENDING_1);
        assertEquals(PaymentResult.PAID, course.pay(ID, true, PAID_AT));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
    }

    @Test
    void t07_pending1ToPending2_onDeclinedPayment() {
        CourseEnrollment course = courseWith(State.PENDING_1);
        assertEquals(PaymentResult.FAILED, course.pay(ID, false, PAID_AT));
        assertEquals(2, course.getFailedAttempts(ID));
    }

    @Test
    void t08_pending2ToEnrolled_onAcceptedPayment() {
        CourseEnrollment course = courseWith(State.PENDING_2);
        assertEquals(PaymentResult.PAID, course.pay(ID, true, PAID_AT));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
    }

    @Test
    void t09_pending2ToLocked_onThirdDeclinedPayment() {
        CourseEnrollment course = courseWith(State.PENDING_2);
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, PAID_AT));
        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(LOCKED_UNTIL, course.getLockedUntil(ID));
    }

    @Test
    void t10_lockedSelfLoop_whilePayingBeforeTheLockEnds() {
        CourseEnrollment course = courseWith(State.LOCKED);
        assertEquals(PaymentResult.LOCKED, course.pay(ID, true, LOCKED_UNTIL - 1));
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, LOCKED_UNTIL - 1));
        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(3, course.getFailedAttempts(ID));
    }

    @Test
    void t11_lockedToEnrolled_onAcceptedPaymentAfterTheLock() {
        CourseEnrollment course = courseWith(State.LOCKED);
        assertEquals(PaymentResult.PAID, course.pay(ID, true, LOCKED_UNTIL));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
    }

    @Test
    void t12_lockedToLocked_onDeclinedPaymentAfterTheLock() {
        CourseEnrollment course = courseWith(State.LOCKED);
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, LOCKED_UNTIL));
        assertEquals(Status.LOCKED, course.getStatus(ID));
        assertEquals(LOCKED_UNTIL + 15, course.getLockedUntil(ID));
    }

    @ParameterizedTest(name = "T13-T15 {0} -> CANCELLED without refund or promotion")
    @EnumSource(value = State.class, names = {"PENDING_0", "PENDING_1", "PENDING_2"})
    void t13to15_pendingToCancelled(State pending) {
        CourseEnrollment course = courseWith(pending);
        course.register(regular("w1"), 1);
        course.register(regular("w2"), 1);
        assertEquals(CancelResult.CANCELLED, course.cancel(ID));
        assertEquals(Status.CANCELLED, course.getStatus(ID));
        assertEquals(Status.WAITLISTED, course.getStatus("w1"));
        assertEquals(List.of("w1", "w2"), course.getWaitlistSnapshot());
        List<String> log = course.getAuditLog();
        assertEquals("CANCELLED:p", log.get(log.size() - 1));
    }

    @Test
    void t16_enrolledToCancelled_withRefundAndPromotionOfTheQueueHead() {
        CourseEnrollment course = courseWith(State.ENROLLED);
        course.register(regular("w1"), 1);
        course.register(regular("w2"), 1);
        assertEquals(CancelResult.REFUNDED, course.cancel(ID));
        assertEquals(Status.CANCELLED, course.getStatus(ID));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("w1"));
        assertEquals(Status.WAITLISTED, course.getStatus("w2"));
        assertEquals(List.of("w2"), course.getWaitlistSnapshot());
        List<String> log = course.getAuditLog();
        assertEquals(List.of("REFUNDED:p", "PROMOTED:w1"), log.subList(log.size() - 2, log.size()));
    }

    @Test
    void t16_enrolledToCancelled_withAnEmptyQueuePromotesNobody() {
        CourseEnrollment course = courseWith(State.ENROLLED);
        assertEquals(CancelResult.REFUNDED, course.cancel(ID));
        assertEquals(Status.CANCELLED, course.getStatus(ID));
        assertEquals(List.of(), course.getWaitlistSnapshot());
        assertEquals("REFUNDED:p", course.getAuditLog().get(course.getAuditLog().size() - 1));
    }

    @Test
    void t17_waitlistedToCancelled_leavesTheQueue() {
        CourseEnrollment course = courseWith(State.WAITLISTED);
        assertEquals(CancelResult.CANCELLED, course.cancel(ID));
        assertEquals(Status.CANCELLED, course.getStatus(ID));
        assertEquals(List.of(), course.getWaitlistSnapshot());
        assertEquals("CANCELLED:p", course.getAuditLog().get(2));
    }

    @Test
    void t18_waitlistedToPending_whenPromoted() {
        CourseEnrollment course = courseWith(State.WAITLISTED);
        course.pay(HOLDER, true, 1);
        course.cancel(HOLDER);
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals(List.of(), course.getWaitlistSnapshot());
    }

    @ParameterizedTest(name = "I1 register in {0} -> ALREADY_PROCESSED")
    @EnumSource(value = State.class, names = "NEW", mode = EnumSource.Mode.EXCLUDE)
    void i1_registerOnAnExistingRecordIsIgnored(State state) {
        CourseEnrollment course = courseWith(state);
        List<String> log = List.copyOf(course.getAuditLog());
        assertEquals(RegistrationResult.ALREADY_PROCESSED, course.register(regular(ID), 99));
        assertEquals(statusOf(state), course.getStatus(ID));
        assertEquals(log, course.getAuditLog());
    }

    @ParameterizedTest(name = "I2 pay in {0} -> NOT_PAYABLE")
    @EnumSource(value = State.class, names = {"NEW", "ENROLLED", "WAITLISTED", "CANCELLED", "REJECTED"})
    void i2_payOutsidePendingOrLockedIsRefused(State state) {
        for (boolean accepted : new boolean[] {true, false}) {
            CourseEnrollment course = courseWith(state);
            List<String> log = List.copyOf(course.getAuditLog());
            assertEquals(PaymentResult.NOT_PAYABLE, course.pay(ID, accepted, 99));
            assertEquals(statusOf(state), course.getStatus(ID));
            assertEquals(0, course.getFailedAttempts(ID));
            assertEquals(log, course.getAuditLog());
        }
    }

    @ParameterizedTest(name = "I3 cancel in {0} -> NOT_CANCELLABLE")
    @EnumSource(value = State.class, names = {"NEW", "LOCKED", "CANCELLED", "REJECTED"})
    void i3_cancelOfLockedOrFinalRecordsIsRefused(State state) {
        CourseEnrollment course = courseWith(state);
        List<String> log = List.copyOf(course.getAuditLog());
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel(ID));
        assertEquals(statusOf(state), course.getStatus(ID));
        assertEquals(log, course.getAuditLog());
    }

    @Test
    void payableAmountOfAnUnknownIdIsAnInvalidQuery() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> courseWith(State.NEW).getPayableAmount(ID));
        assertEquals("unknown participant: p", e.getMessage());
    }

    @Test
    void enumStateNewIsNeverReportedBecauseAnUnknownIdHasNoRecord() {
        CourseEnrollment course = courseWith(State.NEW);
        assertNull(course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
        assertEquals(0, course.getLockedUntil(ID));
    }
}
