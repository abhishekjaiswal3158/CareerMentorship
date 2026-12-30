package com.ats.payments;

import com.ats.common.exception.ApiException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/** Pretend payments for trying the whole flow. No money moves. Exists only when PAYMENT_PROVIDER=TEST. */
@Component
@ConditionalOnProperty(name = "app.payments.provider", havingValue = "TEST")
public class TestPaymentGateway implements PaymentGateway {

    private final byte[] secret;
    private final ObjectMapper objectMapper;

    public TestPaymentGateway(@Value("${app.payments.webhook-secret:}") String secret, ObjectMapper objectMapper) {
        if (secret.length() < 16) {
            throw new IllegalStateException("PAYMENT_WEBHOOK_SECRET must have at least 16 characters");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "TEST";
    }

    @Override
    public String createProviderOrder(String publicRef, long amountMinor, String currency) {
        return "test_order_" + UUID.randomUUID();
    }

    @Override
    public String checkoutUrl(PurchaseOrder order) {
        return "/payment/test/" + order.getPublicRef();
    }

    @Override
    public Event verify(String body, String signature) {
        byte[] expected = sign(body).getBytes(StandardCharsets.UTF_8);
        byte[] given = (signature == null ? "" : signature).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, given)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "The signature is not valid.");
        }
        try {
            return objectMapper.readValue(body, Event.class);
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The notification is not valid.");
        }
    }

    String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    String toBody(Event event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
