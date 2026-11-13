package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * A customer alert (CBS-2515). Always shown in the online banking inbox; also sent by email or SMS
 * when the customer has switched that on.
 */
@Entity
@Table(name = "NOTIFICATION")
public class Notification {

    public static final String LARGE_DEBIT = "LARGE_DEBIT";
    public static final String LOW_BALANCE = "LOW_BALANCE";
    public static final String CARD_DECLINED = "CARD_DECLINED";
    public static final String REQUEST_DECIDED = "REQUEST_DECIDED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long customerId;

    @Column(length = 20, nullable = false)
    private String event;

    /** INBOX, or INBOX+EMAIL / INBOX+SMS / INBOX+EMAIL+SMS */
    @Column(length = 20)
    private String channels;

    @Column(length = 150)
    private String subject;

    @Column(length = 1000)
    private String body;

    private LocalDateTime createdAt;

    private LocalDateTime readAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getEvent() { return event; }
    public void setEvent(String event) { this.event = event; }
    public String getChannels() { return channels; }
    public void setChannels(String channels) { this.channels = channels; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getReadAt() { return readAt; }
    public void setReadAt(LocalDateTime readAt) { this.readAt = readAt; }
}
