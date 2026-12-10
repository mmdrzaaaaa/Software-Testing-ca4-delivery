package edu.university.enrollment.blackbox;

import static edu.university.enrollment.blackbox.Fixtures.HOLDER;
import static edu.university.enrollment.blackbox.Fixtures.ID;
import static edu.university.enrollment.blackbox.Fixtures.LOCKED_UNTIL;
import static edu.university.enrollment.blackbox.Fixtures.PAID_AT;
import static edu.university.enrollment.blackbox.Fixtures.courseWith;
import static edu.university.enrollment.blackbox.Fixtures.regular;
import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.ScholarshipParticipant;
import edu.university.enrollment.blackbox.Fixtures.State;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransitionPairTest {

    @Test
    void tp1_t09ThenT12_lockedParticipantIsRelockedByASingleFailureAfterExpiry() {
        CourseEnrollment course = courseWith(State.PENDING_2);
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, PAID_AT));
        assertEquals(PaymentResult.LOCKED, course.pay(ID, false, LOCKED_UNTIL));
        assertEquals(4, course.getFailedAttempts(ID));
        assertEquals(LOCKED_UNTIL + 15, course.getLockedUntil(ID));
        assertEquals(PaymentResult.LOCKED, course.pay(ID, true, LOCKED_UNTIL + 14));
    }

    @Test
    void tp2_t10ThenT11_lockHoldsUntilTheLastMinuteAndReleasesExactlyAtTheEnd() {
        CourseEnrollment course = courseWith(State.LOCKED);
        assertEquals(PaymentResult.LOCKED, course.pay(ID, true, LOCKED_UNTIL - 1));
        assertEquals(PaymentResult.PAID, course.pay(ID, true, LOCKED_UNTIL));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
        assertEquals(0, course.getFailedAttempts(ID));
        List<String> log = course.getAuditLog();
        assertEquals(List.of("LOCKED:p:25", "UNLOCKED:p", "PAYMENT_ACCEPTED:p"), log.subList(4, 7));
    }

    @Test
    void tp3_t18ThenT04_promotedParticipantPaysTheAmountFixedAtRegistration() {
        CourseEnrollment course = courseWith(State.NEW);
        course.register(regular(HOLDER), 0);
        course.register(new ScholarshipParticipant(ID, 40, 0, false, true, 30, false), 0);
        course.pay(HOLDER, true, 1);
        assertEquals(CancelResult.REFUNDED, course.cancel(HOLDER));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(ID));
        assertEquals(700, course.getPayableAmount(ID));
        assertEquals(PaymentResult.PAID, course.pay(ID, true, 2));
        assertEquals(Status.ENROLLED, course.getStatus(ID));
        assertEquals(RegistrationResult.WAITLISTED, course.register(regular("late"), 3));
    }

    @Test
    void tp4_t03ThenT17_cancelledWaitlistEntryIsNeverPromoted() {
        CourseEnrollment course = courseWith(State.WAITLISTED);
        course.register(regular("w2"), 0);
        assertEquals(CancelResult.CANCELLED, course.cancel(ID));
        course.pay(HOLDER, true, 1);
        course.cancel(HOLDER);
        assertEquals(Status.CANCELLED, course.getStatus(ID));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("w2"));
        assertEquals(List.of(), course.getWaitlistSnapshot());
    }

    @Test
    void tp5_t13ThenT02_seatFreedByAPendingCancellationGoesToANewcomerNotTheQueue() {
        CourseEnrollment course = courseWith(State.PENDING_0);
        course.register(regular("w"), 0);
        assertEquals(CancelResult.CANCELLED, course.cancel(ID));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(regular("newcomer"), 1));
        assertEquals(Status.WAITLISTED, course.getStatus("w"));
        assertEquals(List.of("w"), course.getWaitlistSnapshot());
    }
}
