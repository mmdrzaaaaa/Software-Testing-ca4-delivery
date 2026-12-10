package edu.university.enrollment.blackbox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;

final class Fixtures {
    static final String ID = "p";
    static final String HOLDER = "holder";
    static final long REGISTERED_AT = 0;
    static final long PAID_AT = 10;
    static final long LOCKED_UNTIL = PAID_AT + 15;

    private Fixtures() { }

    static Participant regular(String id) {
        return new Participant(id, 25, 0, false, true);
    }

    static Participant regular(String id, int age, int completedCourses, boolean blacklisted, boolean placement) {
        return new Participant(id, age, completedCourses, blacklisted, placement);
    }

    static ScholarshipParticipant scholar(String id, int age, int completedCourses, boolean placement,
                                          int percent, boolean waiver) {
        return new ScholarshipParticipant(id, age, completedCourses, false, placement, percent, waiver);
    }

    /** FSM states of one participant record, including the implicit failed-attempt counter. */
    enum State { NEW, PENDING_0, PENDING_1, PENDING_2, LOCKED, ENROLLED, WAITLISTED, CANCELLED, REJECTED }

    /** A single-seat course where participant {@link #ID} has been driven into {@code state}. */
    static CourseEnrollment courseWith(State state) {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);
        switch (state) {
            case NEW -> { }
            case PENDING_0 -> course.register(regular(ID), REGISTERED_AT);
            case PENDING_1 -> failPayments(course, 1);
            case PENDING_2 -> failPayments(course, 2);
            case LOCKED -> failPayments(course, 3);
            case ENROLLED -> {
                course.register(regular(ID), REGISTERED_AT);
                course.pay(ID, true, PAID_AT);
            }
            case WAITLISTED -> {
                course.register(regular(HOLDER), REGISTERED_AT);
                course.register(regular(ID), REGISTERED_AT);
            }
            case CANCELLED -> {
                course.register(regular(ID), REGISTERED_AT);
                course.cancel(ID);
            }
            case REJECTED -> course.register(regular(ID, 15, 0, false, true), REGISTERED_AT);
        }
        return course;
    }

    private static void failPayments(CourseEnrollment course, int failures) {
        course.register(regular(ID), REGISTERED_AT);
        for (int i = 0; i < failures; i++) course.pay(ID, false, PAID_AT);
    }
}
