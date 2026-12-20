package lhm.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import lhm.app.SeedData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The state machine and structure of TreatmentCourse (Pending to Active or Cancelled). */
class TreatmentCourseTest {

    private SeedData seed;
    private TreatmentCourse course;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
        course = new TreatmentCourse("TC-T1", seed.dan, null, LocalDate.of(2026, 12, 1));
    }

    @Test
    @DisplayName("A new course is Pending, with no items, no contact practitioner and no estimate")
    void initialState() {
        assertAll(
                () -> assertEquals(TreatmentCourse.PENDING, course.getStatus()),
                () -> assertTrue(course.getItems().isEmpty()),
                () -> assertNull(course.getContactPractitioner()),
                () -> assertNull(course.getEstimate()),
                () -> assertEquals(0, course.getPlannedDuration()),
                () -> assertTrue(seed.dan.getCourses().contains(course)));
    }

    @Test
    @DisplayName("calculateItemTotal() totals a mixed list of items without knowing their types")
    void polymorphicTotal() {
        course.addItem(SeedData.kneeArthroscopy());
        course.addItem(SeedData.orthopaedicConsultation());
        course.addItem(SeedData.ibuprofen());
        course.addItem(SeedData.dischargeReport());
        course.addItem(SeedData.repeatPrescription());
        assertEquals(1500.0 + 180.0 + 9.0 + 25.0 + 17.0, course.calculateItemTotal(), 0.0001);
    }

    @Test
    @DisplayName("activate() moves Pending to Active")
    void activate() {
        course.activate();
        assertEquals(TreatmentCourse.ACTIVE, course.getStatus());
    }

    @Test
    @DisplayName("cancel() moves Pending to Cancelled")
    void cancel() {
        course.cancel();
        assertEquals(TreatmentCourse.CANCELLED, course.getStatus());
    }

    @Test
    @DisplayName("A cancelled course cannot be activated, and an active course cannot be cancelled or changed")
    void invalidTransitions() {
        TreatmentCourse active = new TreatmentCourse("TC-T2", seed.dan, null, LocalDate.of(2026, 12, 1));
        active.activate();
        course.cancel();
        assertAll(
                () -> assertThrows(IllegalStateException.class, course::activate),
                () -> assertThrows(IllegalStateException.class, course::cancel),
                () -> assertThrows(IllegalStateException.class, active::cancel),
                () -> assertThrows(IllegalStateException.class, active::activate),
                () -> assertThrows(IllegalStateException.class, () -> active.addItem(SeedData.ibuprofen())),
                () -> assertThrows(IllegalStateException.class, () -> course.setPlannedDuration(5)));
    }

    @Test
    @DisplayName("addItem(null) and setContactPractitioner(null) are rejected")
    void nullArguments() {
        assertThrows(IllegalArgumentException.class, () -> course.addItem(null));
        assertThrows(IllegalArgumentException.class, () -> course.setContactPractitioner(null));
        assertThrows(IllegalArgumentException.class, () -> course.setEstimate(null));
        assertThrows(IllegalArgumentException.class, () -> course.addPayment(null));
    }

    @Test
    @DisplayName("The planned duration can be set and changed, but not made negative")
    void plannedDuration() {
        course.setPlannedDuration(14);
        course.setPlannedDuration(21);
        assertEquals(21, course.getPlannedDuration());
        assertThrows(IllegalArgumentException.class, () -> course.setPlannedDuration(-1));
    }

    @Test
    @DisplayName("An appointment opens at most one course (multiplicity 0..1)")
    void appointmentOpensOneCourse() {
        Appointment a = new Appointment("APT-T", seed.dan, LocalDate.of(2026, 12, 1), Appointment.ONLINE);
        TreatmentCourse first = new TreatmentCourse("TC-A", seed.dan, a, LocalDate.of(2026, 12, 1));
        assertSame(first, a.getCourse());
        assertThrows(IllegalStateException.class, () -> new TreatmentCourse("TC-B", seed.dan, a, LocalDate.of(2026, 12, 1)));
    }

    @Test
    @DisplayName("Involvement is an association class; a practitioner is involved once per course")
    void involvements() {
        Involvement contact = course.addInvolvement(seed.drHale, "Contact practitioner");
        course.addInvolvement(seed.drKhan, "Consultant");
        assertAll(
                () -> assertEquals("Contact practitioner", contact.getRole()),
                () -> assertSame(course, contact.getCourse()),
                () -> assertEquals(2, course.getInvolvements().size()),
                () -> assertThrows(IllegalArgumentException.class, () -> course.addInvolvement(seed.drHale, "again")));
    }

    @Test
    @DisplayName("An agreed estimate cannot be replaced; an unagreed one can")
    void estimateReplacement() {
        CostEstimate first = new CostEstimate("E1", 1, 0, 0);
        course.setEstimate(first);
        course.setEstimate(new CostEstimate("E2", 2, 0, 0));
        course.getEstimate().markAgreed();
        assertThrows(IllegalStateException.class, () -> course.setEstimate(first));
    }

    @Test
    @DisplayName("The items list is a read-only view (encapsulation)")
    void itemsReadOnly() {
        assertThrows(UnsupportedOperationException.class, () -> course.getItems().add(SeedData.ibuprofen()));
    }
}
