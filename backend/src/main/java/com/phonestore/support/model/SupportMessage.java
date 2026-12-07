package com.phonestore.support.model;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import com.phonestore.auth.model.AccountUser;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "support_messages", indexes = {
        @Index(name = "idx_support_messages_customer_created", columnList = "customer_id,created_at")
})
public class SupportMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private AccountUser customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private AccountUser sender;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(length = 1000)
    private String imageUrl;

    @Column(nullable = false)
    private boolean readByAdmin = false;

    @Column(nullable = false)
    private boolean readByCustomer = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected SupportMessage() {
    }

    public SupportMessage(
            AccountUser customer,
            AccountUser sender,
            String content,
            String imageUrl,
            boolean readByAdmin,
            boolean readByCustomer) {
        this.customer = customer;
        this.sender = sender;
        this.content = content;
        this.imageUrl = imageUrl;
        this.readByAdmin = readByAdmin;
        this.readByCustomer = readByCustomer;
    }

    public Long getId() {
        return id;
    }

    public AccountUser getCustomer() {
        return customer;
    }

    public AccountUser getSender() {
        return sender;
    }

    public String getContent() {
        return content;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public boolean isReadByAdmin() {
        return readByAdmin;
    }

    public boolean isReadByCustomer() {
        return readByCustomer;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
