package com.teamboard.domain.user;

import com.teamboard.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 로그인 계정. 로그인 수단(이메일·소셜)은 {@link UserIdentity} 로 따로 둡니다. */
@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    /** 소셜 전용 계정은 null */
    @Column(name = "password_hash")
    private String passwordHash;

    @Column(nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20)
    private AccountType accountType = AccountType.HUMAN;

    @Column(name = "profile_image_url", length = 500)
    private String profileImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    private User(String email, String passwordHash, String name, String profileImageUrl) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
        this.profileImageUrl = profileImageUrl;
        this.status = UserStatus.ACTIVE;
    }

    /** 이메일 가입. email 은 소문자로 정규화된 값을 넘겨 주세요. */
    public static User createLocal(String email, String passwordHash, String name) {
        return new User(email, passwordHash, name, null);
    }

    /** 소셜 가입(비밀번호 없음). 소셜 로그인을 붙일 때 씁니다. */
    public static User createSocial(String email, String name, String profileImageUrl) {
        return new User(email, null, name, profileImageUrl);
    }

    /** AI 에이전트 계정(비밀번호·로그인 수단 없음, API 키로만 인증). email 은 내부용 주소입니다. */
    public static User createAgent(String email, String name) {
        User user = new User(email, null, name, null);
        user.accountType = AccountType.AGENT;
        return user;
    }

    public boolean isAgent() {
        return accountType == AccountType.AGENT;
    }

    /** 에이전트를 팀에서 없앨 때 씁니다. */
    public void markDeleted() {
        this.status = UserStatus.DELETED;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public void updateProfile(String name, String profileImageUrl) {
        if (name != null) {
            this.name = name;
        }
        if (profileImageUrl != null) {
            this.profileImageUrl = profileImageUrl.isBlank() ? null : profileImageUrl;
        }
    }
}
