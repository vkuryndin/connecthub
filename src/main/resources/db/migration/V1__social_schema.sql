CREATE SEQUENCE user_id_seq START 6;
CREATE SEQUENCE request_id_seq;

CREATE TABLE users (
    id text COLLATE "C" PRIMARY KEY DEFAULT ('U' || nextval('user_id_seq')),
    login text NOT NULL UNIQUE CHECK (length(login) > 0),
    referral_code text COLLATE "C" NOT NULL UNIQUE CHECK (referral_code ~ '^[A-Z0-9]{8}$'),
    inviter_id text COLLATE "C" REFERENCES users(id),
    CHECK (inviter_id <> id)
);

CREATE TABLE friend_requests (
    id text COLLATE "C" PRIMARY KEY DEFAULT ('R' || nextval('request_id_seq')),
    sender_id text COLLATE "C" NOT NULL REFERENCES users(id),
    recipient_id text COLLATE "C" NOT NULL REFERENCES users(id),
    status text NOT NULL CHECK (status IN ('pending', 'accepted', 'rejected', 'cancelled')),
    CHECK (sender_id <> recipient_id)
);

CREATE UNIQUE INDEX one_pending_request_per_pair
    ON friend_requests (least(sender_id, recipient_id), greatest(sender_id, recipient_id))
    WHERE status = 'pending';

CREATE TABLE friendships (
    user_low text COLLATE "C" NOT NULL REFERENCES users(id),
    user_high text COLLATE "C" NOT NULL REFERENCES users(id),
    PRIMARY KEY (user_low, user_high),
    CHECK (user_low < user_high)
);
