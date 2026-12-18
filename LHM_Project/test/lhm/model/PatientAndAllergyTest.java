package lhm.model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import lhm.app.SeedData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Patient, MedicalRecord, Allergy, Person and Notification. */
class PatientAndAllergyTest {

    private SeedData seed;

    @BeforeEach
    void setUp() {
        seed = SeedData.create();
    }

    @Test
    @DisplayName("Allergy.conflictsWith matches the substance in the item description, ignoring case")
    void allergyConflict() {
        Allergy penicillin = seed.alice.getMedicalRecord().getAllergies().get(0);
        assertAll(
                () -> assertTrue(penicillin.conflictsWith(SeedData.penicillin())),
                () -> assertTrue(penicillin.conflictsWith(new Medicine("M", "PENICILLIN syrup", 1, 0, "d", 1))),
                () -> assertFalse(penicillin.conflictsWith(SeedData.ibuprofen())),
                () -> assertFalse(penicillin.conflictsWith(null)));
    }

    @Test
    @DisplayName("Every patient owns exactly one medical record (composition)")
    void patientOwnsRecord() {
        assertNotNull(seed.dan.getMedicalRecord());
        assertNotSame(seed.dan.getMedicalRecord(), seed.eve.getMedicalRecord());
        assertEquals("MR-" + seed.dan.getPersonId(), seed.dan.getMedicalRecord().getRecordId());
    }

    @Test
    @DisplayName("The allergy list cannot be changed from outside the record")
    void allergiesAreReadOnly() {
        assertThrows(UnsupportedOperationException.class,
                () -> seed.alice.getMedicalRecord().getAllergies().clear());
    }

    @Test
    @DisplayName("addEntry builds the history summary")
    void addEntry() {
        MedicalRecord record = seed.dan.getMedicalRecord();
        record.addEntry("Fracture 2024");
        record.addEntry("Vaccinated 2025");
        assertEquals("Fracture 2024; Vaccinated 2025", record.getSummary());
    }

    @Test
    @DisplayName("History by interval: both end dates are inclusive")
    void historyByInterval() {
        LocalDate d = LocalDate.of(2025, 3, 10);
        assertAll(
                () -> assertEquals(1, seed.alice.getCourseHistory(null, d, d).size()),
                () -> assertEquals(2, seed.alice.getCourseHistory(null, LocalDate.of(2024, 6, 1), d).size()),
                () -> assertEquals(0, seed.alice.getCourseHistory(null, d.plusDays(1), d.plusYears(1)).size()));
    }

    @Test
    @DisplayName("History by category returns only courses that contain an item of that category")
    void historyByCategory() {
        LocalDate from = LocalDate.of(2024, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 1);
        assertAll(
                () -> assertEquals("TC-H01", seed.alice.getCourseHistory(TreatmentItem.CAT_OPERATIONS, from, to).get(0).getCourseId()),
                () -> assertEquals("TC-H02", seed.alice.getCourseHistory(TreatmentItem.CAT_CONSULTATIONS, from, to).get(0).getCourseId()),
                () -> assertTrue(seed.alice.getCourseHistory(TreatmentItem.CAT_REPORTS, from, to).isEmpty()));
    }

    @Test
    @DisplayName("agreeToEstimate follows the patient's simulated answer and rejects a missing estimate")
    void agreeToEstimate() {
        CostEstimate e = new CostEstimate("E1", 1, 0, 0);
        assertTrue(seed.dan.agreeToEstimate(e));
        seed.dan.setAcceptsEstimates(false);
        assertFalse(seed.dan.agreeToEstimate(e));
        assertFalse(seed.dan.agreeToEstimate(null));
    }

    @Test
    @DisplayName("findValidPolicy skips an expired policy")
    void findValidPolicy() {
        assertTrue(seed.alice.findValidPolicy().isPresent());
        assertTrue(seed.bob.findValidPolicy().isEmpty());
        assertTrue(seed.dan.findValidPolicy().isEmpty());
    }

    @Test
    @DisplayName("Person validates its identity and builds contact details")
    void personValidation() {
        assertThrows(IllegalArgumentException.class, () -> new Patient("", "Name", "a@b", "1"));
        assertThrows(IllegalArgumentException.class, () -> new Patient("P", " ", "a@b", "1"));
        assertEquals("alice.morgan@example.com | 020 7946 0201", seed.alice.getContactDetails());
    }

    @Test
    @DisplayName("Notification.send() succeeds with a recipient and text, and fails without them")
    void notificationSend() {
        Notification ok = new Notification("N1", "Hello", seed.dan);
        Notification blank = new Notification("N2", "  ", seed.dan);
        Notification noRecipient = new Notification("N3", "Hello", null);
        assertAll(
                () -> assertTrue(ok.send()),
                () -> assertNotNull(ok.getSentDate()),
                () -> assertFalse(blank.send()),
                () -> assertNull(blank.getSentDate()),
                () -> assertFalse(noRecipient.send()),
                () -> assertEquals(2, seed.dan.getNotifications().size()));
    }
}
