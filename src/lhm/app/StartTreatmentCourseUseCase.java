package lhm.app;

import java.io.PrintStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lhm.model.Allergy;
import lhm.model.Appointment;
import lhm.model.CostEstimate;
import lhm.model.Patient;
import lhm.model.Payment;
import lhm.model.Practitioner;
import lhm.model.TreatmentCourse;
import lhm.model.TreatmentItem;
import lhm.service.LHMSystem;

/**
 * Use case UC-01 Start Treatment Course. It orchestrates the scenario in the order of the
 * sequence diagram, through the 14 operations of LHMSystem, and covers the alternative flows
 * 4a, 5a, 9a, 10a and 10b. There is no GUI: the Request stands in for the actors' choices.
 */
public class StartTreatmentCourseUseCase {

    /** How the use case ended. */
    public enum Outcome { STARTED, NO_PRACTITIONER, ESTIMATE_DECLINED, NO_VALID_ITEMS }

    /** The choices of the patient and practitioner, which a GUI would otherwise supply. */
    public static final class Request {
        private final String patientName;
        private final String patientEmail;
        private final String channel;
        private final List<TreatmentItem> plannedItems;
        private final int plannedDuration;
        private final String payerType;
        private boolean patientAgrees = true;
        private boolean notifyOnActivation = false;

        public Request(String patientName, String patientEmail, String channel,
                       List<TreatmentItem> plannedItems, int plannedDuration, String payerType) {
            this.patientName = patientName;
            this.patientEmail = patientEmail;
            this.channel = channel;
            this.plannedItems = new ArrayList<>(plannedItems);
            this.plannedDuration = plannedDuration;
            this.payerType = payerType;
        }

        /** Whether the patient agrees the estimate (default true). */
        public Request patientAgrees(boolean agrees) { this.patientAgrees = agrees; return this; }
        /** Whether the optional final notification (step 12) is sent (default false). */
        public Request notifyOnActivation(boolean notify) { this.notifyOnActivation = notify; return this; }
    }

    private final LHMSystem system;
    private final PrintStream out;

    private Patient patient;
    private TreatmentCourse course;
    private CostEstimate estimate;
    private Payment payment;
    private List<TreatmentCourse> history = new ArrayList<>();
    private final List<TreatmentItem> rejectedItems = new ArrayList<>();
    private boolean claimRejected;

    /** A silent use case (used by the tests). */
    public StartTreatmentCourseUseCase(LHMSystem system) {
        this(system, null);
    }

    /** A use case that prints a readable log of each step to the stream. */
    public StartTreatmentCourseUseCase(LHMSystem system, PrintStream out) {
        this.system = system;
        this.out = out;
    }

    // State of the last run
    public Patient getPatient() { return patient; }
    public TreatmentCourse getCourse() { return course; }
    public CostEstimate getEstimate() { return estimate; }
    public Payment getPayment() { return payment; }
    public List<TreatmentCourse> getHistory() { return Collections.unmodifiableList(history); }
    public List<TreatmentItem> getRejectedItems() { return Collections.unmodifiableList(rejectedItems); }
    public boolean wasClaimRejected() { return claimRejected; }

    private void log(String line) {
        if (out != null) {
            out.println("  " + line);
        }
    }

    /** Runs the scenario once and returns how it ended. */
    public Outcome execute(Request request) {
        resetState();

        // Steps 1 and 2: find or create the patient record, then record the appointment request.
        // (In the sequence diagram registerPatient is drawn after requestAppointment; the code registers
        // first because requestAppointment needs the patient's identifier. See deviations in the report.)
        patient = system.findPatientByEmail(request.patientEmail).orElse(null);
        if (patient == null) {
            patient = system.registerPatient(request.patientName, request.patientEmail);
            log("[2] New patient registered: " + patient.getName() + " (" + patient.getPersonId() + ")");
        } else {
            log("[2] Existing patient found: " + patient.getName() + " (" + patient.getPersonId() + ")");
        }
        Appointment appointment = system.requestAppointment(patient.getPersonId(), request.channel);
        log("[1] Appointment " + appointment.getAppointmentId() + " requested (" + appointment.getChannel() + ")");

        // Step 3: Pending course.
        course = system.startCourse(appointment.getAppointmentId());
        log("[3] Course " + course.getCourseId() + " created, status " + course.getStatus());

        // Step 4 and flow 4a: allocate the contact practitioner.
        Practitioner contact = system.allocatePractitioner(course.getCourseId());
        if (contact == null) {
            log("[4a] No practitioner available: patient notified, course " + course.getStatus());
            return Outcome.NO_PRACTITIONER;
        }
        log("[4] Contact practitioner: " + contact.getName() + " (" + contact.getRole() + ")");

        // Step 5: history by category and interval, then allergy analysis.
        LocalDate today = system.today();
        history = system.retrieveHistory(patient.getPersonId(), null, today.minusYears(5), today.minusDays(1));
        List<Allergy> allergies = system.analyseAllergies(course.getCourseId());
        log("[5] History retrieved: " + history.size() + " earlier course(s); recorded allergies: " + allergies.size());

        // Step 6 and flow 5a: the practitioner selects the items (loop); conflicting items are alerted and dropped.
        for (TreatmentItem item : request.plannedItems) {
            List<Allergy> conflicts = system.findAllergyConflicts(course.getCourseId(), item);
            if (!conflicts.isEmpty()) {
                Allergy allergy = conflicts.get(0);
                rejectedItems.add(item);
                system.sendNotification(course.getCourseId(),
                        "Allergy conflict: '" + item.getDescription() + "' conflicts with the recorded "
                                + allergy.getSubstance() + " allergy (" + allergy.getSeverity() + ") of "
                                + patient.getName() + ". Please revise the items.", contact);
                log("[5a] Allergy alert sent to " + contact.getName() + ": '" + item.getDescription()
                        + "' conflicts with " + allergy.getSubstance() + "; item removed");
                continue;
            }
            system.addTreatmentItem(course.getCourseId(), item);
            log("[6] Item added: " + item.getDescription() + " (" + item.getCategory() + ")");
        }
        if (course.getItems().isEmpty()) {
            system.cancelCourse(course.getCourseId());
            log("[6] No valid items remain (BR3): course " + course.getStatus());
            return Outcome.NO_VALID_ITEMS;
        }
        system.setPlannedDuration(course.getCourseId(), request.plannedDuration);

        // Steps 7 and 8: estimate and present it.
        estimate = system.estimateCost(course.getCourseId());
        log(String.format("[7] Estimate %s: items %.2f + fee %.2f + surcharge %.2f = total %.2f",
                estimate.getEstimateId(), estimate.getItemTotal(), estimate.getFee(),
                estimate.getSurcharge(), estimate.getTotalAmount()));
        log("[8] Estimate presented to " + patient.getName());

        // Step 9 and flow 9a: the patient's decision.
        patient.setAcceptsEstimates(request.patientAgrees);
        boolean agreed = patient.agreeToEstimate(estimate);
        system.recordPatientDecision(course.getCourseId(), agreed);
        if (!agreed) {
            log("[9a] Patient declined the estimate: course " + course.getStatus());
            return Outcome.ESTIMATE_DECLINED;
        }
        log("[9] Patient agreed the estimate (BR1 satisfied)");

        // Step 10 and flows 10a and 10b: payment.
        arrangePayment(request.payerType);

        // Step 11: activate.
        system.activateCourse(course.getCourseId());
        log("[11] Course " + course.getCourseId() + " is now " + course.getStatus());

        // Step 12: optional notification.
        if (request.notifyOnActivation) {
            system.sendNotification(course.getCourseId(),
                    "Your treatment course " + course.getCourseId() + " has started.");
            log("[12] Notification sent to the patient and the involved practitioners");
        }
        return Outcome.STARTED;
    }

    private void arrangePayment(String requestedPayer) {
        String payer = requestedPayer;
        if (Payment.PAYER_INSURER.equals(payer) && patient.findValidPolicy().isEmpty()) {
            // Assumption A-USE-1: no valid policy means the policy cannot be verified, so the patient pays.
            log("[10a] No valid insurance policy for " + patient.getName() + ": the patient becomes payer");
            payer = Payment.PAYER_PATIENT;
        }
        payment = system.arrangePayment(course.getCourseId(), payer);
        if (Payment.PAYER_INSURER.equals(payer)) {
            log("[10a] Policy verified; claim of " + String.format("%.2f", payment.getAmount())
                    + " submitted under " + payment.getPolicy().getPolicyNumber());
            boolean accepted = system.submitInsuranceClaim(payment.getPaymentId());
            if (accepted) {
                log("[10a] Insurer approved the claim: payment " + payment.getStatus());
            } else {
                claimRejected = true;
                log("[10b] Insurer rejected the claim (payment " + payment.getStatus() + "): the patient becomes payer");
                payment = system.arrangePayment(course.getCourseId(), Payment.PAYER_PATIENT);
                log("[10] Patient payment " + payment.getPaymentId() + " " + payment.getStatus());
            }
        } else {
            log("[10] Patient payment " + payment.getPaymentId() + " of "
                    + String.format("%.2f", payment.getAmount()) + " " + payment.getStatus());
        }
    }

    private void resetState() {
        patient = null;
        course = null;
        estimate = null;
        payment = null;
        history = new ArrayList<>();
        rejectedItems.clear();
        claimRejected = false;
    }
}
