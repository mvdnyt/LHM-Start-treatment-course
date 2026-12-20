package lhm.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A patient's medical history. Composition: it owns its Allergy objects. */
public class MedicalRecord {

    private final String recordId;
    private String summary = "";
    private final List<Allergy> allergies = new ArrayList<>();

    public MedicalRecord(String recordId) { this.recordId = recordId; }

    public String getRecordId() { return recordId; }
    public String getSummary() { return summary; }

    /** UML operation getAllergies(). */
    public List<Allergy> getAllergies() { return Collections.unmodifiableList(allergies); }

    /** UML operation addEntry(): append a note to the history summary. */
    public void addEntry(String note) {
        summary = summary.isEmpty() ? note : summary + "; " + note;
    }

    /** Allergies are created here only, so they cannot exist without a record (composition). */
    public Allergy addAllergy(String substance, String severity) {
        Allergy allergy = new Allergy(substance, severity);
        allergies.add(allergy);
        return allergy;
    }
}
