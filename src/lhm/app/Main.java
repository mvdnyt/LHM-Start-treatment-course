package lhm.app;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import lhm.app.StartTreatmentCourseUseCase.Outcome;
import lhm.app.StartTreatmentCourseUseCase.Request;
import lhm.model.Appointment;
import lhm.model.Consultant;
import lhm.model.InsurerSettlement;
import lhm.model.Payment;
import lhm.model.PatientSettlement;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.model.TreatmentPayment;
import lhm.ocl.ConstraintViolationException;
import lhm.service.LHMSystem;

/** Runs the scenarios of UC-01 on freshly seeded data and prints a readable log. */
public final class Main {

    private Main() { }

    public static void main(String[] args) {
        System.out.println("LHM Practice Management System: use case UC-01 Start Treatment Course");
        System.out.println("Seed date: " + SeedData.TODAY);

        run("1. Main flow: patient Dan pays directly",
                req("Dan Okoye", "dan.okoye@example.com", Appointment.ONLINE, "Patient",
                        SeedData.orthopaedicConsultation(), SeedData.ibuprofen(), SeedData.dischargeReport())
                        .notifyOnActivation(true));
        run("2. Flow 10a: Alice, insurer approves the claim (POL-1001)",
                req("Alice Morgan", "alice.morgan@example.com", Appointment.WALK_IN, "Insurer",
                        SeedData.kneeArthroscopy(), SeedData.orthopaedicConsultation(), SeedData.ibuprofen()));
        run("3. Flow 5a: Alice, allergy conflict (Penicillin) alerts the practitioner",
                req("Alice Morgan", "alice.morgan@example.com", Appointment.WALK_IN, "Patient",
                        SeedData.penicillin(), SeedData.postOperativeCheckUp()));
        run("4. Flow 5a then BR3: Alice, every item conflicts",
                req("Alice Morgan", "alice.morgan@example.com", Appointment.WALK_IN, "Patient",
                        SeedData.penicillin()));
        run("5. Flow 10b: Carol, insurer rejects the claim (POL-3003, low limit)",
                req("Carol Jones", "carol.jones@example.com", Appointment.ONLINE, "Insurer",
                        SeedData.kneeArthroscopy(), SeedData.postOperativeCheckUp()));
        run("6. Flow 10a, no valid policy: Bob, expired POL-2002",
                req("Bob Singh", "bob.singh@example.com", Appointment.ONLINE, "Insurer",
                        SeedData.fluVaccination(), SeedData.repeatPrescription()));
        run("7. Flow 9a: Eve declines the estimate",
                req("Eve Laurent", "eve.laurent@example.com", Appointment.WALK_IN, "Patient",
                        SeedData.orthopaedicConsultation()).patientAgrees(false));
        run("8. Steps 1 and 2: a new patient, Frank",
                req("Frank Weber", "frank.weber@example.com", Appointment.ONLINE, "Patient",
                        SeedData.fluVaccination()));
        runNoPractitioner();
        historyDemo();
        oclDemo();
        bridgeDemo();
    }

    private static Request req(String name, String email, String channel, String payer, TreatmentItem... items) {
        return new Request(name, email, channel, Arrays.asList(items), 14, payer);
    }

    private static void run(String title, Request request) {
        System.out.println();
        System.out.println("=== Scenario " + title);
        SeedData seed = SeedData.create();
        StartTreatmentCourseUseCase useCase = new StartTreatmentCourseUseCase(seed.system, System.out);
        Outcome outcome = useCase.execute(request);
        System.out.println("  OUTCOME: " + outcome);
    }

    private static void runNoPractitioner() {
        System.out.println();
        System.out.println("=== Scenario 9. Flow 4a: no practitioner is available");
        SeedData seed = SeedData.create();
        seed.drHale.setAvailable(false);
        seed.drKhan.setAvailable(false);
        StartTreatmentCourseUseCase useCase = new StartTreatmentCourseUseCase(seed.system, System.out);
        Outcome outcome = useCase.execute(req("Dan Okoye", "dan.okoye@example.com", Appointment.WALK_IN, "Patient",
                SeedData.orthopaedicConsultation()));
        System.out.println("  OUTCOME: " + outcome);
        System.out.println("  Notifications held by the patient: " + useCase.getPatient().getNotifications().size());
    }

    private static void historyDemo() {
        System.out.println();
        System.out.println("=== History retrieval (step 5): Alice's earlier courses by category and interval");
        SeedData seed = SeedData.create();
        String alice = seed.alice.getPersonId();
        List<TreatmentCourse> all = seed.system.retrieveHistory(alice, null,
                LocalDate.of(2024, 1, 1), LocalDate.of(2026, 1, 1));
        List<TreatmentCourse> operations = seed.system.retrieveHistory(alice, TreatmentItem.CAT_OPERATIONS,
                LocalDate.of(2024, 1, 1), LocalDate.of(2026, 1, 1));
        List<TreatmentCourse> in2025 = seed.system.retrieveHistory(alice, null,
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));
        System.out.println("  All categories 2024-2025: " + ids(all));
        System.out.println("  Operations and vaccinations 2024-2025: " + ids(operations));
        System.out.println("  All categories 2025 only: " + ids(in2025));
    }

    private static String ids(List<TreatmentCourse> courses) {
        StringBuilder sb = new StringBuilder("[");
        for (TreatmentCourse c : courses) {
            sb.append(sb.length() > 1 ? ", " : "").append(c.getCourseId()).append(" (").append(c.getStartDate()).append(")");
        }
        return sb.append("]").toString();
    }

    /** Shows OCL constraints being enforced: each attempt below is rejected. */
    private static void oclDemo() {
        System.out.println();
        System.out.println("=== OCL enforcement: attempts that violate a constraint are rejected");
        SeedData seed = SeedData.create();
        LHMSystem system = seed.system;
        Appointment appointment = system.requestAppointment(seed.alice.getPersonId(), Appointment.ONLINE);
        TreatmentCourse course = system.startCourse(appointment.getAppointmentId());
        system.allocatePractitioner(course.getCourseId());

        attempt("Add a Penicillin item for Alice (pre NoAllergyConflict)",
                () -> system.addTreatmentItem(course.getCourseId(), SeedData.penicillin()));
        attempt("Estimate a course that has no items (pre HasItems, BR3)",
                () -> system.estimateCost(course.getCourseId()));
        attempt("Activate before the patient agrees (pre ReadyToActivate, BR1)",
                () -> system.activateCourse(course.getCourseId()));
        attempt("Request an appointment by fax (pre ValidChannel)",
                () -> system.requestAppointment(seed.alice.getPersonId(), "Fax"));
        attempt("Start a second course from the same appointment (pre AppointmentHasNoCourse)",
                () -> system.startCourse(appointment.getAppointmentId()));
    }

    private static void attempt(String description, Runnable action) {
        try {
            action.run();
            System.out.println("  NOT REJECTED (unexpected): " + description);
        } catch (ConstraintViolationException e) {
            System.out.println("  Rejected: " + description);
            System.out.println("            -> " + e.getMessage());
        }
    }

    /** Shows the Bridge: the same payment is settled by two different implementors, swapped at run time. */
    private static void bridgeDemo() {
        System.out.println();
        System.out.println("=== Bridge: swapping the settlement method of a payment at run time");
        SeedData seed = SeedData.create();
        LHMSystem system = seed.system;
        StartTreatmentCourseUseCase useCase = new StartTreatmentCourseUseCase(system);
        useCase.execute(req("Alice Morgan", "alice.morgan@example.com", Appointment.WALK_IN, "Insurer",
                SeedData.orthopaedicConsultation()));
        TreatmentCourse course = useCase.getCourse();
        System.out.println("  Course " + course.getCourseId() + " is " + course.getStatus()
                + "; payment " + useCase.getPayment().getPaymentId() + " is "
                + useCase.getPayment().getStatus() + " via " + useCase.getPayment().getSettlement().getClass().getSimpleName());
        TreatmentPayment second = new TreatmentPayment("PAY-DEMO", course, course.getEstimate().getTotalAmount(),
                Payment.PAYER_PATIENT, new InsurerSettlement(seed.insurer));
        System.out.println("  New payment starts with " + second.getSettlement().getClass().getSimpleName()
                + " (an insurer route cannot settle a patient payer): settle() = " + second.settle());
        TreatmentPayment third = new TreatmentPayment("PAY-DEMO2", course, course.getEstimate().getTotalAmount(),
                Payment.PAYER_PATIENT, new InsurerSettlement(seed.insurer));
        third.setSettlement(new PatientSettlement());
        System.out.println("  After setSettlement(new PatientSettlement()): settle() = " + third.settle());
        System.out.println("  Consultant role (polymorphism): " + new Consultant("DR-X", "Dr Example", "x@lhm.example", "0", "General", true, "Outpatients").getRole());
    }
}
