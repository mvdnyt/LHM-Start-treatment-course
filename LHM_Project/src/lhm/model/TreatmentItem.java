package lhm.model;

/**
 * One service within a treatment course (UML: TreatmentItem, abstract).
 * Abstraction and polymorphism: subclasses supply their own cost rule and category.
 */
public abstract class TreatmentItem {

    /** Case-study categories of treatment item. */
    public static final String CAT_OPERATIONS = "Operations and vaccinations";
    public static final String CAT_CONSULTATIONS = "Consultations and check-up";
    public static final String CAT_MEDICINE = "Medicine";
    public static final String CAT_REPORTS = "Clinical reports and documents";
    public static final String CAT_PRESCRIPTIONS = "Prescriptions";

    private final String itemId;
    private final String description;
    private final double baseCost;
    private final double providerCharge;

    protected TreatmentItem(String itemId, String description, double baseCost, double providerCharge) {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("itemId is required");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("description is required");
        }
        if (baseCost < 0 || providerCharge < 0) {
            throw new IllegalArgumentException("costs must not be negative");
        }
        this.itemId = itemId;
        this.description = description;
        this.baseCost = baseCost;
        this.providerCharge = providerCharge;
    }

    public String getItemId() { return itemId; }
    public String getDescription() { return description; }
    public double getBaseCost() { return baseCost; }
    /** Additional charge set by an external medical service provider (case study); 0 when none. */
    public double getProviderCharge() { return providerCharge; }

    /** UML operation calculateCost(): the cost of this item, excluding the provider charge. */
    public abstract double calculateCost();

    /** Added to the UML: the case-study category of this item (used for history and surcharges). */
    public abstract String getCategory();
}
