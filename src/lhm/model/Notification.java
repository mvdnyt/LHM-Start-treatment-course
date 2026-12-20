package lhm.model;

import java.time.LocalDate;

/** A message addressed to one Person ("is addressed to", multiplicity 1 recipient). */
public class Notification {

    private final String notificationId;
    private final String message;
    private final Person recipient;
    private LocalDate sentDate;

    public Notification(String notificationId, String message, Person recipient) {
        this.notificationId = notificationId;
        this.message = message;
        this.recipient = recipient;
        if (recipient != null) {
            recipient.addNotification(this);
        }
    }

    public String getNotificationId() { return notificationId; }
    public String getMessage() { return message; }
    public Person getRecipient() { return recipient; }
    public LocalDate getSentDate() { return sentDate; }

    /** UML operation send(): simulates delivery and returns true when the notification could be sent. */
    public boolean send() {
        if (recipient == null || message == null || message.isBlank()) {
            return false;
        }
        sentDate = LocalDate.now();
        return true;
    }
}
