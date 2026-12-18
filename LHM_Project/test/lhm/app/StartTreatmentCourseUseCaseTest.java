package lhm.app;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import lhm.app.StartTreatmentCourseUseCase.Outcome;
import lhm.app.StartTreatmentCourseUseCase.Request;
import lhm.model.Appointment;
import lhm.model.Payment;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.ocl.OclConstraints;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** End-to-end tests of UC-01: the main scenario and every alternative flow. */
class StartTreatmentCourseUseCaseTest {

    private SeedData seed;
    private StartTreatmentCourseUseCase useCase;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
        useCase = new StartTreatmentCourseUseCase(seed.system);
    }

    private static Request request(String name, String email, String payer, TreatmentItem... items) {
        List<TreatmentItem> list = Arrays.asList(items);
        return new Request(name, email, Appointment.ONLINE, list, 14, payer);
    }

    @Test
    @DisplayName("Seed data: 3 practitioners (1 unavailable), 5 patients, 3 policies, Alice's allergy and history")
    void seedData() {
        assertAll(
                () -> assertEquals(3, seed.system.getPractitioners().size()),
                () -> assertFalse(seed.drNair.isAvailable()),
                () -> assertEquals(5, seed.system.getPatients().size()),
                () -> assertEquals(3, seed.insurer.getPolicies().size()),
                () -> assertEquals(1, seed.alice.getMedicalRecord().getAllergies().size()),
                () -> assertEquals(2, seed.alice.getCourses().size()),
                () -> assertEquals(2, seed.system.getCourses().size()));
    }

    @Test
    @DisplayName("Main flow: the patient pays and the course becomes Active")
    void mainFlow() {
        Outcome outcome = useCase.execute(request("Dan Okoye", "dan.okoye@example.com", "Patient",
                SeedData.orthopaedicConsultation(), SeedData.ibuprofen(), SeedData.dischargeReport()));
        TreatmentCourse c = useCase.getCourse();
        assertAll(
                () -> assertEquals(Outcome.STARTED, outcome),
                () -> assertEquals(TreatmentCourse.ACTIVE, c.getStatus()),
                () -> assertSame(seed.drHale, c.getContactPractitioner()),
                () -> assertEquals(3, c.getItems().size()),
                () -> assertEquals(214.0, useCase.getEstimate().getTotalAmount(), 0.0001),
                () -> assertTrue(c.getEstimate().isAgreed()),
                () -> assertEquals(Payment.SETTLED, useCase.getPayment().getStatus()),
                () -> assertDoesNotThrow(() -> OclConstraints.checkInvariants(c)));
    }

    @Test
    @DisplayName("Flow 10a: the insurer approves the claim")
    void insurerAccepted() {
        Outcome outcome = useCase.execute(request("Alice Morgan", "alice.morgan@example.com", "Insurer",
                SeedData.kneeArthroscopy(), SeedData.orthopaedicConsultation(), SeedData.ibuprofen()));
        assertAll(
                () -> assertEquals(Outcome.STARTED, outcome),
                () -> assertEquals("Insurer", useCase.getPayment().getPayerType()),
                () -> assertEquals(1939.45, useCase.getPayment().getAmount(), 0.0001),
                () -> assertSame(seed.pol1001, useCase.getPayment().getPolicy()),
                () -> assertFalse(useCase.wasClaimRejected()),
                () -> assertEquals(2, useCase.getHistory().size()));
    }

    @Test
    @DisplayName("Flow 10b: the claim is rejected, so the patient becomes payer and the course still starts")
    void claimRejectedThenPatientPays() {
        Outcome outcome = useCase.execute(request("Carol Jones", "carol.jones@example.com", "Insurer",
                SeedData.kneeArthroscopy(), SeedData.postOperativeCheckUp()));
        List<Payment> payments = useCase.getCourse().getPayments();
        assertAll(
                () -> assertEquals(Outcome.STARTED, outcome),
                () -> assertTrue(useCase.wasClaimRejected()),
                () -> assertEquals(2, payments.size()),
                () -> assertEquals(Payment.REJECTED, payments.get(0).getStatus()),
                () -> assertEquals("Patient", payments.get(1).getPayerType()),
                () -> assertEquals(Payment.SETTLED, payments.get(1).getStatus()));
    }

    @Test
    @DisplayName("Flow 10a without a valid policy: the patient pays")
    void expiredPolicy() {
        Outcome outcome = useCase.execute(request("Bob Singh", "bob.singh@example.com", "Insurer", SeedData.fluVaccination()));
        assertAll(
                () -> assertEquals(Outcome.STARTED, outcome),
                () -> assertEquals("Patient", useCase.getPayment().getPayerType()),
                () -> assertEquals(1, useCase.getCourse().getPayments().size()));
    }

    @Test
    @DisplayName("Flow 9a: the patient declines, so the course is Cancelled and nothing is paid")
    void declined() {
        Outcome outcome = useCase.execute(request("Eve Laurent", "eve.laurent@example.com", "Patient",
                SeedData.orthopaedicConsultation()).patientAgrees(false));
        assertAll(
                () -> assertEquals(Outcome.ESTIMATE_DECLINED, outcome),
                () -> assertEquals(TreatmentCourse.CANCELLED, useCase.getCourse().getStatus()),
                () -> assertTrue(useCase.getCourse().getPayments().isEmpty()));
    }

    @Test
    @DisplayName("Flow 4a: no practitioner is available")
    void noPractitioner() {
        seed.drHale.setAvailable(false);
        seed.drKhan.setAvailable(false);
        Outcome outcome = useCase.execute(request("Dan Okoye", "dan.okoye@example.com", "Patient", SeedData.ibuprofen()));
        assertAll(
                () -> assertEquals(Outcome.NO_PRACTITIONER, outcome),
                () -> assertEquals(TreatmentCourse.CANCELLED, useCase.getCourse().getStatus()),
                () -> assertEquals(1, seed.dan.getNotifications().size()),
                () -> assertNull(useCase.getEstimate()));
    }

    @Test
    @DisplayName("Flow 5a: a conflicting item raises an alert and is dropped; the course continues")
    void allergyConflictDropsItem() {
        Outcome outcome = useCase.execute(request("Alice Morgan", "alice.morgan@example.com", "Patient",
                SeedData.penicillin(), SeedData.postOperativeCheckUp()));
        assertAll(
                () -> assertEquals(Outcome.STARTED, outcome),
                () -> assertEquals(1, useCase.getRejectedItems().size()),
                () -> assertEquals("Penicillin V tablets", useCase.getRejectedItems().get(0).getDescription()),
                () -> assertEquals(1, useCase.getCourse().getItems().size()),
                () -> assertEquals(1, seed.drHale.getNotifications().size(), "the practitioner is alerted"),
                () -> assertEquals(0, seed.alice.getNotifications().size(), "the alert goes to the practitioner only"));
    }

    @Test
    @DisplayName("BR3: when every item conflicts, no course starts")
    void noValidItems() {
        Outcome outcome = useCase.execute(request("Alice Morgan", "alice.morgan@example.com", "Patient", SeedData.penicillin()));
        assertAll(
                () -> assertEquals(Outcome.NO_VALID_ITEMS, outcome),
                () -> assertEquals(TreatmentCourse.CANCELLED, useCase.getCourse().getStatus()));
    }

    @Test
    @DisplayName("Steps 1 and 2: an unknown patient is registered, a known one is found")
    void newVersusExistingPatient() {
        int before = seed.system.getPatients().size();
        useCase.execute(request("Frank Weber", "frank.weber@example.com", "Patient", SeedData.fluVaccination()));
        assertEquals(before + 1, seed.system.getPatients().size());
        useCase.execute(request("Frank Weber", "FRANK.WEBER@example.com", "Patient", SeedData.fluVaccination()));
        assertEquals(before + 1, seed.system.getPatients().size(), "found again by e-mail, ignoring case");
        assertEquals(2, useCase.getPatient().getCourses().size());
    }

    @Test
    @DisplayName("Step 12 is optional: a notification is sent only when requested")
    void optionalNotification() {
        useCase.execute(request("Dan Okoye", "dan.okoye@example.com", "Patient", SeedData.ibuprofen()));
        assertEquals(0, seed.dan.getNotifications().size());
        useCase.execute(request("Dan Okoye", "dan.okoye@example.com", "Patient", SeedData.ibuprofen()).notifyOnActivation(true));
        assertAll(
                () -> assertEquals(1, seed.dan.getNotifications().size()),
                () -> assertEquals(1, seed.drHale.getNotifications().size()));
    }
}
