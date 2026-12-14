CREATE INDEX idx_users_inviter_id ON users (inviter_id);
CREATE INDEX idx_friend_requests_recipient_pending ON friend_requests (recipient_id) WHERE status = 'pending';
CREATE INDEX idx_friend_requests_sender_id ON friend_requests (sender_id);
CREATE INDEX idx_friendships_user_high_id ON friendships (user_high_id);
