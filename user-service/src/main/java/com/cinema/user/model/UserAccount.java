package com.cinema.user.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(unique = true, nullable = false)
    public String email;

    @JsonIgnore
    @Column(nullable = false)
    public String passwordHash;

    @Column(nullable = false)
    public String fullName;

    public String phone;

    /** USER hoặc ADMIN. */
    @Column(nullable = false)
    public String role = "USER";

    public String title;
    public String avatarUrl;
    public boolean verified;
    public Instant createdAt = Instant.now();
}
