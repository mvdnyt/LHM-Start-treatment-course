package lhm.model;

/** A clinical report or attached document. Cost rule: baseCost. */
public class ClinicalReport extends TreatmentItem {

    private final String documentRef;

    public ClinicalReport(String itemId, String description, double baseCost, double providerCharge, String documentRef) {
        super(itemId, description, baseCost, providerCharge);
        this.documentRef = documentRef;
    }

    public String getDocumentRef() { return documentRef; }

    @Override
    public double calculateCost() { return getBaseCost(); }

    @Override
    public String getCategory() { return CAT_REPORTS; }
}
