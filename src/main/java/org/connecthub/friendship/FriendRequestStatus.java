package org.connecthub.friendship;

/** Статусы заявки и их значения в базе данных. */
public enum FriendRequestStatus {
    PENDING(Values.PENDING),
    ACCEPTED(Values.ACCEPTED),
    REJECTED(Values.REJECTED),
    CANCELLED(Values.CANCELLED);

    public static final class Values {
        private Values() {}
        public static final String PENDING = "pending";
        public static final String ACCEPTED = "accepted";
        public static final String REJECTED = "rejected";
        public static final String CANCELLED = "cancelled";
    }

    private final String value;

    FriendRequestStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
