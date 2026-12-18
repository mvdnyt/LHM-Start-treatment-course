package lhm.ocl;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.Collections;
import lhm.app.SeedData;
import lhm.app.StartTreatmentCourseUseCase;
import lhm.model.Appointment;
import lhm.model.CostEstimate;
import lhm.model.InsurerSettlement;
import lhm.model.MedicalRecord;
import lhm.model.Notification;
import lhm.model.PatientSettlement;
import lhm.model.Patient;
import lhm.model.Payment;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentPayment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * One test per OCL invariant in ocl/LHM_Constraints.ocl. Each test shows a state that satisfies the
 * invariant and a state that violates it, so the tests are the executable form of the OCL.
 */
class OclInvariantTest {

    private SeedData seed;
    /** A complete, Active course produced by the real use case: every invariant holds. */
    private TreatmentCourse complete;
    /** An Active course activated directly on the model, bypassing LHMSystem: it breaks the rules. */
    private TreatmentCourse bare;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
        StartTreatmentCourseUseCase useCase = new StartTreatmentCourseUseCase(seed.system);
        useCase.execute(new StartTreatmentCourseUseCase.Request("Dan Okoye", "dan.okoye@example.com",
                Appointment.ONLINE, Collections.singletonList(SeedData.ibuprofen()), 14, "Patient"));
        complete = useCase.getCourse();
        bare = new TreatmentCourse("TC-BARE", seed.eve, null, LocalDate.of(2026, 12, 1));
        bare.activate();
    }

    @Test
    @DisplayName("inv ActiveHasItems (BR3)")
    void activeHasItems() {
        assertAll(
                () -> assertTrue(OclConstraints.activeHasItems(complete)),
                () -> assertFalse(OclConstraints.activeHasItems(bare)));
    }

    @Test
    @DisplayName("inv ActiveHasItems holds vacuously for a Pending course")
    void activeHasItemsVacuous() {
        TreatmentCourse pending = new TreatmentCourse("TC-P", seed.eve, null, LocalDate.of(2026, 12, 1));
        assertTrue(OclConstraints.activeHasItems(pending));
    }

    @Test
    @DisplayName("inv ActiveHasContactPractitioner (BR2)")
    void activeHasContactPractitioner() {
        assertAll(
                () -> assertTrue(OclConstraints.activeHasContactPractitioner(complete)),
                () -> assertFalse(OclConstraints.activeHasContactPractitioner(bare)));
    }

    @Test
    @DisplayName("inv ActiveRequiresAgreedEstimate (BR1)")
    void activeRequiresAgreedEstimate() {
        assertAll(
                () -> assertTrue(OclConstraints.activeRequiresAgreedEstimate(complete)),
                () -> assertFalse(OclConstraints.activeRequiresAgreedEstimate(bare)));
    }

    @Test
    @DisplayName("inv PlannedDurationPositive")
    void plannedDurationPositive() {
        assertAll(
                () -> assertTrue(OclConstraints.plannedDurationPositive(complete)),
                () -> assertFalse(OclConstraints.plannedDurationPositive(bare)));
    }

    @Test
    @DisplayName("inv ContactPractitionerIsInvolved (BR2)")
    void contactPractitionerIsInvolved() {
        TreatmentCourse c = new TreatmentCourse("TC-C", seed.eve, null, LocalDate.of(2026, 12, 1));
        assertTrue(OclConstraints.contactPractitionerIsInvolved(c), "vacuous: no contact practitioner yet");
        c.setContactPractitioner(seed.drHale);
        assertFalse(OclConstraints.contactPractitionerIsInvolved(c), "contact set but not involved");
        c.addInvolvement(seed.drHale, "Contact practitioner");
        assertTrue(OclConstraints.contactPractitionerIsInvolved(c));
        assertTrue(OclConstraints.contactPractitionerIsInvolved(complete));
    }

    @Test
    @DisplayName("inv TotalIsSum (FR13)")
    void totalIsSum() {
        CostEstimate e = new CostEstimate("E", 100.0, 20.0, 5.0);
        assertFalse(OclConstraints.totalIsSum(e), "total is still 0 before calculateTotal()");
        e.calculateTotal();
        assertTrue(OclConstraints.totalIsSum(e));
        assertTrue(OclConstraints.totalIsSum(complete.getEstimate()));
    }

    @Test
    @DisplayName("inv NonNegativeAmounts")
    void nonNegativeAmounts() {
        CostEstimate negative = new CostEstimate("E", -5.0, 0, 0);
        negative.calculateTotal();
        assertAll(
                () -> assertFalse(OclConstraints.nonNegativeAmounts(negative)),
                () -> assertTrue(OclConstraints.nonNegativeAmounts(complete.getEstimate())),
                () -> assertTrue(OclConstraints.nonNegativeAmounts(new CostEstimate("Z", 0, 0, 0))));
    }

    @Test
    @DisplayName("inv HasMedicalRecord: a test double that hides the record violates it")
    void hasMedicalRecord() {
        Patient noRecord = new Patient("P-X", "No Record", "x@example.com", "0") {
            @Override
            public MedicalRecord getMedicalRecord() { return null; }
        };
        assertAll(
                () -> assertTrue(OclConstraints.hasMedicalRecord(seed.alice)),
                () -> assertFalse(OclConstraints.hasMedicalRecord(noRecord)));
    }

    @Test
    @DisplayName("inv InsurerPaymentHasValidPolicy (FR16)")
    void insurerPaymentHasValidPolicy() {
        Payment valid = new Payment("P1", 10.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        valid.setPolicy(seed.pol1001);
        Payment expired = new Payment("P2", 10.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        expired.setPolicy(seed.pol2002);
        Payment noPolicy = new Payment("P3", 10.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        Payment patientPays = new Payment("P4", 10.0, Payment.PAYER_PATIENT, new PatientSettlement());
        assertAll(
                () -> assertTrue(OclConstraints.insurerPaymentHasValidPolicy(valid)),
                () -> assertFalse(OclConstraints.insurerPaymentHasValidPolicy(expired)),
                () -> assertFalse(OclConstraints.insurerPaymentHasValidPolicy(noPolicy)),
                () -> assertTrue(OclConstraints.insurerPaymentHasValidPolicy(patientPays), "vacuous for a patient payer"));
    }

    @Test
    @DisplayName("inv AmountMatchesEstimate (BR1)")
    void amountMatchesEstimate() {
        double total = complete.getEstimate().getTotalAmount();
        TreatmentPayment matching = new TreatmentPayment("P1", complete, total, Payment.PAYER_PATIENT, new PatientSettlement());
        TreatmentPayment wrong = new TreatmentPayment("P2", complete, total + 1, Payment.PAYER_PATIENT, new PatientSettlement());
        TreatmentCourse noEstimate = new TreatmentCourse("TC-N", seed.eve, null, LocalDate.of(2026, 12, 1));
        TreatmentPayment orphan = new TreatmentPayment("P3", noEstimate, 5.0, Payment.PAYER_PATIENT, new PatientSettlement());
        assertAll(
                () -> assertTrue(OclConstraints.amountMatchesEstimate(matching)),
                () -> assertFalse(OclConstraints.amountMatchesEstimate(wrong)),
                () -> assertFalse(OclConstraints.amountMatchesEstimate(orphan)));
    }

    @Test
    @DisplayName("inv NotificationHasRecipient")
    void notificationHasRecipient() {
        assertAll(
                () -> assertTrue(OclConstraints.notificationHasRecipient(new Notification("N1", "m", seed.dan))),
                () -> assertFalse(OclConstraints.notificationHasRecipient(new Notification("N2", "m", null))));
    }

    @Test
    @DisplayName("checkInvariants throws on the first violated invariant, and names it")
    void checkInvariantsNamesTheViolation() {
        assertDoesNotThrow(() -> OclConstraints.checkInvariants(complete));
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class,
                () -> OclConstraints.checkInvariants(bare));
        assertEquals("TreatmentCourse inv ActiveHasItems", e.getConstraint());
        assertThrows(ConstraintViolationException.class, () -> OclConstraints.checkInvariants(new CostEstimate("E", 1, 1, 1)));
        assertThrows(ConstraintViolationException.class, () -> OclConstraints.checkInvariants(new Notification("N", "m", null)));
    }
}
