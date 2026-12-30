package com.ats.payments;

/** The one place that knows a payment company. To add Razorpay or another provider, write a new implementation. */
public interface PaymentGateway {

    record Event(String eventId, String providerOrderId, String providerPaymentId, PurchaseOrder.Status status,
                 long amountMinor, String currency) {
    }

    String name();

    /** Creates the order at the provider and returns the provider's id for it. */
    String createProviderOrder(String publicRef, long amountMinor, String currency);

    /** Where the buyer goes to pay. */
    String checkoutUrl(PurchaseOrder order);

    /** Reads a notification, and throws if the signature does not match. */
    Event verify(String body, String signature);
}
