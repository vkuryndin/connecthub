package org.connecthub.friendship.request;

/** Статусы заявки и их значения в базе данных. */
public enum FriendRequestStatus {
    PENDING("pending"),
    ACCEPTED("accepted"),
    REJECTED("rejected"),
    CANCELLED("cancelled");

    private final String value;

    FriendRequestStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
