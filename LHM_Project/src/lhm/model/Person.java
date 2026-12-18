package lhm.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Abstract superclass of everyone LHM keeps contact details for (UML: Person).
 * Abstraction: it captures what Patient and Practitioner share and is never instantiated.
 * Association: one Person receives 0..* Notifications ("is addressed to").
 */
public abstract class Person {

    private final String personId;
    private String name;
    private String email;
    private String phone;
    private final List<Notification> notifications = new ArrayList<>();

    protected Person(String personId, String name, String email, String phone) {
        if (personId == null || personId.isBlank()) {
            throw new IllegalArgumentException("personId is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        this.personId = personId;
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    public String getPersonId() { return personId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    /** UML operation getContactDetails(): e-mail and telephone in one string. */
    public String getContactDetails() { return email + " | " + phone; }

    /** Notifications addressed to this person (read-only view). */
    public List<Notification> getNotifications() { return Collections.unmodifiableList(notifications); }

    /** Package-private: only Notification registers itself with its recipient. */
    void addNotification(Notification notification) { notifications.add(notification); }
}
