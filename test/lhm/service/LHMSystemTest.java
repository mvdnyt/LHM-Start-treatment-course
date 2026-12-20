package lhm.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import lhm.app.SeedData;
import lhm.model.Allergy;
import lhm.model.Appointment;
import lhm.model.CostEstimate;
import lhm.model.Patient;
import lhm.model.Payment;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.ocl.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** One or more tests for each of the 14 LHMSystem operations, including violated OCL preconditions. */
class LHMSystemTest {

    private SeedData seed;
    private LHMSystem system;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
        system = seed.system;
    }

    // ---- helpers that bring a course to a given point of the scenario
    private TreatmentCourse started(Patient p) {
        Appointment a = system.requestAppointment(p.getPersonId(), Appointment.WALK_IN);
        return system.startCourse(a.getAppointmentId());
    }
    private TreatmentCourse allocated(Patient p) {
        TreatmentCourse c = started(p);
        system.allocatePractitioner(c.getCourseId());
        return c;
    }
    private TreatmentCourse withItems(Patient p) {
        TreatmentCourse c = allocated(p);
        system.addTreatmentItem(c.getCourseId(), SeedData.kneeArthroscopy());
        system.addTreatmentItem(c.getCourseId(), SeedData.orthopaedicConsultation());
        system.addTreatmentItem(c.getCourseId(), SeedData.ibuprofen());
        system.setPlannedDuration(c.getCourseId(), 14);
        return c;
    }
    private TreatmentCourse agreed(Patient p) {
        TreatmentCourse c = withItems(p);
        system.estimateCost(c.getCourseId());
        system.recordPatientDecision(c.getCourseId(), true);
        return c;
    }
    private void violates(String constraint, org.junit.jupiter.api.function.Executable action) {
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class, action);
        assertEquals(constraint, e.getConstraint());
    }

    @Test
    @DisplayName("registerPatient creates a patient with an id and a medical record")
    void registerPatient() {
        Patient p = system.registerPatient("Frank Weber", "frank@example.com");
        assertAll(
                () -> assertEquals("PAT-006", p.getPersonId()),
                () -> assertSame(p, system.findPatient("PAT-006")),
                () -> assertNotNull(p.getMedicalRecord()),
                () -> assertEquals(6, system.getPatients().size()),
                () -> assertThrows(IllegalArgumentException.class, () -> system.registerPatient(" ", "x@example.com")));
    }

    @Test
    @DisplayName("requestAppointment records the request; bad patient or channel violates a precondition")
    void requestAppointment() {
        Appointment a = system.requestAppointment(seed.dan.getPersonId(), Appointment.ONLINE);
        assertAll(
                () -> assertEquals(Appointment.ONLINE, a.getChannel()),
                () -> assertEquals(SeedData.TODAY, a.getRequestDate()),
                () -> assertTrue(seed.dan.getAppointments().contains(a)));
        violates("LHMSystem::requestAppointment pre PatientExists", () -> system.requestAppointment("PAT-999", "On-line"));
        violates("LHMSystem::requestAppointment pre ValidChannel", () -> system.requestAppointment("PAT-004", "Fax"));
    }

    @Test
    @DisplayName("startCourse creates a Pending course; an unknown or already used appointment is rejected")
    void startCourse() {
        Appointment a = system.requestAppointment(seed.dan.getPersonId(), Appointment.WALK_IN);
        TreatmentCourse c = system.startCourse(a.getAppointmentId());
        assertAll(
                () -> assertEquals(TreatmentCourse.PENDING, c.getStatus()),
                () -> assertSame(c, a.getCourse()),
                () -> assertTrue(system.getCourses().contains(c)));
        violates("LHMSystem::startCourse pre AppointmentExists", () -> system.startCourse("APT-999"));
        violates("LHMSystem::startCourse pre AppointmentHasNoCourse", () -> system.startCourse(a.getAppointmentId()));
    }

    @Test
    @DisplayName("allocatePractitioner picks the first available practitioner and records the involvement")
    void allocatePractitioner() {
        seed.drHale.setAvailable(false);
        TreatmentCourse c = started(seed.dan);
        Practitioner p = system.allocatePractitioner(c.getCourseId());
        assertAll(
                () -> assertSame(seed.drKhan, p, "Dr Hale is unavailable, so Dr Khan is chosen"),
                () -> assertSame(p, c.getContactPractitioner()),
                () -> assertEquals(1, c.getInvolvements().size()),
                () -> assertEquals(TreatmentCourse.PENDING, c.getStatus()));
        violates("LHMSystem::allocatePractitioner pre NoContactYet", () -> system.allocatePractitioner(c.getCourseId()));
    }

    @Test
    @DisplayName("Flow 4a: with nobody available the patient is notified, the course is cancelled and null is returned")
    void noPractitionerAvailable() {
        seed.drHale.setAvailable(false);
        seed.drKhan.setAvailable(false);
        TreatmentCourse c = started(seed.dan);
        assertAll(
                () -> assertNull(system.allocatePractitioner(c.getCourseId())),
                () -> assertEquals(TreatmentCourse.CANCELLED, c.getStatus()),
                () -> assertEquals(1, seed.dan.getNotifications().size()),
                () -> assertNotNull(seed.dan.getNotifications().get(0).getSentDate()));
    }

    @Test
    @DisplayName("retrieveHistory returns earlier courses by category and interval")
    void retrieveHistory() {
        String alice = seed.alice.getPersonId();
        LocalDate from = LocalDate.of(2024, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 1);
        assertAll(
                () -> assertEquals(2, system.retrieveHistory(alice, null, from, to).size()),
                () -> assertEquals(1, system.retrieveHistory(alice, TreatmentItem.CAT_OPERATIONS, from, to).size()),
                () -> assertEquals(0, system.retrieveHistory(seed.dan.getPersonId(), null, from, to).size()));
        violates("LHMSystem::retrieveHistory pre PatientExists", () -> system.retrieveHistory("PAT-999", null, from, to));
    }

    @Test
    @DisplayName("analyseAllergies returns the patient's recorded allergies")
    void analyseAllergies() {
        List<Allergy> allergies = system.analyseAllergies(started(seed.alice).getCourseId());
        assertEquals(1, allergies.size());
        assertEquals("Penicillin", allergies.get(0).getSubstance());
        assertTrue(system.analyseAllergies(started(seed.dan).getCourseId()).isEmpty());
        violates("LHMSystem::analyseAllergies pre CourseExists", () -> system.analyseAllergies("TC-999"));
    }

    @Test
    @DisplayName("addTreatmentItem adds an item; an allergy conflict violates pre NoAllergyConflict")
    void addTreatmentItem() {
        TreatmentCourse c = allocated(seed.alice);
        system.addTreatmentItem(c.getCourseId(), SeedData.ibuprofen());
        assertEquals(1, c.getItems().size());
        violates("LHMSystem::addTreatmentItem pre NoAllergyConflict",
                () -> system.addTreatmentItem(c.getCourseId(), SeedData.penicillin()));
        violates("LHMSystem::addTreatmentItem pre ItemNotNull", () -> system.addTreatmentItem(c.getCourseId(), null));
        assertEquals(1, c.getItems().size(), "a rejected item leaves the course unchanged");
    }

    @Test
    @DisplayName("addTreatmentItem is refused once the course is no longer Pending")
    void addItemToCancelledCourse() {
        TreatmentCourse c = allocated(seed.dan);
        system.cancelCourse(c.getCourseId());
        violates("LHMSystem::addTreatmentItem pre CourseIsPending",
                () -> system.addTreatmentItem(c.getCourseId(), SeedData.ibuprofen()));
    }

    @Test
    @DisplayName("estimateCost for Alice: items 1689.00 + fee 100.00 + surcharge 150.45 = 1939.45")
    void estimateCost() {
        TreatmentCourse c = withItems(seed.alice);
        CostEstimate e = system.estimateCost(c.getCourseId());
        assertAll(
                () -> assertEquals(1689.0, e.getItemTotal(), 0.0001),
                () -> assertEquals(100.0, e.getFee(), 0.0001),
                () -> assertEquals(150.45, e.getSurcharge(), 0.0001),
                () -> assertEquals(1939.45, e.getTotalAmount(), 0.0001),
                () -> assertSame(e, c.getEstimate()),
                () -> assertFalse(e.isAgreed()));
    }

    @Test
    @DisplayName("estimateCost for a patient with no policy has no surcharge")
    void estimateWithoutPolicy() {
        TreatmentCourse c = withItems(seed.dan);
        assertEquals(0.0, system.estimateCost(c.getCourseId()).getSurcharge(), 0.0001);
    }

    @Test
    @DisplayName("estimateCost without items (BR3) or without a contact practitioner is rejected")
    void estimateCostPreconditions() {
        TreatmentCourse noItems = allocated(seed.dan);
        TreatmentCourse noContact = started(seed.eve);
        noContact.addItem(SeedData.ibuprofen());
        violates("LHMSystem::estimateCost pre HasItems", () -> system.estimateCost(noItems.getCourseId()));
        violates("LHMSystem::estimateCost pre HasContactPractitioner", () -> system.estimateCost(noContact.getCourseId()));
    }

    @Test
    @DisplayName("recordPatientDecision: agreement marks the estimate; a second agreement is rejected")
    void decisionAgreed() {
        TreatmentCourse c = withItems(seed.dan);
        system.estimateCost(c.getCourseId());
        assertTrue(system.recordPatientDecision(c.getCourseId(), true));
        assertTrue(c.getEstimate().isAgreed());
        violates("CostEstimate::markAgreed pre NotYetAgreed", () -> system.recordPatientDecision(c.getCourseId(), true));
    }

    @Test
    @DisplayName("Flow 9a: a refusal cancels the course")
    void decisionDeclined() {
        TreatmentCourse c = withItems(seed.dan);
        system.estimateCost(c.getCourseId());
        assertFalse(system.recordPatientDecision(c.getCourseId(), false));
        assertEquals(TreatmentCourse.CANCELLED, c.getStatus());
    }

    @Test
    @DisplayName("recordPatientDecision needs an estimate first")
    void decisionNeedsEstimate() {
        TreatmentCourse c = withItems(seed.dan);
        violates("LHMSystem::recordPatientDecision pre EstimateExists",
                () -> system.recordPatientDecision(c.getCourseId(), true));
    }

    @Test
    @DisplayName("arrangePayment for the patient creates a settled TreatmentPayment of the estimated amount")
    void arrangePaymentPatient() {
        TreatmentCourse c = agreed(seed.dan);
        Payment p = system.arrangePayment(c.getCourseId(), "Patient");
        assertAll(
                () -> assertEquals(c.getEstimate().getTotalAmount(), p.getAmount(), 0.0001),
                () -> assertEquals(Payment.SETTLED, p.getStatus()),
                () -> assertNull(p.getPolicy()),
                () -> assertTrue(c.getPayments().contains(p)),
                () -> assertSame(p, system.findPayment(p.getPaymentId())));
    }

    @Test
    @DisplayName("arrangePayment for the insurer records the policy and waits for the claim")
    void arrangePaymentInsurer() {
        TreatmentCourse c = agreed(seed.alice);
        Payment p = system.arrangePayment(c.getCourseId(), "Insurer");
        assertAll(
                () -> assertEquals(Payment.UNSETTLED, p.getStatus()),
                () -> assertSame(seed.pol1001, p.getPolicy()));
    }

    @Test
    @DisplayName("arrangePayment preconditions: agreed estimate (BR1), valid payer type, valid policy")
    void arrangePaymentPreconditions() {
        TreatmentCourse notAgreed = withItems(seed.dan);
        system.estimateCost(notAgreed.getCourseId());
        TreatmentCourse bobs = agreed(seed.bob);
        TreatmentCourse alices = agreed(seed.alice);
        violates("LHMSystem::arrangePayment pre EstimateAgreed", () -> system.arrangePayment(notAgreed.getCourseId(), "Patient"));
        violates("LHMSystem::arrangePayment pre ValidPayerType", () -> system.arrangePayment(alices.getCourseId(), "Employer"));
        violates("LHMSystem::arrangePayment pre InsurerNeedsValidPolicy", () -> system.arrangePayment(bobs.getCourseId(), "Insurer"));
    }

    @Test
    @DisplayName("submitInsuranceClaim: approved within the limit (flow 10a)")
    void claimApproved() {
        TreatmentCourse c = agreed(seed.alice);
        Payment p = system.arrangePayment(c.getCourseId(), "Insurer");
        assertTrue(system.submitInsuranceClaim(p.getPaymentId()));
        assertEquals(Payment.SETTLED, p.getStatus());
    }

    @Test
    @DisplayName("submitInsuranceClaim: rejected above the coverage limit (flow 10b)")
    void claimRejected() {
        TreatmentCourse c = agreed(seed.carol);
        Payment p = system.arrangePayment(c.getCourseId(), "Insurer");
        assertFalse(system.submitInsuranceClaim(p.getPaymentId()));
        assertEquals(Payment.REJECTED, p.getStatus());
    }

    @Test
    @DisplayName("submitInsuranceClaim preconditions: payment exists, is an insurer payment, is unsettled")
    void claimPreconditions() {
        TreatmentCourse c = agreed(seed.dan);
        Payment patientPayment = system.arrangePayment(c.getCourseId(), "Patient");
        violates("LHMSystem::submitInsuranceClaim pre PaymentExists", () -> system.submitInsuranceClaim("PAY-999"));
        violates("LHMSystem::submitInsuranceClaim pre ClaimableInsurerPayment",
                () -> system.submitInsuranceClaim(patientPayment.getPaymentId()));
    }

    @Test
    @DisplayName("activateCourse makes the course Active once agreed and paid, and keeps every invariant")
    void activateCourse() {
        TreatmentCourse c = agreed(seed.dan);
        system.arrangePayment(c.getCourseId(), "Patient");
        system.activateCourse(c.getCourseId());
        assertEquals(TreatmentCourse.ACTIVE, c.getStatus());
        assertDoesNotThrow(() -> lhm.ocl.OclConstraints.checkInvariants(c));
    }

    @Test
    @DisplayName("activateCourse is refused without agreement (BR1), without duration, or without payment")
    void activatePreconditions() {
        TreatmentCourse early = withItems(seed.dan);
        TreatmentCourse noDuration = allocated(seed.eve);
        system.addTreatmentItem(noDuration.getCourseId(), SeedData.ibuprofen());
        system.estimateCost(noDuration.getCourseId());
        system.recordPatientDecision(noDuration.getCourseId(), true);
        system.arrangePayment(noDuration.getCourseId(), "Patient");
        TreatmentCourse unpaid = agreed(seed.bob);
        violates("LHMSystem::activateCourse pre ReadyToActivate", () -> system.activateCourse(early.getCourseId()));
        violates("LHMSystem::activateCourse pre ReadyToActivate", () -> system.activateCourse(noDuration.getCourseId()));
        violates("LHMSystem::activateCourse pre PaymentSettled", () -> system.activateCourse(unpaid.getCourseId()));
    }

    @Test
    @DisplayName("cancelCourse cancels a Pending course and refuses an Active one")
    void cancelCourse() {
        TreatmentCourse pending = started(seed.dan);
        system.cancelCourse(pending.getCourseId());
        assertEquals(TreatmentCourse.CANCELLED, pending.getStatus());
        TreatmentCourse active = agreed(seed.eve);
        system.arrangePayment(active.getCourseId(), "Patient");
        system.activateCourse(active.getCourseId());
        violates("LHMSystem::cancelCourse pre CourseIsPending", () -> system.cancelCourse(active.getCourseId()));
    }

    @Test
    @DisplayName("sendNotification reaches the patient and every involved practitioner")
    void sendNotification() {
        TreatmentCourse c = allocated(seed.dan);
        system.sendNotification(c.getCourseId(), "Your course has started");
        assertAll(
                () -> assertEquals(1, seed.dan.getNotifications().size()),
                () -> assertEquals(1, seed.drHale.getNotifications().size()),
                () -> assertEquals(0, seed.drKhan.getNotifications().size()),
                () -> assertEquals("Your course has started", seed.dan.getNotifications().get(0).getMessage()));
        violates("LHMSystem::sendNotification pre MessageNotBlank", () -> system.sendNotification(c.getCourseId(), " "));
        violates("LHMSystem::sendNotification pre CourseExists", () -> system.sendNotification("TC-999", "x"));
    }

    @Test
    @DisplayName("The targeted sendNotification overload reaches one recipient only")
    void targetedNotification() {
        TreatmentCourse c = allocated(seed.dan);
        system.sendNotification(c.getCourseId(), "Alert", seed.drHale);
        assertAll(
                () -> assertEquals(1, seed.drHale.getNotifications().size()),
                () -> assertEquals(0, seed.dan.getNotifications().size()));
        violates("LHMSystem::sendNotification pre RecipientExists", () -> system.sendNotification(c.getCourseId(), "Alert", null));
    }

    @Test
    @DisplayName("setPlannedDuration accepts a positive duration only")
    void setPlannedDuration() {
        TreatmentCourse c = started(seed.dan);
        system.setPlannedDuration(c.getCourseId(), 30);
        assertEquals(30, c.getPlannedDuration());
        violates("LHMSystem::setPlannedDuration pre DurationPositive", () -> system.setPlannedDuration(c.getCourseId(), 0));
    }
}
