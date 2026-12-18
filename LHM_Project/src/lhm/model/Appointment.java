package lhm.model;

import java.time.LocalDate;

/** A walk-in or on-line request for an appointment. Opens at most one TreatmentCourse (0..1). */
public final class Appointment {

    public static final String WALK_IN = "Walk-in";
    public static final String ONLINE = "On-line";

    private final String appointmentId;
    private final Patient patient;
    private final LocalDate requestDate;
    private final String channel;
    private TreatmentCourse course;

    public Appointment(String appointmentId, Patient patient, LocalDate requestDate, String channel) {
        if (patient == null) {
            throw new IllegalArgumentException("patient is required");
        }
        this.appointmentId = appointmentId;
        this.patient = patient;
        this.requestDate = requestDate;
        this.channel = channel;
        patient.addAppointment(this);
    }

    public String getAppointmentId() { return appointmentId; }
    public Patient getPatient() { return patient; }
    public String getChannel() { return channel; }
    public LocalDate getRequestDate() { return requestDate; }
    /** The course this appointment opened, or null (multiplicity 0..1). */
    public TreatmentCourse getCourse() { return course; }

    /** Called by the TreatmentCourse constructor; an appointment opens one course only. */
    void opened(TreatmentCourse newCourse) {
        if (course != null) {
            throw new IllegalStateException("appointment " + appointmentId + " has already opened a course");
        }
        course = newCourse;
    }
}
