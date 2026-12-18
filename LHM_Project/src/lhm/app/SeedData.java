package lhm.app;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import lhm.model.ClinicalReport;
import lhm.model.Consultant;
import lhm.model.Consultation;
import lhm.model.CostEstimate;
import lhm.model.InsurancePolicy;
import lhm.model.Insurer;
import lhm.model.Medicine;
import lhm.model.Patient;
import lhm.model.PatientSettlement;
import lhm.model.Prescription;
import lhm.model.Procedure;
import lhm.model.Surgeon;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.model.TreatmentPayment;
import lhm.service.LHMSystem;

/**
 * Seed (test) data for the LHM system. All names are fictional. Each call to create() builds a
 * fresh, independent system, so scenarios and tests never share state.
 *
 * Practitioners: Dr Hale (surgeon, available), Dr Khan (consultant, available), Dr Nair (surgeon, unavailable).
 * Insurer HealthSure with policies POL-1001 (valid, limit 10000), POL-2002 (expired) and POL-3003 (valid, limit 500).
 * Patients: Alice (Penicillin allergy, POL-1001, two past courses), Bob (expired POL-2002), Carol (POL-3003),
 * Dan (no policy), Eve (Aspirin allergy, no policy).
 */
public final class SeedData {

    /** The fixed "today" of the seeded system: 1 December 2026. */
    public static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    public final LHMSystem system;
    public final Insurer insurer;
    public final Surgeon drHale;
    public final Consultant drKhan;
    public final Surgeon drNair;
    public final InsurancePolicy pol1001;
    public final InsurancePolicy pol2002;
    public final InsurancePolicy pol3003;
    public final Patient alice;
    public final Patient bob;
    public final Patient carol;
    public final Patient dan;
    public final Patient eve;

    private SeedData() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        system = new LHMSystem(clock);

        drHale = new Surgeon("DR-01", "Dr Sarah Hale", "s.hale@lhm.example", "020 7946 0101", "Orthopaedics", true, "Knee surgery");
        drKhan = new Consultant("DR-02", "Dr Omar Khan", "o.khan@lhm.example", "020 7946 0102", "General medicine", true, "Outpatients");
        drNair = new Surgeon("DR-03", "Dr Priya Nair", "p.nair@lhm.example", "020 7946 0103", "Cardiology", false, "Cardiac surgery");
        system.addPractitioner(drHale);
        system.addPractitioner(drKhan);
        system.addPractitioner(drNair);

        insurer = new Insurer("INS-1", "HealthSure");
        pol1001 = insurer.issuePolicy("POL-1001", 10000.0, LocalDate.of(2099, 12, 31));
        pol2002 = insurer.issuePolicy("POL-2002", 10000.0, LocalDate.of(2020, 1, 31));
        pol3003 = insurer.issuePolicy("POL-3003", 500.0, LocalDate.of(2099, 12, 31));
        for (InsurancePolicy policy : new InsurancePolicy[] {pol1001, pol2002, pol3003}) {
            policy.setSurchargeRate(TreatmentItem.CAT_OPERATIONS, 0.10);
            policy.setSurchargeRate(TreatmentItem.CAT_MEDICINE, 0.05);
        }

        alice = patient("Alice Morgan", "alice.morgan@example.com", "020 7946 0201", LocalDate.of(1985, 4, 12));
        bob = patient("Bob Singh", "bob.singh@example.com", "020 7946 0202", LocalDate.of(1972, 9, 30));
        carol = patient("Carol Jones", "carol.jones@example.com", "020 7946 0203", LocalDate.of(1990, 1, 5));
        dan = patient("Dan Okoye", "dan.okoye@example.com", "020 7946 0204", LocalDate.of(1998, 7, 21));
        eve = patient("Eve Laurent", "eve.laurent@example.com", "020 7946 0205", LocalDate.of(1964, 11, 8));

        alice.getMedicalRecord().addAllergy("Penicillin", "Severe");
        alice.getMedicalRecord().addEntry("Asthma, reviewed 2025");
        eve.getMedicalRecord().addAllergy("Aspirin", "Moderate");

        alice.addPolicy(pol1001);
        bob.addPolicy(pol2002);
        carol.addPolicy(pol3003);

        seedHistory();
    }

    /** Builds a fresh seeded system. */
    public static SeedData create() {
        return new SeedData();
    }

    private Patient patient(String name, String email, String phone, LocalDate dateOfBirth) {
        Patient patient = system.registerPatient(name, email);
        patient.setPhone(phone);
        patient.setDateOfBirth(dateOfBirth);
        patient.setAddress("London");
        return patient;
    }

    /** Two completed courses for Alice, so that history can be retrieved by category and interval. */
    private void seedHistory() {
        TreatmentCourse knee = new TreatmentCourse("TC-H01", alice, null, LocalDate.of(2025, 3, 10));
        knee.addItem(new Procedure("P-100", "Knee arthroscopy", 1500.0, 100.0, "Surgery"));
        knee.addItem(new Medicine("M-300", "Ibuprofen 400 mg tablets", 4.5, 0, "400 mg twice daily", 2));
        completeHistoricCourse(knee, 14);

        TreatmentCourse review = new TreatmentCourse("TC-H02", alice, null, LocalDate.of(2024, 6, 1));
        review.addItem(new Consultation("C-200", "Orthopaedic consultation", 120.0, 0, 30));
        completeHistoricCourse(review, 1);
    }

    private void completeHistoricCourse(TreatmentCourse course, int duration) {
        course.setContactPractitioner(drHale);
        course.addInvolvement(drHale, "Contact practitioner");
        course.setPlannedDuration(duration);
        CostEstimate estimate = drHale.estimateCost(course.getItems());
        course.setEstimate(estimate);
        estimate.markAgreed();
        TreatmentPayment payment = new TreatmentPayment("PAY-H" + course.getCourseId(), course,
                estimate.getTotalAmount(), "Patient", new PatientSettlement());
        course.addPayment(payment);
        payment.settle();
        course.activate();
        system.addCourse(course);
    }

    // ---- Catalogue of items. Each call returns a NEW object, because an item belongs to one course only.

    public static Procedure kneeArthroscopy() { return new Procedure("P-100", "Knee arthroscopy", 1500.0, 100.0, "Surgery"); }
    public static Procedure fluVaccination() { return new Procedure("P-101", "Influenza vaccination", 40.0, 0, "Vaccination"); }
    public static Consultation orthopaedicConsultation() { return new Consultation("C-200", "Orthopaedic consultation", 120.0, 0, 30); }
    public static Consultation postOperativeCheckUp() { return new Consultation("C-201", "Post-operative check-up", 60.0, 0, 15); }
    public static Medicine ibuprofen() { return new Medicine("M-300", "Ibuprofen 400 mg tablets", 4.5, 0, "400 mg twice daily", 2); }
    public static Medicine penicillin() { return new Medicine("M-301", "Penicillin V tablets", 6.0, 0, "250 mg four times daily", 10); }
    public static ClinicalReport dischargeReport() { return new ClinicalReport("R-400", "Discharge summary report", 25.0, 0, "DOC-400"); }
    public static Prescription repeatPrescription() { return new Prescription("RX-500", "Repeat prescription for ibuprofen", 12.0, 0, true); }
}
