package edu.university.enrollment.exp;

import static org.junit.jupiter.api.Assertions.*;
import edu.university.enrollment.*;
import org.junit.jupiter.api.Test;

class BranchAdequateTest {
    CourseEnrollment basic = new CourseEnrollment(9, 1000, false), adv = new CourseEnrollment(9, 1000, true);
    @Test void validatePathsWithoutScholarshipPrerequisiteFailure() {
        basic.register(new Participant(" ", 20, 0, false, true), 0);
        basic.register(new Participant("a", 15, 0, false, true), 0);
        basic.register(new Participant("b", 101, 0, false, true), 0);
        basic.register(new Participant("c", 20, 0, true, true), 0);
        basic.register(new Participant("d", 20, -1, false, true), 0);
        adv.register(new Participant("e", 20, 0, false, false), 0);
        adv.register(new Participant("f", 20, 0, false, true), 0);
        adv.register(new ScholarshipParticipant("g", 20, 0, false, true, -1, false), 0);
        adv.register(new ScholarshipParticipant("h", 20, 0, false, true, 101, false), 0);
        adv.register(new ScholarshipParticipant("i", 20, 0, false, true, 50, false), 0);
        assertEquals(10, basic.getAuditLog().size() + adv.getAuditLog().size());
    }
    @Test void scholarshipPrerequisiteUnitTests() {
        assertFalse(new ScholarshipParticipant("s", 20, 0, false, false, 0, false).satisfiesCoursePrerequisite(true));
        assertTrue(new ScholarshipParticipant("s", 20, 0, false, false, 0, true).satisfiesCoursePrerequisite(true));
        assertTrue(new ScholarshipParticipant("s", 20, 0, false, true, 0, false).satisfiesCoursePrerequisite(true));
    }
    @Test void loyaltyRowsFFFF_TFFF_TTTF_TTFT_TTFF() {
        assertEquals(950, basic.calculatePayableAmount(new Participant("r", 40, 0, false, false)));
        assertEquals(850, basic.calculatePayableAmount(new Participant("r", 40, 1, false, false)));
        assertEquals(750, basic.calculatePayableAmount(new Participant("r", 30, 1, false, true)));
        assertEquals(750, basic.calculatePayableAmount(new ScholarshipParticipant("r", 40, 1, false, true, 0, false)));
        assertEquals(850, basic.calculatePayableAmount(new Participant("r", 40, 1, false, true)));
    }
}
