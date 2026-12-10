package edu.university.enrollment.blackbox;

import static edu.university.enrollment.blackbox.Fixtures.regular;
import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CapacityEpBvaTest {

    private static CourseEnrollment courseWithActive(int capacity, int active) {
        CourseEnrollment course = new CourseEnrollment(capacity, 1000, false);
        for (int i = 0; i < active; i++) course.register(regular("a" + i), 0);
        return course;
    }

    @ParameterizedTest(name = "capacity {0}: active = capacity - 1 -> PAYMENT_REQUIRED")
    @ValueSource(ints = {1, 2, 3})
    void lastFreeSeatIsGiven(int capacity) {
        CourseEnrollment course = courseWithActive(capacity, capacity - 1);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(regular("x"), 1));
        assertEquals(List.of(), course.getWaitlistSnapshot());
    }

    @ParameterizedTest(name = "capacity {0}: active = capacity -> WAITLISTED")
    @ValueSource(ints = {1, 2, 3})
    void fullCourseWaitlists(int capacity) {
        CourseEnrollment course = courseWithActive(capacity, capacity);
        assertEquals(RegistrationResult.WAITLISTED, course.register(regular("x"), 1));
        assertEquals(Status.WAITLISTED, course.getStatus("x"));
        assertEquals(List.of("x"), course.getWaitlistSnapshot());
        assertEquals("WAITLISTED:x", course.getAuditLog().get(capacity));
    }

    @Test
    void waitlistKeepsArrivalOrderBeyondCapacity() {
        CourseEnrollment course = courseWithActive(1, 1);
        course.register(regular("w1"), 1);
        course.register(regular("w2"), 2);
        assertEquals(List.of("w1", "w2"), course.getWaitlistSnapshot());
    }

    @Test
    void enrolledAndLockedParticipantsOccupySeats() {
        CourseEnrollment course = courseWithActive(2, 2);
        course.pay("a0", true, 1);
        for (int i = 0; i < 3; i++) course.pay("a1", false, 1);
        assertEquals(Status.ENROLLED, course.getStatus("a0"));
        assertEquals(Status.LOCKED, course.getStatus("a1"));
        assertEquals(RegistrationResult.WAITLISTED, course.register(regular("x"), 2));
    }

    @Test
    void rejectedWaitlistedAndCancelledParticipantsDoNotOccupySeats() {
        CourseEnrollment course = courseWithActive(1, 1);
        course.register(regular("bad", 15, 0, false, true), 1);
        course.register(regular("w"), 1);
        course.cancel("a0");
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(regular("x"), 2));
    }
}
