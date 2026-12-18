package lhm.model;

/** A consultant. Overrides getRole(). */
public class Consultant extends Practitioner {

    private final String department;

    public Consultant(String personId, String name, String email, String phone,
                      String specialty, boolean available, String department) {
        super(personId, name, email, phone, specialty, available);
        this.department = department;
    }

    public String getDepartment() { return department; }

    @Override
    public String getRole() { return "Consultant"; }
}
