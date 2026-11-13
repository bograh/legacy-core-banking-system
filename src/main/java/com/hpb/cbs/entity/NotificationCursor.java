package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * How far the alert scanner has read each source table (CBS-2515).
 */
@Entity
@Table(name = "NOTIFICATION_CURSOR")
public class NotificationCursor {

    @Id
    @Column(length = 30)
    private String source;

    private long lastId;

    public NotificationCursor() {
    }

    public NotificationCursor(String source, long lastId) {
        this.source = source;
        this.lastId = lastId;
    }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public long getLastId() { return lastId; }
    public void setLastId(long lastId) { this.lastId = lastId; }
}
