package com.payments.member;

import com.payments.common.BusinessException;
import com.payments.common.ErrorCode;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

@Entity
@Table(name = "member", catalog = "member_db")
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "email"))
    private Email email;

    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private MemberRole role;

    private String name;
    private int readingLevel;

    @Enumerated(EnumType.STRING)
    private MemberStatus status;

    @Version private long version;

    protected Member() {}

    public static Member join(Email email, String passwordHash, String name, int readingLevel) {
        Member member = new Member();
        member.email = email;
        member.passwordHash = passwordHash;
        member.role = MemberRole.BUYER;
        member.status = MemberStatus.ACTIVE;
        member.change(name, readingLevel);
        return member;
    }

    public void change(String name, int readingLevel) {
        requireActive();
        if (name == null || name.isBlank() || name.length() > 30) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "이름은 1~30자입니다");
        }
        if (readingLevel < 1 || readingLevel > 6) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "레벨은 1~6입니다");
        }
        this.name = name;
        this.readingLevel = readingLevel;
    }

    public void withdraw() {
        requireActive();
        status = MemberStatus.WITHDRAWN;
        name = "탈퇴회원";
        email = Email.of(UUID.randomUUID() + "@deleted.invalid");
    }

    public void requireActive() {
        if (!isActive()) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_ACTIVE);
        }
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }

    public Long id() {
        return id;
    }

    public Email email() {
        return email;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public MemberRole role() {
        return role;
    }

    public String name() {
        return name;
    }

    public int readingLevel() {
        return readingLevel;
    }

    public long version() {
        return version;
    }
}
