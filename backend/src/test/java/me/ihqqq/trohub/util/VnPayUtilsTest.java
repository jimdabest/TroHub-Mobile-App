package me.ihqqq.trohub.util;

import me.ihqqq.trohub.configuration.VnPayProperties;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class VnPayUtilsTest {

    @Test
    void signAndVerifyRoundTripMatchesVnPay210Spec() {
        String secret = "HZDYGYFCNACPSBJRYYUFDPRVXRSWSVBS";
        Map<String, String> fields = new TreeMap<>();
        fields.put("vnp_Version", "2.1.0");
        fields.put("vnp_Command", "pay");
        fields.put("vnp_TmnCode", "EMN2KHZI");
        fields.put("vnp_Amount", "350000000");
        fields.put("vnp_CurrCode", "VND");
        fields.put("vnp_TxnRef", "tx123456");
        fields.put("vnp_OrderInfo", "Thanh toan hoa don phong 101");
        fields.put("vnp_OrderType", "other");
        fields.put("vnp_Locale", "vn");
        fields.put("vnp_ReturnUrl", "https://trohub-mobile-app.onrender.com/api/v1/payments/vnpay/return");
        fields.put("vnp_IpAddr", "127.0.0.1");
        fields.put("vnp_CreateDate", "20261203210000");
        fields.put("vnp_ExpireDate", "20261203211500");

        String query = VnPayUtils.query(fields);
        assertEquals(VnPayUtils.hashData(fields), query);

        String sig = VnPayUtils.sign(secret, fields);
        assertEquals(128, sig.length());
        assertTrue(VnPayUtils.verify(secret, fields, sig));
        assertTrue(VnPayUtils.verify(secret, fields, sig.toUpperCase()));
        assertFalse(VnPayUtils.verify(secret + " ", fields, sig));
    }

    @Test
    void propertiesTrimAccidentalWhitespaceFromEnvVars() {
        VnPayProperties props = new VnPayProperties(
                " EMN2KHZI \n",
                " HZDYGYFCNACPSBJRYYUFDPRVXRSWSVBS ",
                " https://sandbox.vnpayment.vn/paymentv2/vpcpay.html ",
                " https://trohub-mobile-app.onrender.com/api/v1/payments/vnpay/return ",
                0
        );
        assertEquals("EMN2KHZI", props.tmnCode());
        assertEquals("HZDYGYFCNACPSBJRYYUFDPRVXRSWSVBS", props.hashSecret());
        assertEquals("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html", props.payUrl());
        assertEquals("https://trohub-mobile-app.onrender.com/api/v1/payments/vnpay/return", props.returnUrl());
        assertEquals(15, props.expireMinutes());
        assertTrue(props.isConfigured());
    }

    @Test
    void verifyRejectsTamperedParameter() {
        String secret = "HZDYGYFCNACPSBJRYYUFDPRVXRSWSVBS";
        Map<String, String> fields = new HashMap<>();
        fields.put("vnp_Amount", "1000000");
        fields.put("vnp_TxnRef", "ref001");
        fields.put("vnp_ResponseCode", "00");
        String sig = VnPayUtils.sign(secret, fields);

        fields.put("vnp_Amount", "2000000");
        assertFalse(VnPayUtils.verify(secret, fields, sig));
    }
}
