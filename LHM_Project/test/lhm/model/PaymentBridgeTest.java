package lhm.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import lhm.app.SeedData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The Bridge: Payment (Abstraction), TreatmentPayment (Refined), SettlementMethod and its two implementors. */
class PaymentBridgeTest {

    private SeedData seed;
    private TreatmentCourse course;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
        course = new TreatmentCourse("TC-B1", seed.alice, null, LocalDate.of(2026, 12, 1));
        course.addItem(SeedData.orthopaedicConsultation());
        CostEstimate estimate = seed.drHale.estimateCost(course.getItems());
        course.setEstimate(estimate);
        estimate.markAgreed();
    }

    private TreatmentPayment payment(String payer, SettlementMethod method) {
        return new TreatmentPayment("PAY-B", course, course.getEstimate().getTotalAmount(), payer, method);
    }

    @Test
    @DisplayName("A patient payment settles through PatientSettlement")
    void patientSettles() {
        Payment p = payment(Payment.PAYER_PATIENT, new PatientSettlement());
        assertAll(
                () -> assertEquals(Payment.UNSETTLED, p.getStatus()),
                () -> assertTrue(p.settle()),
                () -> assertEquals(Payment.SETTLED, p.getStatus()));
    }

    @Test
    @DisplayName("An insurer payment settles through InsurerSettlement when the insurer approves")
    void insurerSettles() {
        TreatmentPayment p = payment(Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        p.setPolicy(seed.pol1001);
        assertTrue(p.settle());
        assertEquals(Payment.SETTLED, p.getStatus());
    }

    @Test
    @DisplayName("A rejected claim leaves the payment Rejected")
    void insurerRejects() {
        TreatmentPayment p = payment(Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        p.setPolicy(seed.pol2002);
        assertFalse(p.settle());
        assertEquals(Payment.REJECTED, p.getStatus());
    }

    @Test
    @DisplayName("The implementor can be swapped at run time without changing the payment class")
    void swapImplementor() {
        TreatmentPayment p = payment(Payment.PAYER_PATIENT, new InsurerSettlement(seed.insurer));
        SettlementMethod replacement = new PatientSettlement();
        p.setSettlement(replacement);
        assertSame(replacement, p.getSettlement());
        assertTrue(p.settle());
    }

    @Test
    @DisplayName("Each implementor refuses the other payer type")
    void implementorsRefuseWrongPayer() {
        Payment patientPays = payment(Payment.PAYER_PATIENT, new PatientSettlement());
        Payment insurerPays = payment(Payment.PAYER_INSURER, new PatientSettlement());
        assertAll(
                () -> assertTrue(new PatientSettlement().processSettlement(patientPays)),
                () -> assertFalse(new PatientSettlement().processSettlement(insurerPays)),
                () -> assertFalse(new InsurerSettlement(seed.insurer).processSettlement(patientPays)),
                () -> assertFalse(new PatientSettlement().processSettlement(null)));
    }

    @Test
    @DisplayName("A payment cannot be settled twice, and its method cannot change after settlement")
    void settleOnce() {
        Payment p = payment(Payment.PAYER_PATIENT, new PatientSettlement());
        p.settle();
        assertThrows(IllegalStateException.class, p::settle);
        assertThrows(IllegalStateException.class, () -> p.setSettlement(new PatientSettlement()));
    }

    @Test
    @DisplayName("TreatmentPayment refuses to settle an amount that differs from the agreed estimate")
    void amountMustMatchEstimate() {
        TreatmentPayment wrong = new TreatmentPayment("PAY-X", course, 1.0, Payment.PAYER_PATIENT, new PatientSettlement());
        assertThrows(IllegalStateException.class, wrong::settle);
        assertEquals(Payment.UNSETTLED, wrong.getStatus());
    }

    @Test
    @DisplayName("TreatmentPayment refuses to settle before the estimate is agreed")
    void estimateMustBeAgreed() {
        TreatmentCourse other = new TreatmentCourse("TC-B2", seed.dan, null, LocalDate.of(2026, 12, 1));
        other.setEstimate(new CostEstimate("E", 10, 0, 0));
        TreatmentPayment p = new TreatmentPayment("PAY-Y", other, 10.0, Payment.PAYER_PATIENT, new PatientSettlement());
        assertThrows(IllegalStateException.class, p::settle);
    }

    @Test
    @DisplayName("Constructors reject a missing settlement method, course or insurer")
    void constructorGuards() {
        assertThrows(IllegalArgumentException.class, () -> new Payment("P", 1.0, Payment.PAYER_PATIENT, null));
        assertThrows(IllegalArgumentException.class,
                () -> new TreatmentPayment("P", null, 1.0, Payment.PAYER_PATIENT, new PatientSettlement()));
        assertThrows(IllegalArgumentException.class, () -> new InsurerSettlement(null));
        assertEquals(course.getCourseId(), payment(Payment.PAYER_PATIENT, new PatientSettlement()).getCourseId());
    }
}
