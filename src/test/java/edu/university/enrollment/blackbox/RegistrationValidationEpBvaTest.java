package edu.university.enrollment.blackbox;

import static edu.university.enrollment.blackbox.Fixtures.regular;
import static edu.university.enrollment.blackbox.Fixtures.scholar;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RegistrationValidationEpBvaTest {

    private final CourseEnrollment course = new CourseEnrollment(5, 1000, false);
    private final CourseEnrollment advancedCourse = new CourseEnrollment(5, 1000, true);

    private static void assertRejected(CourseEnrollment course, Participant p, String reason) {
        assertEquals(RegistrationResult.REJECTED, course.register(p, 7));
        assertEquals(Status.REJECTED, course.getStatus(p.getId()));
        assertEquals(0, course.getPayableAmount(p.getId()));
        assertEquals(List.of("REJECTED:" + p.getId() + ":" + reason), course.getAuditLog());
    }

    private static void assertAccepted(CourseEnrollment course, Participant p) {
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(p, 7));
        assertEquals(Status.PENDING_PAYMENT, course.getStatus(p.getId()));
    }

    @ParameterizedTest(name = "age {0} (invalid partition) -> AGE_OUT_OF_RANGE")
    @ValueSource(ints = {Integer.MIN_VALUE, 0, 15, 101, Integer.MAX_VALUE})
    void ageOutsideSixteenToHundredIsRejected(int age) {
        assertRejected(course, regular("a", age, 0, false, true), "AGE_OUT_OF_RANGE");
    }

    @ParameterizedTest(name = "age {0} (valid partition) -> PAYMENT_REQUIRED")
    @ValueSource(ints = {16, 17, 58, 99, 100})
    void ageFromSixteenToHundredIsAccepted(int age) {
        assertAccepted(course, regular("a", age, 0, false, true));
    }

    @ParameterizedTest(name = "id \"{0}\" -> EMPTY_ID")
    @ValueSource(strings = {"", " ", "   ", "\t"})
    void blankIdIsRejected(String id) {
        assertRejected(course, regular(id, 25, 0, false, true), "EMPTY_ID");
    }

    @Test
    void idIsTrimmedSoPaddedIdsAreTheSameParticipant() {
        assertAccepted(course, regular(" a ", 25, 0, false, true));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, course.register(regular("a"), 8));
        assertEquals(1, course.getAuditLog().size());
    }

    @Test
    void nullIdAndNullParticipantAreInvalidInputs() {
        assertThrows(NullPointerException.class, () -> regular(null, 25, 0, false, true));
        assertThrows(NullPointerException.class, () -> course.register(null, 0));
    }

    @Test
    void blacklistedParticipantIsRejected() {
        assertRejected(course, regular("a", 25, 0, true, true), "BLACKLISTED");
    }

    @ParameterizedTest(name = "completedCourses {0} -> {1}")
    @CsvSource({"-2147483648, REJECTED", "-1, REJECTED", "0, PAYMENT_REQUIRED", "1, PAYMENT_REQUIRED"})
    void completedCoursesBoundaryAtZero(int completed, RegistrationResult expected) {
        Participant p = regular("a", 25, completed, false, true);
        if (expected == RegistrationResult.REJECTED) assertRejected(course, p, "INVALID_HISTORY");
        else assertAccepted(course, p);
    }

    @ParameterizedTest(name = "advanced={0} scholarship={1} placement={2} waiver={3} -> {4}")
    @CsvSource({
            "false, false, false, false, PAYMENT_REQUIRED",
            "false, true,  false, false, PAYMENT_REQUIRED",
            "true,  false, true,  false, PAYMENT_REQUIRED",
            "true,  false, false, false, REJECTED",
            "true,  true,  true,  false, PAYMENT_REQUIRED",
            "true,  true,  false, true,  PAYMENT_REQUIRED",
            "true,  true,  false, false, REJECTED"
    })
    void prerequisiteDependsOnCourseLevelAndParticipantSubclass(boolean advanced, boolean scholarship,
                                                                boolean placement, boolean waiver,
                                                                RegistrationResult expected) {
        CourseEnrollment target = advanced ? advancedCourse : course;
        Participant p = scholarship ? scholar("a", 25, 0, placement, 10, waiver)
                : regular("a", 25, 0, false, placement);
        if (expected == RegistrationResult.REJECTED) assertRejected(target, p, "PREREQUISITE");
        else assertAccepted(target, p);
    }

    @ParameterizedTest(name = "scholarshipPercent {0} -> INVALID_SCHOLARSHIP")
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 101, Integer.MAX_VALUE})
    void scholarshipPercentOutsideZeroToHundredIsRejected(int percent) {
        assertRejected(course, scholar("a", 25, 0, true, percent, false), "INVALID_SCHOLARSHIP");
    }

    @ParameterizedTest(name = "scholarshipPercent {0} is accepted")
    @ValueSource(ints = {0, 1, 50, 99, 100})
    void scholarshipPercentFromZeroToHundredIsAccepted(int percent) {
        assertAccepted(course, scholar("a", 25, 0, true, percent, false));
    }

    @ParameterizedTest(name = "several invalid inputs report the first failing rule: {4}")
    @CsvSource({
            "'', 15, true, -1, EMPTY_ID",
            "a, 101, true, -1, AGE_OUT_OF_RANGE",
            "a, 30, true, -1, BLACKLISTED"
    })
    void validationRulesAreCheckedInOrder(String id, int age, boolean blacklisted, int completed, String reason) {
        assertRejected(advancedCourse, regular(id, age, completed, blacklisted, false), reason);
    }

    @Test
    void invalidHistoryIsReportedBeforeMissingPrerequisite() {
        assertRejected(advancedCourse, regular("a", 30, -1, false, false), "INVALID_HISTORY");
    }

    @Test
    void missingPrerequisiteIsReportedBeforeInvalidScholarship() {
        assertRejected(advancedCourse, scholar("a", 30, 0, false, 101, false), "PREREQUISITE");
    }
}
