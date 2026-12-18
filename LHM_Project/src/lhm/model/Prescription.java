package lhm.model;

/** A prescription. Cost rule: baseCost, plus 5.0 when repeats are allowed. */
public class Prescription extends TreatmentItem {

    /** Extra charge for a repeat prescription (assumption A-COST-2). */
    public static final double REPEAT_SURCHARGE = 5.0;

    private final boolean repeatAllowed;

    public Prescription(String itemId, String description, double baseCost, double providerCharge, boolean repeatAllowed) {
        super(itemId, description, baseCost, providerCharge);
        this.repeatAllowed = repeatAllowed;
    }

    public boolean isRepeatAllowed() { return repeatAllowed; }

    @Override
    public double calculateCost() { return repeatAllowed ? getBaseCost() + REPEAT_SURCHARGE : getBaseCost(); }

    @Override
    public String getCategory() { return CAT_PRESCRIPTIONS; }
}
