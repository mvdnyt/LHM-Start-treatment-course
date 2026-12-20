package lhm.model;

/** A recorded allergy. Its constructor is package-private because MedicalRecord owns it. */
public class Allergy {

    private final String substance;
    private final String severity;

    Allergy(String substance, String severity) {
        this.substance = substance;
        this.severity = severity;
    }

    public String getSubstance() { return substance; }
    public String getSeverity() { return severity; }

    /** UML operation conflictsWith(item): true when the item's description mentions the substance. */
    public boolean conflictsWith(TreatmentItem item) {
        return item != null && item.getDescription().toLowerCase().contains(substance.toLowerCase());
    }
}
