package lhm.model;

/** A surgeon. Overrides getRole(). */
public class Surgeon extends Practitioner {

    private final String operatingSpecialty;

    public Surgeon(String personId, String name, String email, String phone,
                   String specialty, boolean available, String operatingSpecialty) {
        super(personId, name, email, phone, specialty, available);
        this.operatingSpecialty = operatingSpecialty;
    }

    public String getOperatingSpecialty() { return operatingSpecialty; }

    @Override
    public String getRole() { return "Surgeon"; }
}
