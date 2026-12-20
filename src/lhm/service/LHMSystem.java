package lhm.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lhm.model.Allergy;
import lhm.model.Appointment;
import lhm.model.CostEstimate;
import lhm.model.InsurancePolicy;
import lhm.model.InsurerSettlement;
import lhm.model.Notification;
import lhm.model.Patient;
import lhm.model.PatientSettlement;
import lhm.model.Payment;
import lhm.model.Person;
import lhm.model.Practitioner;
import lhm.model.SettlementMethod;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.model.TreatmentPayment;
import lhm.ocl.OclConstraints;

/**
 * The system class and single entry point of the model (UML: LHMSystem). It implements the 14
 * operations of the use case Start Treatment Course. Domain classes protect only their own state;
 * the business rules that span objects are OCL constraints, which this class enforces: each
 * operation checks its preconditions before it acts and its postconditions after it acts.
 * Aggregation: it manages patients, practitioners and courses that exist independently of it.
 */
public class LHMSystem {

    private final List<Patient> patients = new ArrayList<>();
    private final List<Practitioner> practitioners = new ArrayList<>();
    private final List<TreatmentCourse> courses = new ArrayList<>();
    private final Clock clock;
    private final Map<String, Integer> counters = new HashMap<>();

    public LHMSystem() {
        this(Clock.systemDefaultZone());
    }

    /** A fixed clock makes dates repeatable in tests. */
    public LHMSystem(Clock clock) {
        this.clock = clock;
    }

    // ---------------------------------------------------------------- support methods

    public List<Patient> getPatients() { return Collections.unmodifiableList(patients); }
    public List<Practitioner> getPractitioners() { return Collections.unmodifiableList(practitioners); }
    public List<TreatmentCourse> getCourses() { return Collections.unmodifiableList(courses); }
    public LocalDate today() { return LocalDate.now(clock); }

    public void addPractitioner(Practitioner practitioner) {
        if (practitioner == null) {
            throw new IllegalArgumentException("practitioner is required");
        }
        practitioners.add(practitioner);
    }

    /** Registers a course that already exists (for example seeded history) with the system. */
    public void addCourse(TreatmentCourse course) {
        if (course == null) {
            throw new IllegalArgumentException("course is required");
        }
        courses.add(course);
    }

    public Patient findPatient(String patientId) {
        return patients.stream().filter(p -> p.getPersonId().equals(patientId)).findFirst().orElse(null);
    }

    public Optional<Patient> findPatientByEmail(String email) {
        return patients.stream().filter(p -> p.getEmail() != null && p.getEmail().equalsIgnoreCase(email)).findFirst();
    }

    public Appointment findAppointment(String appointmentId) {
        return patients.stream().flatMap(p -> p.getAppointments().stream())
                .filter(a -> a.getAppointmentId().equals(appointmentId)).findFirst().orElse(null);
    }

    public TreatmentCourse findCourse(String courseId) {
        return courses.stream().filter(c -> c.getCourseId().equals(courseId)).findFirst().orElse(null);
    }

    public Payment findPayment(String paymentId) {
        return courses.stream().flatMap(c -> c.getPayments().stream())
                .filter(p -> p.getPaymentId().equals(paymentId)).findFirst().orElse(null);
    }

    /** Allergies of the course's patient that conflict with a candidate item (used for flow 5a). */
    public List<Allergy> findAllergyConflicts(String courseId, TreatmentItem item) {
        TreatmentCourse course = findCourse(courseId);
        OclConstraints.enforce("LHMSystem::findAllergyConflicts pre CourseExists", OclConstraints.exists(course));
        List<Allergy> conflicts = new ArrayList<>();
        for (Allergy allergy : course.getPatient().getMedicalRecord().getAllergies()) {
            if (allergy.conflictsWith(item)) {
                conflicts.add(allergy);
            }
        }
        return conflicts;
    }

    private String nextId(String prefix) {
        int next = counters.merge(prefix, 1, Integer::sum);
        return String.format("%s-%03d", prefix, next);
    }

    private TreatmentCourse requireCourse(String courseId, String operation) {
        TreatmentCourse course = findCourse(courseId);
        OclConstraints.enforce("LHMSystem::" + operation + " pre CourseExists", OclConstraints.exists(course));
        return course;
    }

    private TreatmentCourse requirePendingCourse(String courseId, String operation) {
        TreatmentCourse course = requireCourse(courseId, operation);
        OclConstraints.enforce("LHMSystem::" + operation + " pre CourseIsPending", OclConstraints.courseIsPending(course));
        return course;
    }

    private Notification deliver(Person recipient, String message) {
        Notification notification = new Notification(nextId("NOT"), message, recipient);
        OclConstraints.checkInvariants(notification);
        notification.send();
        return notification;
    }

    // ------------------------------------------------------------- the 14 UML operations

    /** Step 2: creates the record of a new patient. */
    public Patient registerPatient(String name, String email) {
        Patient patient = new Patient(nextId("PAT"), name, email, "");
        patients.add(patient);
        OclConstraints.checkInvariants(patient);
        return patient;
    }

    /** Steps 1 and 3: records the walk-in or on-line request. */
    public Appointment requestAppointment(String patientId, String channel) {
        Patient patient = findPatient(patientId);
        OclConstraints.enforce("LHMSystem::requestAppointment pre PatientExists", OclConstraints.exists(patient));
        OclConstraints.enforce("LHMSystem::requestAppointment pre ValidChannel", OclConstraints.validChannel(channel));
        int before = patient.getAppointments().size();
        Appointment appointment = new Appointment(nextId("APT"), patient, today(), channel);
        OclConstraints.enforce("LHMSystem::requestAppointment post AppointmentRecorded",
                OclConstraints.appointmentRecorded(appointment, patient, channel, before));
        return appointment;
    }

    /** Step 3: creates the course in the Pending state. */
    public TreatmentCourse startCourse(String appointmentId) {
        Appointment appointment = findAppointment(appointmentId);
        OclConstraints.enforce("LHMSystem::startCourse pre AppointmentExists", OclConstraints.exists(appointment));
        OclConstraints.enforce("LHMSystem::startCourse pre AppointmentHasNoCourse",
                OclConstraints.appointmentHasNoCourse(appointment));
        int before = courses.size();
        TreatmentCourse course = new TreatmentCourse(nextId("TC"), appointment.getPatient(), appointment, today());
        courses.add(course);
        OclConstraints.enforce("LHMSystem::startCourse post CoursePending",
                OclConstraints.courseStarted(course, appointment, courses, before));
        return course;
    }

    /**
     * Step 4: allocates the contact practitioner. When no practitioner is available (flow 4a, assumed)
     * the patient is notified, the Pending course is cancelled and null is returned.
     */
    public Practitioner allocatePractitioner(String courseId) {
        TreatmentCourse course = requirePendingCourse(courseId, "allocatePractitioner");
        OclConstraints.enforce("LHMSystem::allocatePractitioner pre NoContactYet", OclConstraints.noContactYet(course));
        boolean anyAvailable = practitioners.stream().anyMatch(Practitioner::isAvailable);
        Practitioner allocated = practitioners.stream().filter(Practitioner::isAvailable).findFirst().orElse(null);
        if (allocated != null) {
            course.setContactPractitioner(allocated);
            course.addInvolvement(allocated, "Contact practitioner");
        } else {
            sendNotification(courseId, "No practitioner is available for your appointment. "
                    + "The treatment course has been cancelled.");
            cancelCourse(courseId);
        }
        OclConstraints.enforce("LHMSystem::allocatePractitioner post ContactAllocated",
                OclConstraints.practitionerAllocated(course, allocated, anyAvailable));
        return allocated;
    }

    /** Step 5: the patient's courses that started in the interval, optionally for one category. */
    public List<TreatmentCourse> retrieveHistory(String patientId, String category, LocalDate from, LocalDate to) {
        Patient patient = findPatient(patientId);
        OclConstraints.enforce("LHMSystem::retrieveHistory pre PatientExists", OclConstraints.exists(patient));
        return patient.getCourseHistory(category, from, to);
    }

    /** Step 5: the allergies recorded for the course's patient, against which items are checked. */
    public List<Allergy> analyseAllergies(String courseId) {
        TreatmentCourse course = requireCourse(courseId, "analyseAllergies");
        return new ArrayList<>(course.getPatient().getMedicalRecord().getAllergies());
    }

    /** Step 6 (support method): sets the planned duration of the course. */
    public void setPlannedDuration(String courseId, int duration) {
        TreatmentCourse course = requireCourse(courseId, "setPlannedDuration");
        OclConstraints.enforce("LHMSystem::setPlannedDuration pre DurationPositive", OclConstraints.durationPositive(duration));
        course.setPlannedDuration(duration);
        OclConstraints.enforce("LHMSystem::setPlannedDuration post DurationSet", OclConstraints.durationSet(course, duration));
    }

    /** Step 6: adds a planned item; rejected when it conflicts with a recorded allergy. */
    public void addTreatmentItem(String courseId, TreatmentItem item) {
        TreatmentCourse course = requirePendingCourse(courseId, "addTreatmentItem");
        OclConstraints.enforce("LHMSystem::addTreatmentItem pre ItemNotNull", OclConstraints.exists(item));
        OclConstraints.enforce("LHMSystem::addTreatmentItem pre NoAllergyConflict",
                OclConstraints.noAllergyConflict(course, item));
        int before = course.getItems().size();
        course.addItem(item);
        OclConstraints.enforce("LHMSystem::addTreatmentItem post ItemAdded", OclConstraints.itemAdded(course, item, before));
    }

    /** Step 7: the contact practitioner estimates the cost; a valid insurance policy adds its surcharge. */
    public CostEstimate estimateCost(String courseId) {
        TreatmentCourse course = requirePendingCourse(courseId, "estimateCost");
        OclConstraints.enforce("LHMSystem::estimateCost pre HasItems", OclConstraints.hasItems(course));
        OclConstraints.enforce("LHMSystem::estimateCost pre HasContactPractitioner",
                OclConstraints.hasContactPractitioner(course));
        List<TreatmentItem> items = course.getItems();
        OclConstraints.enforce("Practitioner::estimateCost pre ItemsNotEmpty", OclConstraints.itemsNotEmpty(items));
        InsurancePolicy policy = course.getPatient().findValidPolicy().orElse(null);
        CostEstimate estimate = course.getContactPractitioner().estimateCost(items, policy);
        OclConstraints.enforce("Practitioner::estimateCost post EstimateMatchesItems",
                OclConstraints.estimateMatchesItems(items, estimate));
        course.setEstimate(estimate);
        OclConstraints.enforce("LHMSystem::estimateCost post EstimateProduced", OclConstraints.estimateProduced(course, estimate));
        OclConstraints.enforce("LHMSystem::estimateCost post FeeIsProviderCharges",
                OclConstraints.feeIsProviderCharges(course, estimate));
        OclConstraints.enforce("LHMSystem::estimateCost post SurchargeFromValidPolicy",
                OclConstraints.surchargeFromValidPolicy(course, estimate));
        OclConstraints.checkInvariants(estimate);
        return estimate;
    }

    /** Step 9 and flow 9a: records agreement (markAgreed) or refusal (cancelCourse). */
    public boolean recordPatientDecision(String courseId, boolean agreed) {
        TreatmentCourse course = requirePendingCourse(courseId, "recordPatientDecision");
        OclConstraints.enforce("LHMSystem::recordPatientDecision pre EstimateExists", OclConstraints.estimateExists(course));
        if (agreed) {
            CostEstimate estimate = course.getEstimate();
            OclConstraints.enforce("CostEstimate::markAgreed pre NotYetAgreed", OclConstraints.notYetAgreed(estimate));
            estimate.markAgreed();
            OclConstraints.enforce("CostEstimate::markAgreed post Agreed", OclConstraints.agreed(estimate));
        } else {
            cancelCourse(courseId);
        }
        OclConstraints.enforce("LHMSystem::recordPatientDecision post DecisionRecorded",
                OclConstraints.decisionRecorded(course, agreed, agreed));
        return agreed;
    }

    /**
     * Step 10: creates a TreatmentPayment whose settlement method depends on the payer (Bridge).
     * A patient payment is settled at once; an insurer payment waits for submitInsuranceClaim.
     */
    public Payment arrangePayment(String courseId, String payerType) {
        TreatmentCourse course = requirePendingCourse(courseId, "arrangePayment");
        OclConstraints.enforce("LHMSystem::arrangePayment pre EstimateAgreed", OclConstraints.estimateAgreed(course));
        OclConstraints.enforce("LHMSystem::arrangePayment pre ValidPayerType", OclConstraints.validPayerType(payerType));
        OclConstraints.enforce("LHMSystem::arrangePayment pre InsurerNeedsValidPolicy",
                OclConstraints.insurerNeedsValidPolicy(course, payerType));
        int before = course.getPayments().size();
        double amount = course.getEstimate().getTotalAmount();
        InsurancePolicy policy = null;
        SettlementMethod settlement;
        if (Payment.PAYER_INSURER.equals(payerType)) {
            policy = course.getPatient().findValidPolicy().get();
            settlement = new InsurerSettlement(policy.getInsurer());
        } else {
            settlement = new PatientSettlement();
        }
        TreatmentPayment payment = new TreatmentPayment(nextId("PAY"), course, amount, payerType, settlement);
        payment.setPolicy(policy);
        course.addPayment(payment);
        if (Payment.PAYER_PATIENT.equals(payerType)) {
            payment.settle();
        }
        OclConstraints.enforce("LHMSystem::arrangePayment post PaymentRecorded",
                OclConstraints.paymentRecorded(course, payment, payerType, before));
        OclConstraints.checkInvariants(payment);
        return payment;
    }

    /** Flows 10a and 10b: submits the claim; false means the insurer rejected it. */
    public boolean submitInsuranceClaim(String paymentId) {
        Payment payment = findPayment(paymentId);
        OclConstraints.enforce("LHMSystem::submitInsuranceClaim pre PaymentExists", OclConstraints.exists(payment));
        OclConstraints.enforce("LHMSystem::submitInsuranceClaim pre ClaimableInsurerPayment",
                OclConstraints.claimableInsurerPayment(payment));
        OclConstraints.enforce("LHMSystem::submitInsuranceClaim pre PolicyIsValid", OclConstraints.policyIsValid(payment));
        boolean accepted = payment.settle();
        OclConstraints.enforce("LHMSystem::submitInsuranceClaim post ClaimOutcome",
                OclConstraints.claimOutcome(payment, accepted));
        return accepted;
    }

    /** Step 11: Pending to Active, once the business rules BR1 to BR3 and the payment are satisfied. */
    public void activateCourse(String courseId) {
        TreatmentCourse course = requirePendingCourse(courseId, "activateCourse");
        OclConstraints.enforce("LHMSystem::activateCourse pre ReadyToActivate", OclConstraints.readyToActivate(course));
        OclConstraints.enforce("LHMSystem::activateCourse pre PaymentSettled", OclConstraints.paymentSettled(course));
        course.activate();
        OclConstraints.enforce("LHMSystem::activateCourse post CourseActive", OclConstraints.courseActive(course));
        OclConstraints.checkInvariants(course);
    }

    /** Flows 4a and 9a: Pending to Cancelled. */
    public void cancelCourse(String courseId) {
        TreatmentCourse course = requirePendingCourse(courseId, "cancelCourse");
        course.cancel();
        OclConstraints.enforce("LHMSystem::cancelCourse post CourseCancelled", OclConstraints.courseCancelled(course));
    }

    /** Step 12: notifies the patient and every practitioner involved in the course. */
    public void sendNotification(String courseId, String message) {
        TreatmentCourse course = requireCourse(courseId, "sendNotification");
        OclConstraints.enforce("LHMSystem::sendNotification pre MessageNotBlank", OclConstraints.messageNotBlank(message));
        deliver(course.getPatient(), message);
        course.getInvolvements().forEach(i -> deliver(i.getPractitioner(), message));
        OclConstraints.enforce("LHMSystem::sendNotification post NotificationDelivered",
                OclConstraints.notificationDelivered(course, message));
    }

    /** Support overload: notifies one recipient only (for example the practitioner in flow 5a). */
    public void sendNotification(String courseId, String message, Person recipient) {
        requireCourse(courseId, "sendNotification");
        OclConstraints.enforce("LHMSystem::sendNotification pre MessageNotBlank", OclConstraints.messageNotBlank(message));
        OclConstraints.enforce("LHMSystem::sendNotification pre RecipientExists", OclConstraints.exists(recipient));
        deliver(recipient, message);
    }
}
