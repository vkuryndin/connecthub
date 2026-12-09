package org.connecthub.user.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Generated;

@Entity
@Table(name = "users")
public class UserEntity {
    // PostgreSQL присваивает строковый ID по умолчанию при вставке строки. Правило задано в V1__social_schema.sql.
    @Id
    @Generated
    private String id;

    @Column(name = "login", nullable = false)
    private String login;

    @Column(name = "referral_code", nullable = false)
    private String referralCode;

    @Column(name = "inviter_id")
    private String inviterId;

    protected UserEntity() { }

    public UserEntity(String login, String referralCode, String inviterId) {
        this.login = login;
        this.referralCode = referralCode;
        this.inviterId = inviterId;
    }

    public String getId() { return id; }
    public String getLogin() { return login; }
    public String getReferralCode() { return referralCode; }
    public String getInviterId() { return inviterId; }
}
