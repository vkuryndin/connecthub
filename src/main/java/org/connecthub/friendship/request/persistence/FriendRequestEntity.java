package org.connecthub.friendship.request.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Generated;

@Entity
@Table(name = "friend_requests")
public class FriendRequestEntity {
    // PostgreSQL присваивает строковый ID по умолчанию при вставке строки. Правило задано в V1__social_schema.sql.
    @Id
    @Generated
    private String id;

    @Column(name = "sender_id", nullable = false)
    private String senderId;

    @Column(name = "recipient_id", nullable = false)
    private String recipientId;

    @Column(name = "status", nullable = false)
    private String status;

    protected FriendRequestEntity() { }

    public FriendRequestEntity(String senderId, String recipientId, String status) {
        this.senderId = senderId;
        this.recipientId = recipientId;
        this.status = status;
    }

    public String getId() { return id; }
    public String getSenderId() { return senderId; }
    public String getRecipientId() { return recipientId; }
    public String getStatus() { return status; }

    public void setStatus(String status) {
        this.status = status;
    }
}
