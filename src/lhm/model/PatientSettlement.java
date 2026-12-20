package lhm.model;

/** Bridge role: ConcreteImplementorA. The patient settles the payment directly. */
public class PatientSettlement implements SettlementMethod {

    @Override
    public boolean processSettlement(Payment payment) {
        return payment != null && Payment.PAYER_PATIENT.equals(payment.getPayerType());
    }
}
