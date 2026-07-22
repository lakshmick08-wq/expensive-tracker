package com.expense.tracker.dto;

/**
 * SmsParseRequest — Payload sent by the Android app to POST /api/sms/parse.
 *
 * Contains the raw SMS text; the server-side SmsParserService
 * extracts all transaction details from it.
 */
public class SmsParseRequest {

    /** The full raw bank SMS message text. */
    private String smsText;

    /** Optional: device identifier to track which device sent the SMS. */
    private String deviceId;

    // ── Constructors ─────────────────────────────────────────────
    public SmsParseRequest() {}

    public SmsParseRequest(String smsText) {
        this.smsText = smsText;
    }

    // ── Getters & Setters ────────────────────────────────────────
    public String getSmsText()  { return smsText; }
    public String getDeviceId() { return deviceId; }

    public void setSmsText(String smsText)   { this.smsText = smsText; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
}
