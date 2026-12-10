package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CourseEnrollment construction and registration validation")
class RegistrationValidationTest {

    // ---------------------------------------------------------------- constructor

    @ParameterizedTest(name = "capacity={0} is rejected")
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0})
    void constructorRejectsNonPositiveCapacity(int capacity) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new CourseEnrollment(capacity, 100, false));
        assertEquals("capacity must be positive", ex.getMessage());
    }

    @ParameterizedTest(name = "basePrice={0} is rejected")
    @ValueSource(longs = {Long.MIN_VALUE, -1})
    void constructorRejectsNegativeBasePrice(long basePrice) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new CourseEnrollment(1, basePrice, false));
        assertEquals("basePrice cannot be negative", ex.getMessage());
    }

    @Test
    @DisplayName("capacity=1 and basePrice=0 are the smallest valid values")
    void constructorAcceptsLowerBoundaries() {
        CourseEnrollment course = new CourseEnrollment(1, 0, false);
        assertEquals(1, course.getCapacity());
        assertEquals(0L, course.calculatePayableAmount(new Participant("a", 20, 0, false, false)));
        assertTrue(course.getAuditLog().isEmpty());
        assertTrue(course.getWaitlistSnapshot().isEmpty());
    }

    // ---------------------------------------------------------------- register()

    @Test
    void registerRejectsNullParticipant() {
        CourseEnrollment course = new CourseEnrollment(1, 100, false);
        NullPointerException ex = assertThrows(NullPointerException.class, () -> course.register(null, 0));
        assertEquals("participant", ex.getMessage());
    }

    @ParameterizedTest(name = "age {0} -> {1}")
    @CsvSource({
            "-2147483648, REJECTED",
            "-1,  REJECTED",
            "0,   REJECTED",
            "15,  REJECTED",
            "16,  PAYMENT_REQUIRED",
            "17,  PAYMENT_REQUIRED",
            "50,  PAYMENT_REQUIRED",
            "99,  PAYMENT_REQUIRED",
            "100, PAYMENT_REQUIRED",
            "101, REJECTED",
            "2147483647, REJECTED"
    })
    void ageBoundaries(int age, RegistrationResult expected) {
        CourseEnrollment course = new CourseEnrollment(10, 1000, false);
        assertEquals(expected, course.register(new Participant("p", age, 0, false, false), 0));
        if (expected == RegistrationResult.REJECTED) {
            assertEquals(List.of("REJECTED:p:AGE_OUT_OF_RANGE"), course.getAuditLog());
        }
    }

    @ParameterizedTest(name = "scholarship {0}% -> {1}")
    @CsvSource({
            "-1,  REJECTED",
            "0,   PAYMENT_REQUIRED",
            "1,   PAYMENT_REQUIRED",
            "99,  PAYMENT_REQUIRED",
            "100, PAYMENT_REQUIRED",
            "101, REJECTED"
    })
    void scholarshipPercentBoundaries(int percent, RegistrationResult expected) {
        CourseEnrollment course = new CourseEnrollment(10, 1000, false);
        ScholarshipParticipant s = new ScholarshipParticipant("s", 20, 0, false, false, percent, false);
        assertEquals(expected, course.register(s, 0));
        if (expected == RegistrationResult.REJECTED) {
            assertEquals(List.of("REJECTED:s:INVALID_SCHOLARSHIP"), course.getAuditLog());
        }
    }

    static Stream<Arguments> invalidParticipants() {
        return Stream.of(
                Arguments.of("empty id", new Participant("", 20, 0, false, false), false, "EMPTY_ID"),
                Arguments.of("whitespace id", new Participant("   ", 20, 0, false, false), false, "EMPTY_ID"),
                Arguments.of("age 15", new Participant("a15", 15, 0, false, false), false, "AGE_OUT_OF_RANGE"),
                Arguments.of("age 101", new Participant("a101", 101, 0, false, false), false, "AGE_OUT_OF_RANGE"),
                Arguments.of("negative age", new Participant("aNeg", -1, 0, false, false), false, "AGE_OUT_OF_RANGE"),
                Arguments.of("blacklisted", new Participant("bl", 30, 0, true, false), false, "BLACKLISTED"),
                Arguments.of("completed -1", new Participant("h1", 30, -1, false, false), false, "INVALID_HISTORY"),
                Arguments.of("completed MIN", new Participant("h2", 30, Integer.MIN_VALUE, false, false), false,
                        "INVALID_HISTORY"),
                Arguments.of("advanced, no placement", new Participant("pr", 30, 0, false, false), true,
                        "PREREQUISITE"),
                Arguments.of("advanced scholarship, no placement, no waiver",
                        new ScholarshipParticipant("spr", 30, 0, false, false, 10, false), true, "PREREQUISITE"),
                Arguments.of("scholarship -1%",
                        new ScholarshipParticipant("sNeg", 30, 0, false, false, -1, false), false,
                        "INVALID_SCHOLARSHIP"),
                Arguments.of("scholarship 101%",
                        new ScholarshipParticipant("sBig", 30, 0, false, false, 101, false), false,
                        "INVALID_SCHOLARSHIP"),
                // precedence of the validation chain
                Arguments.of("empty id beats every other fault", new Participant("", 10, -1, true, false), true,
                        "EMPTY_ID"),
                Arguments.of("age beats blacklist", new Participant("o1", 10, -1, true, false), true,
                        "AGE_OUT_OF_RANGE"),
                Arguments.of("blacklist beats history", new Participant("o2", 30, -1, true, false), true,
                        "BLACKLISTED"),
                Arguments.of("history beats prerequisite", new Participant("o3", 30, -1, false, false), true,
                        "INVALID_HISTORY"),
                Arguments.of("prerequisite beats scholarship range",
                        new ScholarshipParticipant("o4", 30, 0, false, false, 500, false), true, "PREREQUISITE")
        );
    }

    @ParameterizedTest(name = "{0} -> {3}")
    @MethodSource("invalidParticipants")
    void invalidParticipantIsRejectedWithReasonCode(String label, Participant participant,
                                                    boolean advancedCourse, String reason) {
        CourseEnrollment course = new CourseEnrollment(10, 1000, advancedCourse);

        assertEquals(RegistrationResult.REJECTED, course.register(participant, 7));
        assertEquals(Status.REJECTED, course.getStatus(participant.getId()));
        assertEquals(0L, course.getPayableAmount(participant.getId()));
        assertEquals(0, course.getFailedAttempts(participant.getId()));
        assertEquals(List.of("REJECTED:" + participant.getId() + ":" + reason), course.getAuditLog());
        assertTrue(course.getWaitlistSnapshot().isEmpty());
    }

    static Stream<Arguments> validParticipants() {
        return Stream.of(
                Arguments.of("age 16 (lower bound)", new Participant("v16", 16, 0, false, false), false),
                Arguments.of("age 100 (upper bound)", new Participant("v100", 100, 0, false, false), false),
                Arguments.of("completed 0 (lower bound)", new Participant("vc0", 30, 0, false, false), false),
                Arguments.of("basic course ignores missing placement", new Participant("vb", 30, 0, false, false),
                        false),
                Arguments.of("advanced with placement", new Participant("vp", 30, 1, false, true), true),
                Arguments.of("advanced scholarship with waiver only",
                        new ScholarshipParticipant("vw", 30, 0, false, false, 0, true), true),
                Arguments.of("scholarship 0%", new ScholarshipParticipant("vs0", 30, 0, false, false, 0, false),
                        false),
                Arguments.of("scholarship 100%", new ScholarshipParticipant("vs100", 30, 0, false, false, 100, false),
                        false)
        );
    }

    @ParameterizedTest(name = "{0} -> PAYMENT_REQUIRED")
    @MethodSource("validParticipants")
    void validParticipantRequiresPayment(String label, Participant participant, boolean advancedCourse) {
        CourseEnrollment course = new CourseEnrollment(10, 1000, advancedCourse);
        String id = participant.getId();

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(participant, 42));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(id));
        assertEquals(course.calculatePayableAmount(participant), course.getPayableAmount(id));
        assertEquals(0, course.getFailedAttempts(id));
        assertEquals(0L, course.getLockedUntil(id));
        assertEquals(List.of("PAYMENT_REQUIRED:" + id + ":" + course.getPayableAmount(id) + ":42"),
                course.getAuditLog());
    }

    @Test
    @DisplayName("rejected participants occupy neither a seat nor a wait-list slot")
    void rejectedParticipantDoesNotConsumeCapacity() {
        CourseEnrollment course = new CourseEnrollment(1, 1000, false);

        assertEquals(RegistrationResult.REJECTED, course.register(new Participant("kid", 10, 0, false, false), 0));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant("adult", 20, 0, false, false), 0));
        assertEquals(RegistrationResult.WAITLISTED, course.register(new Participant("late", 20, 0, false, false), 0));
        // validation happens before the capacity check, so a full course still rejects
        assertEquals(RegistrationResult.REJECTED, course.register(new Participant("bad", 20, 0, true, false), 0));
        assertEquals(List.of("late"), course.getWaitlistSnapshot());
    }

    @Test
    @DisplayName("same (trimmed) id is ALREADY_PROCESSED and leaves state untouched")
    void duplicateIdIsAlreadyProcessed() {
        CourseEnrollment course = new CourseEnrollment(5, 1000, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                course.register(new Participant("p1", 20, 0, false, false), 0));
        int auditSize = course.getAuditLog().size();

        assertEquals(RegistrationResult.ALREADY_PROCESSED,
                course.register(new Participant(" p1 ", 40, 5, false, true), 1));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus("p1"));
        assertEquals(950L, course.getPayableAmount("p1"));
        assertEquals(auditSize, course.getAuditLog().size());
    }

    @Test
    @DisplayName("a rejected id cannot register again, even with now-valid data")
    void rejectedIdIsAlreadyProcessed() {
        CourseEnrollment course = new CourseEnrollment(5, 1000, false);
        assertEquals(RegistrationResult.REJECTED, course.register(new Participant("p1", 15, 0, false, false), 0));
        assertEquals(RegistrationResult.ALREADY_PROCESSED,
                course.register(new Participant("p1", 16, 0, false, false), 1));
        assertEquals(Status.REJECTED, course.getStatus("p1"));
    }
}
