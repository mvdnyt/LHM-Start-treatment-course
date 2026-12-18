package lhm.model;

/**
 * Bridge role: Abstraction. A payment holds a SettlementMethod (the Implementor) and delegates
 * settle() to it, so the kind of payment and the way it is settled vary independently.
 */
public class Payment {

    public static final String UNSETTLED = "Unsettled";
    public static final String SETTLED = "Settled";
    public static final String REJECTED = "Rejected";

    public static final String PAYER_PATIENT = "Patient";
    public static final String PAYER_INSURER = "Insurer";

    private final String paymentId;
    private final double amount;
    private final String payerType;
    private String status = UNSETTLED;
    private SettlementMethod settlement;
    private InsurancePolicy policy;

    public Payment(String paymentId, double amount, String payerType, SettlementMethod settlement) {
        if (settlement == null) {
            throw new IllegalArgumentException("settlement method is required");
        }
        this.paymentId = paymentId;
        this.amount = amount;
        this.payerType = payerType;
        this.settlement = settlement;
    }

    public String getPaymentId() { return paymentId; }
    public double getAmount() { return amount; }
    public String getPayerType() { return payerType; }
    public String getStatus() { return status; }
    public SettlementMethod getSettlement() { return settlement; }

    /** Association "is claimed under": the policy a claim is made against, or null (0..1). */
    public InsurancePolicy getPolicy() { return policy; }
    public void setPolicy(InsurancePolicy policy) { this.policy = policy; }

    /** Swaps the implementor at run time; allowed only while the payment is unsettled. */
    public void setSettlement(SettlementMethod settlement) {
        if (settlement == null) {
            throw new IllegalArgumentException("settlement method is required");
        }
        if (!UNSETTLED.equals(status)) {
            throw new IllegalStateException("payment " + paymentId + " is already " + status);
        }
        this.settlement = settlement;
    }

    /** UML operation settle(): delegates to the settlement method (the bridge). */
    public boolean settle() {
        if (!UNSETTLED.equals(status)) {
            throw new IllegalStateException("payment " + paymentId + " is already " + status);
        }
        boolean succeeded = settlement.processSettlement(this);
        status = succeeded ? SETTLED : REJECTED;
        return succeeded;
    }
}
