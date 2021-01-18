package com.hpb.cbs.dto;

public class CardAuthResponse {

    public static final String APPROVED = "00";
    public static final String INVALID_CARD = "14";
    public static final String INSUFFICIENT_FUNDS = "51";
    public static final String EXPIRED_CARD = "54";
    public static final String LIMIT_EXCEEDED = "61";
    public static final String RESTRICTED_CARD = "62";
    public static final String INVALID_AMOUNT = "13";

    private boolean approved;
    private String responseCode;
    private String message;
    private String authCode;

    public CardAuthResponse() {
    }

    public CardAuthResponse(boolean approved, String responseCode, String message, String authCode) {
        this.approved = approved;
        this.responseCode = responseCode;
        this.message = message;
        this.authCode = authCode;
    }

    public boolean isApproved() { return approved; }
    public void setApproved(boolean approved) { this.approved = approved; }
    public String getResponseCode() { return responseCode; }
    public void setResponseCode(String responseCode) { this.responseCode = responseCode; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getAuthCode() { return authCode; }
    public void setAuthCode(String authCode) { this.authCode = authCode; }
}
