package org.connecthub.friendship.connection.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "friendships")
public class FriendshipEntity {
    @Embeddable
    public record Key(
            @Column(name = "user_low_id") String userLowId,
            @Column(name = "user_high_id") String userHighId) { }

    @EmbeddedId
    private Key id;

    protected FriendshipEntity() { }

    public FriendshipEntity(Key id) {
        this.id = id;
    }

    public Key getId() { return id; }
}
