package lhm.model;

/** Bridge role: Implementor. Every way of settling a payment implements this single operation. */
public interface SettlementMethod {

    /** Attempts to settle the payment and returns true when the settlement succeeds. */
    boolean processSettlement(Payment payment);
}
