package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CourseEnrollment capacity, wait-list and cancellation")
class CapacityWaitlistCancellationTest {

    private static Participant p(String id) {
        return new Participant(id, 20, 0, false, false);
    }

    private static List<String> lastN(List<String> log, int n) {
        return log.subList(log.size() - n, log.size());
    }

    private static CourseEnrollment fullCourseWithEnrolledP1() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(p("p1"), 0);
        assertEquals(PaymentResult.PAID, course.pay("p1", true, 1));
        return course;
    }

    @ParameterizedTest(name = "capacity {0}: seats 1..{0} granted, next one wait-listed")
    @ValueSource(ints = {1, 2, 5})
    void capacityBoundary(int capacity) {
        CourseEnrollment course = new CourseEnrollment(capacity, 1000, false);
        for (int i = 1; i <= capacity; i++) {
            assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(p("p" + i), i));
        }
        assertEquals(RegistrationResult.WAITLISTED, course.register(p("overflow"), 99));
        assertEquals(Status.WAITLISTED, course.getStatus("overflow"));
        assertEquals(List.of("overflow"), course.getWaitlistSnapshot());
    }

    @Test
    void waitlistIsFifoAndStoresPrice() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(p("p1"), 0);
        assertEquals(RegistrationResult.WAITLISTED, course.register(p("w1"), 1));
        assertEquals(RegistrationResult.WAITLISTED, course.register(new Participant("w2", 25, 1, false, true), 2));

        assertEquals(List.of("w1", "w2"), course.getWaitlistSnapshot());
        assertEquals(950L, course.getPayableAmount("w1"));
        assertEquals(750L, course.getPayableAmount("w2"));
        assertEquals("WAITLISTED:w2", lastN(course.getAuditLog(), 1).get(0));
    }

    @Test
    void enrolledParticipantOccupiesSeat() {
        CourseEnrollment course = fullCourseWithEnrolledP1();
        assertEquals(RegistrationResult.WAITLISTED, course.register(p("p2"), 2));
    }

    @Test
    void duplicateWaitlistRegistrationIsNotQueuedTwice() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(p("p1"), 0);
        course.register(p("w1"), 0);
        assertEquals(RegistrationResult.ALREADY_PROCESSED, course.register(p("w1"), 1));
        assertEquals(List.of("w1"), course.getWaitlistSnapshot());
    }

    @Test
    @DisplayName("refund of an ENROLLED participant promotes the wait-list head")
    void refundPromotesHead() {
        CourseEnrollment course = fullCourseWithEnrolledP1();
        course.register(p("w1"), 2);
        course.register(p("w2"), 3);

        assertEquals(CancelResult.REFUNDED, course.cancel("p1"));
        assertEquals(Status.CANCELLED, course.getStatus("p1"));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("w1"));
        assertEquals(Status.WAITLISTED, course.getStatus("w2"));
        assertEquals(List.of("w2"), course.getWaitlistSnapshot());
        assertEquals(List.of("REFUNDED:p1", "PROMOTED:w1"), lastN(course.getAuditLog(), 2));
    }

    @Test
    void promotedParticipantPaysOriginalPriceAndHoldsSeat() {
        CourseEnrollment course = fullCourseWithEnrolledP1();
        course.register(new Participant("w1", 25, 1, false, true), 2);
        course.cancel("p1");

        assertEquals(RegistrationResult.WAITLISTED, course.register(p("late"), 3));
        assertEquals(750L, course.getPayableAmount("w1"));
        assertEquals(PaymentResult.PAID, course.pay("w1", true, 4));
        assertEquals(Status.ENROLLED, course.getStatus("w1"));
    }

    @Test
    void promotionsFollowFifoAcrossRefunds() {
        CourseEnrollment course = fullCourseWithEnrolledP1();
        course.register(p("w1"), 2);
        course.register(p("w2"), 3);

        course.cancel("p1");
        assertEquals(PaymentResult.PAID, course.pay("w1", true, 4));
        assertEquals(CancelResult.REFUNDED, course.cancel("w1"));

        assertEquals(Status.PENDING_PAYMENT, course.getStatus("w2"));
        assertTrue(course.getWaitlistSnapshot().isEmpty());
    }

    @Test
    void refundWithEmptyWaitlistPromotesNobody() {
        CourseEnrollment course = fullCourseWithEnrolledP1();
        assertEquals(CancelResult.REFUNDED, course.cancel("p1"));
        assertEquals("REFUNDED:p1", lastN(course.getAuditLog(), 1).get(0));
        assertFalse(course.getAuditLog().stream().anyMatch(e -> e.startsWith("PROMOTED")));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(p("p2"), 5));
    }

    @Test
    @DisplayName("cancelling a WAITLISTED participant removes them; later promotion skips them")
    void cancelWaitlisted() {
        CourseEnrollment course = fullCourseWithEnrolledP1();
        course.register(p("w1"), 2);
        course.register(p("w2"), 3);

        assertEquals(CancelResult.CANCELLED, course.cancel("w1"));
        assertEquals(Status.CANCELLED, course.getStatus("w1"));
        assertEquals(List.of("w2"), course.getWaitlistSnapshot());
        assertEquals("CANCELLED:w1", lastN(course.getAuditLog(), 1).get(0));

        assertEquals(CancelResult.REFUNDED, course.cancel("p1"));
        assertEquals(Status.CANCELLED, course.getStatus("w1"));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("w2"));
    }

    @Test
    @DisplayName("observed: cancelling PENDING_PAYMENT frees a seat but does not promote the wait-list")
    void cancelPendingDoesNotPromote_observedBehaviour() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(p("p1"), 0);
        course.register(p("w1"), 1);

        assertEquals(CancelResult.CANCELLED, course.cancel("p1"));
        assertEquals("CANCELLED:p1", lastN(course.getAuditLog(), 1).get(0));
        assertEquals(Status.WAITLISTED, course.getStatus("w1"));
        assertEquals(List.of("w1"), course.getWaitlistSnapshot());
        // a newcomer takes the freed seat ahead of the wait-listed participant
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(p("newcomer"), 2));
    }

    @Test
    void unknownAndNullIdsAreNotCancellable() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel("ghost"));
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel(null));
    }

    @Test
    void rejectedIsNotCancellable() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(new Participant("kid", 10, 0, false, false), 0);
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel("kid"));
        assertEquals(Status.REJECTED, course.getStatus("kid"));
    }

    @Test
    void secondCancelIsNotCancellable() {
        CourseEnrollment course = fullCourseWithEnrolledP1();
        assertEquals(CancelResult.REFUNDED, course.cancel("p1"));
        int auditSize = course.getAuditLog().size();
        assertEquals(CancelResult.NOT_CANCELLABLE, course.cancel("p1"));
        assertEquals(auditSize, course.getAuditLog().size());
    }

    @Test
    void cancelledIdCannotRegisterAgain() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        course.register(p("p1"), 0);
        course.cancel("p1");
        assertEquals(RegistrationResult.ALREADY_PROCESSED, course.register(p("p1"), 1));
        assertEquals(Status.CANCELLED, course.getStatus("p1"));
    }
}
