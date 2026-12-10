I wrote these tests without compiling or running them, because the request said not to use tools. I worked out every expected value by hand from the code, so the suite should be checked once with `mvn test` / `gradle test`. Where the current behaviour looks like it might be a defect, the test asserts what the code actually does. Those tests have `_observedBehaviour` in their names, and each one is explained in the FSM notes at the end.

## 1. JUnit 5 test suite

```java
package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.Participant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Participant")
class ParticipantTest {

    @Test
    @DisplayName("constructor stores every field and trims the id")
    void constructorStoresFieldsAndTrimsId() {
        Participant p = new Participant("  p-1 \t", 25, 3, true, false);

        assertEquals("p-1", p.getId());
        assertEquals(25, p.getAge());
        assertEquals(3, p.getCompletedCourses());
        assertTrue(p.isBlacklisted());
        assertFalse(p.hasPassedPlacementTest());
    }

    @ParameterizedTest(name = "raw id \"{0}\" is trimmed to the empty string")
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    void whitespaceOnlyIdIsTrimmedToEmpty(String rawId) {
        assertEquals("", new Participant(rawId, 20, 0, false, false).getId());
    }

    @Test
    @DisplayName("null id is rejected with an NPE naming the field")
    void nullIdThrowsNullPointerException() {
        NullPointerException ex = assertThrows(NullPointerException.class,
                () -> new Participant(null, 20, 0, false, false));
        assertEquals("id", ex.getMessage());
    }

    @Test
    @DisplayName("constructor itself does not validate numeric fields")
    void constructorDoesNotValidateNumericFields() {
        Participant p = new Participant("x", -5, -1, false, false);
        assertEquals(-5, p.getAge());
        assertEquals(-1, p.getCompletedCourses());
    }

    @ParameterizedTest(name = "completedCourses={0} -> max discount {1}%")
    @CsvSource({
            "-2147483648, 5",
            "-1, 5",
            "0, 5",
            "1, 15",
            "2, 15",
            "2147483647, 15"
    })
    void maximumDiscountDependsOnCompletedCourses(int completedCourses, int expectedPercent) {
        Participant p = new Participant("p", 20, completedCourses, false, false);
        assertEquals(expectedPercent, p.getMaximumDiscountPercent());
    }

    @ParameterizedTest(name = "advanced={0}, placementPassed={1} -> prerequisite satisfied={2}")
    @CsvSource({
            "false, false, true",
            "false, true,  true",
            "true,  false, false",
            "true,  true,  true"
    })
    void prerequisiteTruthTable(boolean advancedCourse, boolean placementPassed, boolean expected) {
        Participant p = new Participant("p", 20, 0, false, placementPassed);
        assertEquals(expected, p.satisfiesCoursePrerequisite(advancedCourse));
    }
}
```

```java
package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ScholarshipParticipant")
class ScholarshipParticipantTest {

    @Test
    @DisplayName("is a Participant and exposes scholarship fields")
    void exposesInheritedAndOwnFields() {
        ScholarshipParticipant s = new ScholarshipParticipant(" s1 ", 22, 1, false, true, 40, true);

        assertInstanceOf(Participant.class, s);
        assertEquals("s1", s.getId());
        assertEquals(22, s.getAge());
        assertEquals(1, s.getCompletedCourses());
        assertFalse(s.isBlacklisted());
        assertTrue(s.hasPassedPlacementTest());
        assertEquals(40, s.getScholarshipPercent());
        assertTrue(s.hasPrerequisiteWaiver());
    }

    @Test
    @DisplayName("null id is still rejected by the superclass")
    void nullIdThrows() {
        assertThrows(NullPointerException.class,
                () -> new ScholarshipParticipant(null, 20, 0, false, false, 10, false));
    }

    @ParameterizedTest(name = "completed={0}, scholarship={1}% -> max discount {2}%")
    @CsvSource({
            "0, 0,   5",
            "0, 4,   5",
            "0, 5,   5",
            "0, 6,   6",
            "1, 14,  15",
            "1, 15,  15",
            "1, 16,  16",
            "0, 100, 100",
            "0, -10, 5",
            "0, 150, 150"
    })
    void maximumDiscountIsMaxOfRegularAndScholarship(int completed, int scholarshipPercent, int expected) {
        ScholarshipParticipant s = new ScholarshipParticipant("s", 20, completed, false, false,
                scholarshipPercent, false);
        assertEquals(expected, s.getMaximumDiscountPercent());
    }

    @ParameterizedTest(name = "advanced={0}, placement={1}, waiver={2} -> {3}")
    @CsvSource({
            "false, false, false, true",
            "false, false, true,  true",
            "true,  false, false, false",
            "true,  true,  false, true",
            "true,  false, true,  true",
            "true,  true,  true,  true"
    })
    void prerequisiteIsSatisfiedByPlacementOrWaiver(boolean advanced, boolean placement,
                                                    boolean waiver, boolean expected) {
        ScholarshipParticipant s = new ScholarshipParticipant("s", 20, 0, false, placement, 0, waiver);
        assertEquals(expected, s.satisfiesCoursePrerequisite(advanced));
    }

    @Test
    @DisplayName("overrides are dispatched through a Participant reference")
    void polymorphicDispatch() {
        Participant p = new ScholarshipParticipant("s", 20, 0, false, false, 60, true);
        assertEquals(60, p.getMaximumDiscountPercent());
        assertTrue(p.satisfiesCoursePrerequisite(true));
    }
}
```

```java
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
```

```java
package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("CourseEnrollment.calculatePayableAmount")
class PricingTest {

    private final CourseEnrollment course = new CourseEnrollment(10, 1000, false);

    private long price(Participant p) {
        return course.calculatePayableAmount(p);
    }

    @Test
    void nullParticipantThrows() {
        NullPointerException ex = assertThrows(NullPointerException.class,
                () -> course.calculatePayableAmount(null));
        assertEquals("participant", ex.getMessage());
    }

    @ParameterizedTest(name = "regular age={0}, completed={1}, placement={2} -> {3}")
    @CsvSource({
            "25,  0, false, 950",   // 5%
            "25,  0, true,  950",   // completed=0 -> no loyalty
            "30,  1, true,  750",   // 15% + 10% loyalty, age at upper bound
            "16,  1, true,  750",
            "31,  1, true,  850",   // age just above loyalty bound
            "25,  1, false, 850",   // no placement -> no loyalty
            "100, 7, true,  850",
            "30, -1, true,  950"    // invalid history still priced at 5% when called directly
    })
    void regularParticipantPricing(int age, int completed, boolean placement, long expected) {
        assertEquals(expected, price(new Participant("r", age, completed, false, placement)));
    }

    @ParameterizedTest(name = "scholarship age={0}, completed={1}, placement={2}, pct={3} -> {4}")
    @CsvSource({
            "31, 1, true,  0,   750",  // instanceof clause grants loyalty even with age > 30
            "31, 1, false, 0,   850",
            "40, 0, false, 20,  800",
            "40, 0, true,  20,  800",
            "40, 2, true,  50,  400",  // 50 + 10
            "25, 3, true,  85,  50",   // 85 + 10 = 95
            "25, 3, true,  90,  0",    // 90 + 10 = 100
            "25, 3, true,  95,  0",    // capped at 100
            "25, 0, false, 100, 0",
            "25, 0, false, 4,   950",  // below regular 5% -> 5% wins
            "25, 0, false, 5,   950",
            "25, 0, false, 6,   940",
            "25, 1, false, 15,  850",
            "25, 1, false, 16,  840",
            "25, 0, false, -10, 950",  // out-of-range values only reachable via direct call
            "25, 0, false, 150, 0"
    })
    void scholarshipParticipantPricing(int age, int completed, boolean placement, int pct, long expected) {
        assertEquals(expected, price(new ScholarshipParticipant("s", age, completed, false, placement, pct, false)));
    }

    @ParameterizedTest(name = "basePrice={0} at 5% -> {1} (integer division truncates the discount)")
    @CsvSource({
            "0,    0",
            "1,    1",
            "19,   19",
            "20,   19",
            "999,  950",
            "1000, 950",
            "1001, 951"
    })
    void discountIsTruncatedByIntegerDivision(long basePrice, long expected) {
        CourseEnrollment c = new CourseEnrollment(1, basePrice, false);
        assertEquals(expected, c.calculatePayableAmount(new Participant("r", 25, 0, false, false)));
    }

    @Test
    @DisplayName("course difficulty does not influence the price")
    void advancedFlagDoesNotAffectPrice() {
        CourseEnrollment advanced = new CourseEnrollment(1, 1000, true);
        Participant p = new Participant("r", 30, 1, false, true);
        assertEquals(price(p), advanced.calculatePayableAmount(p));
    }

    @Test
    @DisplayName("amount computed at registration is stored on the record")
    void registrationStoresComputedAmount() {
        ScholarshipParticipant s = new ScholarshipParticipant("s", 40, 2, false, true, 50, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, course.register(s, 0));
        assertEquals(400L, course.getPayableAmount("s"));
    }

    // ------------------------------------------------------------------
    // CACC for: completed>0 (a) && placement (b) && (age<=30 (c) || scholarship (d))
    // Each pair keeps the minor clauses fixed so that only the major clause flips the predicate,
    // and the base discount is identical on both sides so the 10-point difference isolates it.
    // ------------------------------------------------------------------

    @Test
    @DisplayName("CACC a: completedCourses>0 determines the predicate (b=T, c=T, d=T)")
    void caccCompletedCourses() {
        // scholarship 15% keeps the base discount at 15 for completed 0 and completed 1
        assertEquals(750L, price(new ScholarshipParticipant("a", 30, 1, false, true, 15, false)));
        assertEquals(850L, price(new ScholarshipParticipant("a", 30, 0, false, true, 15, false)));
    }

    @Test
    @DisplayName("CACC b: placementTestPassed determines the predicate (a=T, c=T, d=F)")
    void caccPlacement() {
        assertEquals(750L, price(new Participant("b", 30, 1, false, true)));
        assertEquals(850L, price(new Participant("b", 30, 1, false, false)));
    }

    @Test
    @DisplayName("CACC c: age<=30 determines the predicate (a=T, b=T, d=F)")
    void caccAge() {
        assertEquals(750L, price(new Participant("c", 30, 1, false, true)));
        assertEquals(850L, price(new Participant("c", 31, 1, false, true)));
    }

    @Test
    @DisplayName("CACC d: instanceof ScholarshipParticipant determines the predicate (a=T, b=T, c=F)")
    void caccScholarshipType() {
        assertEquals(750L, price(new ScholarshipParticipant("d", 31, 1, false, true, 0, false)));
        assertEquals(850L, price(new Participant("d", 31, 1, false, true)));
    }
}
```

```java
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
```

```java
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
```

```java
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
```

## 2. Equivalence Partitioning / Boundary Value Analysis table

| ID | Behaviour / input | Equivalence class | Valid? | Representative and boundary values | Expected result | Covered by |
|---|---|---|---|---|---|---|
| C1 | `CourseEnrollment` capacity | capacity ≤ 0 | Invalid | MIN, −1, **0** | `IllegalArgumentException("capacity must be positive")` | `RegistrationValidationTest.constructorRejectsNonPositiveCapacity` |
| C2 | capacity | capacity ≥ 1 | Valid | **1**, 2, 5 | Object created; `getCapacity()` returns the value | `constructorAcceptsLowerBoundaries`, `capacityBoundary` |
| C3 | basePrice | basePrice < 0 | Invalid | MIN, **−1** | `IllegalArgumentException("basePrice cannot be negative")` | `constructorRejectsNegativeBasePrice` |
| C4 | basePrice | basePrice ≥ 0 | Valid | **0**, 1, 1000 | Object created; price 0 when base is 0 | `constructorAcceptsLowerBoundaries`, `discountIsTruncatedByIntegerDivision` |
| P1 | Participant id | null | Invalid | null | `NullPointerException("id")` | `ParticipantTest.nullIdThrowsNullPointerException` |
| P2 | id | empty or whitespace only (empty after trim) | Invalid | "", " ", "\t\n" | REJECTED / `EMPTY_ID` | `whitespaceOnlyIdIsTrimmedToEmpty`, `invalidParticipantIsRejectedWithReasonCode` |
| P3 | id | non-blank, possibly padded | Valid | "p1", " p1 " | Trimmed; padded and unpadded ids are the same key | `constructorStoresFieldsAndTrimsId`, `duplicateIdIsAlreadyProcessed` |
| P4 | age | age < 16 | Invalid | MIN, −1, 0, **15** | REJECTED / `AGE_OUT_OF_RANGE` | `ageBoundaries` |
| P5 | age | 16 ≤ age ≤ 100 | Valid | **16**, 17, 50, 99, **100** | PAYMENT_REQUIRED | `ageBoundaries` |
| P6 | age | age > 100 | Invalid | **101**, MAX | REJECTED / `AGE_OUT_OF_RANGE` | `ageBoundaries` |
| P7 | blacklisted | true | Invalid | true | REJECTED / `BLACKLISTED` | `invalidParticipants` |
| P8 | completedCourses | < 0 | Invalid | MIN, **−1** | REJECTED / `INVALID_HISTORY` | `invalidParticipants` |
| P9 | completedCourses | = 0 | Valid | **0** | Base max discount 5%; no loyalty | `maximumDiscountDependsOnCompletedCourses`, `regularParticipantPricing` |
| P10 | completedCourses | ≥ 1 | Valid | **1**, 2, MAX | Base max discount 15%; loyalty possible | same |
| P11 | Prerequisite (regular) | basic course | Valid | placement T/F | Satisfied | `prerequisiteTruthTable` |
| P12 | Prerequisite (regular) | advanced course without placement | Invalid | advanced=T, placement=F | REJECTED / `PREREQUISITE` | `prerequisiteTruthTable`, `invalidParticipants` |
| P13 | Prerequisite (scholarship) | advanced course, placement or waiver | Valid | (T,F,T), (T,T,F), (T,T,T) | Satisfied | `ScholarshipParticipantTest.prerequisiteIsSatisfiedByPlacementOrWaiver` |
| S1 | scholarshipPercent (registration) | < 0 | Invalid | **−1** | REJECTED / `INVALID_SCHOLARSHIP` | `scholarshipPercentBoundaries` |
| S2 | scholarshipPercent | 0 – 100 | Valid | **0**, 1, 99, **100** | PAYMENT_REQUIRED | `scholarshipPercentBoundaries` |
| S3 | scholarshipPercent | > 100 | Invalid | **101**, 500 | REJECTED / `INVALID_SCHOLARSHIP` | `scholarshipPercentBoundaries` |
| S4 | scholarshipPercent vs base max discount | pct < base / pct = base / pct > base | Valid | 4/**5**/6 (completed=0), 14/**15**/16 (completed≥1) | Larger value wins | `maximumDiscountIsMaxOfRegularAndScholarship`, `scholarshipParticipantPricing` |
| V1 | Validation order | several faults at once | Invalid | e.g. "" + age 10 + blacklisted | First failing check wins: id > age > blacklist > history > prerequisite > scholarship | `invalidParticipants` (precedence rows) |
| D1 | Loyalty: age clause | age ≤ 30 / age > 30 | Valid | **30** / **31** | +10% / no bonus (regular) | `caccAge`, `regularParticipantPricing` |
| D2 | Loyalty: other clauses | completed>0, placement, ScholarshipParticipant | Valid | each flipped alone (CACC pairs) | 750 vs 850 at base 1000 | `caccCompletedCourses`, `caccPlacement`, `caccScholarshipType` |
| D3 | Discount cap | total discount < 100 / = 100 / > 100 | Valid | 85+10=95, 90+10=100, 95+10→100, 150→100 | 50, 0, 0, 0 | `scholarshipParticipantPricing` |
| D4 | Integer-division rounding | discount amount < 1 / ≥ 1 | Valid | base **19**/**20**, 999, 1001 | 19/19, 950, 951 | `discountIsTruncatedByIntegerDivision` |
| R1 | Occupancy at registration | active < capacity | Valid | active = capacity − 1 | PAYMENT_REQUIRED | `capacityBoundary` |
| R2 | Occupancy | active = capacity (PENDING, ENROLLED, LOCKED all count) | Valid | active = capacity | WAITLISTED; enqueued FIFO | `capacityBoundary`, `enrolledParticipantOccupiesSeat`, `lockedParticipantKeepsSeat` |
| R3 | Duplicate id | id already has a record (any status) | Invalid | pending, waitlisted, rejected, cancelled | ALREADY_PROCESSED; no state change | `duplicateIdIsAlreadyProcessed`, `rejectedIdIsAlreadyProcessed`, `cancelledIdCannotRegisterAgain` |
| Y1 | `pay` participantId | unknown or null | Invalid | "ghost", null | NOT_PAYABLE | `unknownOrNullIdIsNotPayable` |
| Y2 | `pay` status | ENROLLED, WAITLISTED, REJECTED, CANCELLED | Invalid | one of each | NOT_PAYABLE; no audit entry | `enrolledIsNotPayable`, `waitlistedIsNotPayable`, … |
| Y3 | `pay` accepted on PENDING | accepted = true | Valid | true | PAID → ENROLLED, counter reset to 0 | `acceptedPaymentEnrolls`, `successAfterFailuresResetsCounter` |
| Y4 | Failed-attempt count | 1–2 (< 3) / **3** (= 3) | Valid | 1, 2, 3 | FAILED / LOCKED (until now + 15) | `firstAndSecondFailuresStayPending`, `thirdFailureLocks` |
| Y5 | now vs lockedUntil | now < lockedUntil | Valid | 0, 100, **114** (until 115) | LOCKED; nothing changes | `payBeforeLockExpiryIsRefused` |
| Y6 | now vs lockedUntil | now ≥ lockedUntil | Valid | **115**, 116, 10000 | Unlock, then PAID or (if declined) relock | `payAtOrAfterLockExpiryUnlocksAndPays`, `failureAfterExpiryRelocksImmediately_observedBehaviour` |
| X1 | `cancel` status | ENROLLED | Valid | – | REFUNDED and wait-list head promoted (or nobody if the list is empty) | `refundPromotesHead`, `refundWithEmptyWaitlistPromotesNobody` |
| X2 | `cancel` status | PENDING_PAYMENT, WAITLISTED | Valid | – | CANCELLED (removed from wait-list; no promotion) | `cancelWaitlisted`, `cancelPendingDoesNotPromote_observedBehaviour` |
| X3 | `cancel` status / id | LOCKED, CANCELLED, REJECTED, unknown, null | Invalid | – | NOT_CANCELLABLE | `lockedParticipantCannotCancel`, `secondCancelIsNotCancellable`, … |

## 3. Initial FSM model of the enrollment lifecycle (one participant record)

**States**

| State | Meaning | Takes a seat? | Final? |
|---|---|---|---|
| ∅ (NONE) | No record for this id (implicit start state) | No | – |
| PENDING_PAYMENT | Accepted and waiting for payment | Yes | No |
| LOCKED | 3 or more failed payments; locked until `lockedUntil` | Yes | No |
| ENROLLED | Paid | Yes | No (only `cancel` leaves it) |
| WAITLISTED | Valid but the course was full; in the FIFO queue | No | No |
| CANCELLED | Cancelled or refunded | No | Yes |
| REJECTED | Failed validation | No | Yes |
| NEW | Declared in the enum but never assigned | – | Unreachable |

**Events:** `register(p, now)`, `pay(id, accepted, now)`, `cancel(id)`, plus the internal event `promote`, which fires when *another* ENROLLED participant is refunded. Time matters only as the `now` argument of `pay`: lock expiry is checked lazily, so nothing happens on its own when the lock runs out.

**Transitions**

| # | From | Event [guard] | To | Output / action |
|---|---|---|---|---|
| T1 | ∅ | register [validation fails] | REJECTED | `REJECTED`; audit `REJECTED:id:REASON`; amount 0 |
| T2 | ∅ | register [valid ∧ active < capacity] | PENDING_PAYMENT | `PAYMENT_REQUIRED`; amount computed |
| T3 | ∅ | register [valid ∧ active ≥ capacity] | WAITLISTED | `WAITLISTED`; appended to the queue |
| T4 | any record state | register [same trimmed id] | (unchanged) | `ALREADY_PROCESSED` |
| T5 | PENDING_PAYMENT | pay(true) | ENROLLED | `PAID`; failedAttempts = 0 |
| T6 | PENDING_PAYMENT | pay(false) [failedAttempts + 1 < 3] | PENDING_PAYMENT | `FAILED`; failedAttempts++ |
| T7 | PENDING_PAYMENT | pay(false) [failedAttempts + 1 ≥ 3] | LOCKED | `LOCKED`; lockedUntil = now + 15 |
| T8 | LOCKED | pay(any) [now < lockedUntil] | LOCKED | `LOCKED`; nothing changes |
| T9 | LOCKED | pay(true) [now ≥ lockedUntil] | ENROLLED | `UNLOCKED` then `PAID`; failedAttempts = 0 |
| T10 | LOCKED | pay(false) [now ≥ lockedUntil] | LOCKED | `UNLOCKED`; failedAttempts++ (≥ 4); new lockedUntil = now + 15 |
| T11 | ENROLLED | cancel | CANCELLED | `REFUNDED`; fires `promote` on the wait-list head |
| T12 | PENDING_PAYMENT | cancel | CANCELLED | `CANCELLED`; no promotion |
| T13 | WAITLISTED | cancel | CANCELLED | `CANCELLED`; removed from the queue |
| T14 | WAITLISTED | promote [is queue head] | PENDING_PAYMENT | `PROMOTED`; amount kept from registration |
| T15 | ENROLLED, WAITLISTED, CANCELLED, REJECTED, ∅ | pay | (unchanged) | `NOT_PAYABLE` |
| T16 | LOCKED, CANCELLED, REJECTED, ∅ | cancel | (unchanged) | `NOT_CANCELLABLE` |

```mermaid
stateDiagram-v2
    [*] --> REJECTED: register [invalid]
    [*] --> PENDING_PAYMENT: register [valid, seat free]
    [*] --> WAITLISTED: register [valid, full]
    PENDING_PAYMENT --> ENROLLED: pay(true)
    PENDING_PAYMENT --> PENDING_PAYMENT: pay(false) [attempts<3]
    PENDING_PAYMENT --> LOCKED: pay(false) [attempts reaches 3]
    LOCKED --> LOCKED: pay [now<lockedUntil] / pay(false) [expired]
    LOCKED --> ENROLLED: pay(true) [now>=lockedUntil]
    WAITLISTED --> PENDING_PAYMENT: promote (other ENROLLED refunded)
    ENROLLED --> CANCELLED: cancel / REFUNDED + promote
    PENDING_PAYMENT --> CANCELLED: cancel
    WAITLISTED --> CANCELLED: cancel
    CANCELLED --> [*]
    REJECTED --> [*]
```

**Things to check with the course staff (the suite locks in today's behaviour):**
1. **T10:** `failedAttempts` is not reset when a lock expires, so the participant gets only one retry before being locked again (`failureAfterExpiryRelocksImmediately_observedBehaviour`).
2. **T12:** Cancelling a PENDING_PAYMENT record frees a seat but does not promote anyone. A new registrant then gets the seat ahead of the people already wait-listed (`cancelPendingDoesNotPromote_observedBehaviour`).
3. **T16:** A LOCKED participant cannot cancel, so they keep the seat at least until the lock expires and they call `pay`.
4. **State NEW** is never used, and `lockedUntil` is never cleared after unlocking.
5. **Not tested:** `basePrice * discount` can overflow `long` for prices above about `Long.MAX_VALUE / 100`.
6. **Not tested:** the branch in `promoteNextWaitlisted` that skips non-WAITLISTED ids appears unreachable, because `cancel` always removes the id from the queue.