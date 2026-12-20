package lhm.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * A patient (the case study also calls patients "clients").
 * Inheritance: extends Person. Composition: owns exactly one MedicalRecord.
 */
public class Patient extends Person {

    private LocalDate dateOfBirth;
    private String address = "";
    private final MedicalRecord medicalRecord;
    private final List<InsurancePolicy> policies = new ArrayList<>();
    private final List<TreatmentCourse> courses = new ArrayList<>();
    private final List<Appointment> appointments = new ArrayList<>();
    /** Simulates the patient's answer to an estimate, because the project has no GUI. */
    private boolean acceptsEstimates = true;

    public Patient(String personId, String name, String email, String phone) {
        super(personId, name, email, phone);
        this.medicalRecord = new MedicalRecord("MR-" + personId);
    }

    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(LocalDate dateOfBirth) { this.dateOfBirth = dateOfBirth; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public MedicalRecord getMedicalRecord() { return medicalRecord; }
    public List<InsurancePolicy> getPolicies() { return Collections.unmodifiableList(policies); }
    public List<TreatmentCourse> getCourses() { return Collections.unmodifiableList(courses); }
    public List<Appointment> getAppointments() { return Collections.unmodifiableList(appointments); }
    public void setAcceptsEstimates(boolean acceptsEstimates) { this.acceptsEstimates = acceptsEstimates; }

    /** Association "holds": a patient may hold 0..* insurance policies. */
    public void addPolicy(InsurancePolicy policy) {
        if (policy == null) {
            throw new IllegalArgumentException("policy is required");
        }
        policies.add(policy);
    }

    /** The first policy that has not expired, if the patient holds one. */
    public Optional<InsurancePolicy> findValidPolicy() {
        return policies.stream().filter(InsurancePolicy::isValid).findFirst();
    }

    /**
     * UML operation getCourseHistory(): courses that started between from and to (inclusive),
     * optionally restricted to a treatment category (null means every category).
     */
    public List<TreatmentCourse> getCourseHistory(String category, LocalDate from, LocalDate to) {
        List<TreatmentCourse> result = new ArrayList<>();
        for (TreatmentCourse course : courses) {
            boolean inRange = !course.getStartDate().isBefore(from) && !course.getStartDate().isAfter(to);
            boolean inCategory = category == null
                    || course.getItems().stream().anyMatch(item -> item.getCategory().equals(category));
            if (inRange && inCategory) {
                result.add(course);
            }
        }
        return result;
    }

    /** UML operation agreeToEstimate(): the patient's answer to a cost estimate. */
    public boolean agreeToEstimate(CostEstimate estimate) {
        return estimate != null && acceptsEstimates;
    }

    // Package-private registration used by the classes that own the other end of an association.
    void addCourse(TreatmentCourse course) { courses.add(course); }
    void addAppointment(Appointment appointment) { appointments.add(appointment); }
}
