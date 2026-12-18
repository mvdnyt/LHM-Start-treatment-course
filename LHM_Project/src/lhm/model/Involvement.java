package lhm.model;

import java.time.LocalDate;

/** Association class between TreatmentCourse and Practitioner (many-to-many "involves"). */
public class Involvement {

    private final TreatmentCourse course;
    private final Practitioner practitioner;
    private final String role;
    private final LocalDate sinceDate;

    Involvement(TreatmentCourse course, Practitioner practitioner, String role, LocalDate sinceDate) {
        this.course = course;
        this.practitioner = practitioner;
        this.role = role;
        this.sinceDate = sinceDate;
    }

    public TreatmentCourse getCourse() { return course; }
    public Practitioner getPractitioner() { return practitioner; }
    public String getRole() { return role; }
    public LocalDate getSinceDate() { return sinceDate; }
}
