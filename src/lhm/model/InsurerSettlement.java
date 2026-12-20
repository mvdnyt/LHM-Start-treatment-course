package lhm.model;

/** Bridge role: ConcreteImplementorB. The payment is settled by a claim to the insurer. */
public class InsurerSettlement implements SettlementMethod {

    private final Insurer insurer;

    public InsurerSettlement(Insurer insurer) {
        if (insurer == null) {
            throw new IllegalArgumentException("insurer is required");
        }
        this.insurer = insurer;
    }

    @Override
    public boolean processSettlement(Payment payment) {
        return payment != null
                && Payment.PAYER_INSURER.equals(payment.getPayerType())
                && insurer.processClaim(payment);
    }
}
