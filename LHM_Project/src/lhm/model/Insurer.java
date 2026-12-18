package lhm.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The (external, assumed) insurer that issues policies and processes claims. */
public class Insurer {

    private final String insurerId;
    private final String name;
    private final List<InsurancePolicy> policies = new ArrayList<>();

    public Insurer(String insurerId, String name) {
        this.insurerId = insurerId;
        this.name = name;
    }

    public String getInsurerId() { return insurerId; }
    public String getName() { return name; }
    public List<InsurancePolicy> getPolicies() { return Collections.unmodifiableList(policies); }

    /** Factory for the association "is issued by" (1 insurer to 0..* policies). */
    public InsurancePolicy issuePolicy(String policyNumber, double coverageLimit, LocalDate validUntil) {
        if (findPolicy(policyNumber) != null) {
            throw new IllegalArgumentException("policy " + policyNumber + " already issued");
        }
        InsurancePolicy policy = new InsurancePolicy(this, policyNumber, coverageLimit, validUntil);
        policies.add(policy);
        return policy;
    }

    private InsurancePolicy findPolicy(String policyNumber) {
        for (InsurancePolicy policy : policies) {
            if (policy.getPolicyNumber().equals(policyNumber)) {
                return policy;
            }
        }
        return null;
    }

    /** UML operation verifyPolicy(): the policy was issued by this insurer and has not expired. */
    public boolean verifyPolicy(String policyNumber) {
        InsurancePolicy policy = findPolicy(policyNumber);
        return policy != null && policy.isValid();
    }

    /** UML operation processClaim(): approved when the policy is valid and the amount is within the limit. */
    public boolean processClaim(Payment payment) {
        if (payment == null || payment.getPolicy() == null) {
            return false;
        }
        InsurancePolicy policy = payment.getPolicy();
        return policies.contains(policy)
                && policy.isValid()
                && payment.getAmount() <= policy.getCoverageLimit();
    }
}
