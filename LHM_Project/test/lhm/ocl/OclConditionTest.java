package lhm.ocl;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import lhm.app.SeedData;
import lhm.model.Appointment;
import lhm.model.CostEstimate;
import lhm.model.InsurerSettlement;
import lhm.model.Patient;
import lhm.model.Payment;
import lhm.model.PatientSettlement;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.model.TreatmentPayment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The pre and post condition predicates of the OCL catalogue, each with a true and a false case. */
class OclConditionTest {

    private SeedData seed;
    private TreatmentCourse course;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
        Appointment a = seed.system.requestAppointment(seed.alice.getPersonId(), Appointment.WALK_IN);
        course = seed.system.startCourse(a.getAppointmentId());
    }

    @Test
    @DisplayName("enforce() passes silently when true and throws a named exception when false")
    void enforce() {
        assertDoesNotThrow(() -> OclConstraints.enforce("X", true));
        ConstraintViolationException e = assertThrows(ConstraintViolationException.class,
                () -> OclConstraints.enforce("LHMSystem::demo pre Rule", false));
        assertAll(
                () -> assertEquals("LHMSystem::demo pre Rule", e.getConstraint()),
                () -> assertEquals("OCL constraint violated: LHMSystem::demo pre Rule", e.getMessage()));
    }

    @Test
    @DisplayName("pre ValidChannel, ValidPayerType and MessageNotBlank")
    void simplePreconditions() {
        assertAll(
                () -> assertTrue(OclConstraints.validChannel("Walk-in")),
                () -> assertTrue(OclConstraints.validChannel("On-line")),
                () -> assertFalse(OclConstraints.validChannel("Fax")),
                () -> assertFalse(OclConstraints.validChannel(null)),
                () -> assertTrue(OclConstraints.validPayerType("Patient")),
                () -> assertTrue(OclConstraints.validPayerType("Insurer")),
                () -> assertFalse(OclConstraints.validPayerType("Employer")),
                () -> assertTrue(OclConstraints.messageNotBlank("Hello")),
                () -> assertFalse(OclConstraints.messageNotBlank("   ")),
                () -> assertFalse(OclConstraints.messageNotBlank(null)),
                () -> assertTrue(OclConstraints.durationPositive(1)),
                () -> assertFalse(OclConstraints.durationPositive(0)));
    }

    @Test
    @DisplayName("pre CourseIsPending, NoContactYet, HasItems, HasContactPractitioner, EstimateExists")
    void courseStatePreconditions() {
        assertAll(
                () -> assertTrue(OclConstraints.courseIsPending(course)),
                () -> assertTrue(OclConstraints.noContactYet(course)),
                () -> assertFalse(OclConstraints.hasItems(course)),
                () -> assertFalse(OclConstraints.hasContactPractitioner(course)),
                () -> assertFalse(OclConstraints.estimateExists(course)),
                () -> assertFalse(OclConstraints.estimateAgreed(course)),
                () -> assertFalse(OclConstraints.readyToActivate(course)),
                () -> assertFalse(OclConstraints.paymentSettled(course)));
        course.cancel();
        assertFalse(OclConstraints.courseIsPending(course));
    }

    @Test
    @DisplayName("pre NoAllergyConflict: forAll over the patient's allergies")
    void noAllergyConflict() {
        assertAll(
                () -> assertTrue(OclConstraints.noAllergyConflict(course, SeedData.ibuprofen())),
                () -> assertFalse(OclConstraints.noAllergyConflict(course, SeedData.penicillin())),
                () -> assertTrue(OclConstraints.noAllergyConflict(
                        seed.system.findCourse(newCourseFor(seed.dan).getCourseId()), SeedData.penicillin()),
                        "a patient with no allergies has no conflicts (forAll over an empty collection)"));
    }

    private TreatmentCourse newCourseFor(Patient p) {
        Appointment a = seed.system.requestAppointment(p.getPersonId(), Appointment.ONLINE);
        return seed.system.startCourse(a.getAppointmentId());
    }

    @Test
    @DisplayName("pre InsurerNeedsValidPolicy: only matters when the payer is the insurer")
    void insurerNeedsValidPolicy() {
        TreatmentCourse bobs = newCourseFor(seed.bob);
        assertAll(
                () -> assertTrue(OclConstraints.insurerNeedsValidPolicy(course, "Insurer")),
                () -> assertFalse(OclConstraints.insurerNeedsValidPolicy(bobs, "Insurer")),
                () -> assertTrue(OclConstraints.insurerNeedsValidPolicy(bobs, "Patient")));
    }

    @Test
    @DisplayName("pre ItemsNotEmpty and NotYetAgreed")
    void estimatePreconditions() {
        CostEstimate e = new CostEstimate("E", 1, 0, 0);
        assertAll(
                () -> assertFalse(OclConstraints.itemsNotEmpty(Collections.<TreatmentItem>emptyList())),
                () -> assertFalse(OclConstraints.itemsNotEmpty(null)),
                () -> assertTrue(OclConstraints.itemsNotEmpty(Arrays.asList(SeedData.ibuprofen()))),
                () -> assertTrue(OclConstraints.notYetAgreed(e)));
        e.markAgreed();
        assertFalse(OclConstraints.notYetAgreed(e));
        assertTrue(OclConstraints.agreed(e));
    }

    @Test
    @DisplayName("post ItemAdded uses the size before the call (@pre) passed in as an argument")
    void itemAdded() {
        TreatmentItem item = SeedData.ibuprofen();
        int before = course.getItems().size();
        course.addItem(item);
        assertAll(
                () -> assertTrue(OclConstraints.itemAdded(course, item, before)),
                () -> assertFalse(OclConstraints.itemAdded(course, item, before + 1)),
                () -> assertFalse(OclConstraints.itemAdded(course, SeedData.penicillin(), before)));
    }

    @Test
    @DisplayName("post EstimateMatchesItems, FeeIsProviderCharges and SurchargeFromValidPolicy")
    void estimatePostconditions() {
        List<TreatmentItem> items = Arrays.asList(SeedData.kneeArthroscopy(), SeedData.ibuprofen());
        items.forEach(course::addItem);
        Practitioner hale = seed.drHale;
        CostEstimate good = hale.estimateCost(items, seed.pol1001);
        course.setEstimate(good);
        CostEstimate wrongFee = new CostEstimate("W", good.getItemTotal(), 0.0, good.getSurcharge());
        wrongFee.calculateTotal();
        assertAll(
                () -> assertTrue(OclConstraints.estimateMatchesItems(items, good)),
                () -> assertTrue(OclConstraints.estimateProduced(course, good)),
                () -> assertTrue(OclConstraints.feeIsProviderCharges(course, good)),
                () -> assertTrue(OclConstraints.surchargeFromValidPolicy(course, good)),
                () -> assertFalse(OclConstraints.feeIsProviderCharges(course, wrongFee)),
                () -> assertFalse(OclConstraints.estimateMatchesItems(items, wrongFee)),
                () -> assertFalse(OclConstraints.estimateProduced(course, wrongFee), "not the course's estimate"),
                () -> assertFalse(OclConstraints.surchargeFromValidPolicy(course, hale.estimateCost(items))));
    }

    @Test
    @DisplayName("post DecisionRecorded: agreement marks the estimate, refusal cancels the course")
    void decisionRecorded() {
        course.setEstimate(new CostEstimate("E", 1, 0, 0));
        course.getEstimate().markAgreed();
        assertAll(
                () -> assertTrue(OclConstraints.decisionRecorded(course, true, true)),
                () -> assertFalse(OclConstraints.decisionRecorded(course, false, false), "refused but not cancelled"),
                () -> assertFalse(OclConstraints.decisionRecorded(course, true, false)));
        course.cancel();
        assertTrue(OclConstraints.decisionRecorded(course, false, false));
    }

    @Test
    @DisplayName("post PaymentRecorded, ClaimOutcome and the status postconditions")
    void paymentPostconditions() {
        CostEstimate e = new CostEstimate("E", 50, 0, 0);
        e.calculateTotal();
        course.setEstimate(e);
        e.markAgreed();
        TreatmentPayment p = new TreatmentPayment("PAY-Q", course, 50.0, Payment.PAYER_PATIENT, new PatientSettlement());
        int before = course.getPayments().size();
        course.addPayment(p);
        boolean settled = p.settle();
        assertAll(
                () -> assertTrue(OclConstraints.paymentRecorded(course, p, "Patient", before)),
                () -> assertFalse(OclConstraints.paymentRecorded(course, p, "Insurer", before)),
                () -> assertTrue(OclConstraints.claimOutcome(p, settled)),
                () -> assertFalse(OclConstraints.claimOutcome(p, false)),
                () -> assertFalse(OclConstraints.courseActive(course)),
                () -> assertFalse(OclConstraints.courseCancelled(course)));
    }

    @Test
    @DisplayName("post CoursePending and AppointmentRecorded use sizes captured before the call")
    void creationPostconditions() {
        Appointment a = course.getAppointment();
        assertAll(
                () -> assertTrue(OclConstraints.courseStarted(course, a, seed.system.getCourses(), seed.system.getCourses().size() - 1)),
                () -> assertFalse(OclConstraints.courseStarted(course, a, seed.system.getCourses(), seed.system.getCourses().size())),
                () -> assertTrue(OclConstraints.appointmentRecorded(a, seed.alice, Appointment.WALK_IN, seed.alice.getAppointments().size() - 1)),
                () -> assertFalse(OclConstraints.appointmentRecorded(a, seed.alice, Appointment.ONLINE, seed.alice.getAppointments().size() - 1)));
    }

    @Test
    @DisplayName("post ContactAllocated has two branches: available practitioner, or cancelled (flow 4a)")
    void practitionerAllocated() {
        course.setContactPractitioner(seed.drHale);
        course.addInvolvement(seed.drHale, "Contact practitioner");
        assertAll(
                () -> assertTrue(OclConstraints.practitionerAllocated(course, seed.drHale, true)),
                () -> assertFalse(OclConstraints.practitionerAllocated(course, null, true)),
                () -> assertFalse(OclConstraints.practitionerAllocated(course, null, false), "course is not cancelled"));
    }

    @Test
    @DisplayName("post SurchargeIsRateTimesCost and NotificationDelivered")
    void remainingPostconditions() {
        TreatmentItem item = SeedData.kneeArthroscopy();
        double surcharge = seed.pol1001.calculateSurcharge(item);
        seed.system.sendNotification(course.getCourseId(), "Hello");
        assertAll(
                () -> assertTrue(OclConstraints.surchargeIsRateTimesCost(seed.pol1001, item, surcharge)),
                () -> assertFalse(OclConstraints.surchargeIsRateTimesCost(seed.pol1001, item, surcharge + 1)),
                () -> assertFalse(OclConstraints.surchargeIsRateTimesCost(seed.pol1001, item, -1.0)),
                () -> assertTrue(OclConstraints.notificationDelivered(course, "Hello")),
                () -> assertFalse(OclConstraints.notificationDelivered(course, "Never sent")));
    }

    @Test
    @DisplayName("exists() and the claim preconditions")
    void existsAndClaim() {
        Payment insurerPayment = new Payment("P", 1.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        insurerPayment.setPolicy(seed.pol1001);
        Payment expired = new Payment("P2", 1.0, Payment.PAYER_INSURER, new InsurerSettlement(seed.insurer));
        expired.setPolicy(seed.pol2002);
        assertAll(
                () -> assertTrue(OclConstraints.exists("x")),
                () -> assertFalse(OclConstraints.exists(null)),
                () -> assertTrue(OclConstraints.claimableInsurerPayment(insurerPayment)),
                () -> assertTrue(OclConstraints.policyIsValid(insurerPayment)),
                () -> assertFalse(OclConstraints.policyIsValid(expired)),
                () -> assertFalse(OclConstraints.claimableInsurerPayment(
                        new Payment("P3", 1.0, Payment.PAYER_PATIENT, new PatientSettlement()))),
                () -> assertTrue(OclConstraints.appointmentHasNoCourse(
                        new Appointment("A", seed.dan, seed.system.today(), Appointment.ONLINE))),
                () -> assertFalse(OclConstraints.appointmentHasNoCourse(course.getAppointment())));
    }
}
