package com.billbuster.model;

import com.billbuster.model.Enums.UtilityType;
import jakarta.persistence.*;

/** One meter / account of a user, e.g. "Home electricity - BESCOM". */
@Entity
@Table(name = "connections")
public class UtilityConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UtilityType type;

    private String consumerNumber;

    /** BESCOM, BWSSB, ... */
    private String provider;

    /** Friendly name like "Home" or "PG room". */
    private String nickname;

    public UtilityConnection() {}

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public UtilityType getType() { return type; }
    public void setType(UtilityType type) { this.type = type; }
    public String getConsumerNumber() { return consumerNumber; }
    public void setConsumerNumber(String consumerNumber) { this.consumerNumber = consumerNumber; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
}
