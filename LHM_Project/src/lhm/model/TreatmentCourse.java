package lhm.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The central entity (UML: TreatmentCourse). It protects its own state machine:
 * Pending to Active, or Pending to Cancelled. Business rules that span several objects
 * are OCL constraints in lhm.ocl, enforced by LHMSystem.
 * Composition: it owns its items and its estimate.
 */
public final class TreatmentCourse {

    public static final String PENDING = "Pending";
    public static final String ACTIVE = "Active";
    public static final String CANCELLED = "Cancelled";

    private final String courseId;
    private final LocalDate startDate;
    private int plannedDuration;
    private String status = PENDING;

    private final Patient patient;
    private final Appointment appointment;
    private Practitioner contactPractitioner;
    private final List<Involvement> involvements = new ArrayList<>();
    private final List<TreatmentItem> items = new ArrayList<>();
    private CostEstimate estimate;
    private final List<Payment> payments = new ArrayList<>();

    /** The appointment may be null for a course created outside the appointment flow (for example seed history). */
    public TreatmentCourse(String courseId, Patient patient, Appointment appointment, LocalDate startDate) {
        if (patient == null || startDate == null) {
            throw new IllegalArgumentException("patient and startDate are required");
        }
        this.courseId = courseId;
        this.patient = patient;
        this.appointment = appointment;
        this.startDate = startDate;
        patient.addCourse(this);
        if (appointment != null) {
            appointment.opened(this);
        }
    }

    public String getCourseId() { return courseId; }
    public LocalDate getStartDate() { return startDate; }
    public int getPlannedDuration() { return plannedDuration; }
    public String getStatus() { return status; }
    public Patient getPatient() { return patient; }
    public Appointment getAppointment() { return appointment; }
    public Practitioner getContactPractitioner() { return contactPractitioner; }
    public List<Involvement> getInvolvements() { return Collections.unmodifiableList(involvements); }
    public List<TreatmentItem> getItems() { return Collections.unmodifiableList(items); }
    public CostEstimate getEstimate() { return estimate; }
    public List<Payment> getPayments() { return Collections.unmodifiableList(payments); }

    /** The duration may be set at any time and changed while the course is not cancelled (case study). */
    public void setPlannedDuration(int plannedDuration) {
        requireNotCancelled();
        if (plannedDuration < 0) {
            throw new IllegalArgumentException("plannedDuration must not be negative");
        }
        this.plannedDuration = plannedDuration;
    }

    /** UML operation addItem(item): items can be added to a Pending course only. */
    public void addItem(TreatmentItem item) {
        requirePending("add an item");
        if (item == null) {
            throw new IllegalArgumentException("item is required");
        }
        items.add(item);
    }

    /** UML operation calculateItemTotal(): polymorphic sum over a mixed list of items. */
    public double calculateItemTotal() {
        double total = 0;
        for (TreatmentItem item : items) {
            total += item.calculateCost();
        }
        return total;
    }

    /** UML operation setContactPractitioner(p). */
    public void setContactPractitioner(Practitioner p) {
        requirePending("set the contact practitioner");
        if (p == null) {
            throw new IllegalArgumentException("practitioner is required");
        }
        this.contactPractitioner = p;
    }

    /** Records that a practitioner is involved in the course (association class Involvement). */
    public Involvement addInvolvement(Practitioner p, String role) {
        if (p == null) {
            throw new IllegalArgumentException("practitioner is required");
        }
        for (Involvement existing : involvements) {
            if (existing.getPractitioner() == p) {
                throw new IllegalArgumentException(p.getName() + " is already involved in " + courseId);
            }
        }
        Involvement involvement = new Involvement(this, p, role, startDate);
        involvements.add(involvement);
        return involvement;
    }

    /** Replaces the estimate while the course is Pending and the current estimate is not yet agreed. */
    public void setEstimate(CostEstimate newEstimate) {
        requirePending("set the estimate");
        if (newEstimate == null) {
            throw new IllegalArgumentException("estimate is required");
        }
        if (estimate != null && estimate.isAgreed()) {
            throw new IllegalStateException("an agreed estimate cannot be replaced");
        }
        this.estimate = newEstimate;
    }

    /** Association "is settled by": records a payment arrangement for this course. */
    public void addPayment(Payment payment) {
        requireNotCancelled();
        if (payment == null) {
            throw new IllegalArgumentException("payment is required");
        }
        payments.add(payment);
    }

    /** UML operation activate(): Pending to Active. */
    public void activate() {
        requirePending("activate");
        status = ACTIVE;
    }

    /** UML operation cancel(): Pending to Cancelled. */
    public void cancel() {
        requirePending("cancel");
        status = CANCELLED;
    }

    private void requirePending(String action) {
        if (!PENDING.equals(status)) {
            throw new IllegalStateException("cannot " + action + ": course " + courseId + " is " + status);
        }
    }

    private void requireNotCancelled() {
        if (CANCELLED.equals(status)) {
            throw new IllegalStateException("course " + courseId + " is Cancelled");
        }
    }
}
