package lhm.model;

/** Medicine or tablets. Cost rule: baseCost x quantity. */
public class Medicine extends TreatmentItem {

    private final String dosage;
    private final int quantity;

    public Medicine(String itemId, String description, double baseCost, double providerCharge, String dosage, int quantity) {
        super(itemId, description, baseCost, providerCharge);
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1");
        }
        this.dosage = dosage;
        this.quantity = quantity;
    }

    public String getDosage() { return dosage; }
    public int getQuantity() { return quantity; }

    @Override
    public double calculateCost() { return getBaseCost() * quantity; }

    @Override
    public String getCategory() { return CAT_MEDICINE; }
}
