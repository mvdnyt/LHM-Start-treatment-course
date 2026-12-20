package lhm.model;

/** An operation or vaccination. Cost rule: baseCost. */
public class Procedure extends TreatmentItem {

    private final String procedureType;

    public Procedure(String itemId, String description, double baseCost, double providerCharge, String procedureType) {
        super(itemId, description, baseCost, providerCharge);
        this.procedureType = procedureType;
    }

    public String getProcedureType() { return procedureType; }

    @Override
    public double calculateCost() { return getBaseCost(); }

    @Override
    public String getCategory() { return CAT_OPERATIONS; }
}
