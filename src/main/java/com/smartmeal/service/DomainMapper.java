package com.smartmeal.service;

import com.smartmeal.entity.UserEntity;
import com.smartmeal.entity.UserRole;
import com.smartmeal.model.Admin;
import com.smartmeal.model.Manager;
import com.smartmeal.model.Member;
import com.smartmeal.model.Staff;
import com.smartmeal.model.User;
import org.springframework.stereotype.Component;

/**
 * Converts between database rows ({@link UserEntity}) and OOP domain objects
 * ({@link User} subclasses).
 *
 * <p>
 * This is the key idea of the architecture: the <b>model package</b> stays
 * pure Java (no JPA annotations, no Spring) so the OOP syllabus can be studied
 * and tested without a database, while the <b>entity package</b> deals with
 * tables. This mapper is the bridge between them.
 * </p>
 *
 * <p>
 * SYLLABUS ----- runtime polymorphism: {@link #toDomain(UserEntity)} returns
 * the generic type {@code User} but constructs one of four subclasses - the
 * caller then calls overridden methods on it.
 * </p>
 */
@Component
public class DomainMapper {

    /** Database row -> domain object (polymorphic factory). */
    public User toDomain(UserEntity entity) {
        if (entity == null) {
            return null;
        }
        UserRole role = entity.getRole() == null ? UserRole.MEMBER : entity.getRole();
        return switch (role) {
            case ADMIN -> new Admin(entity.getId(), entity.getUsername(), entity.getPasswordHash(),
                    entity.getFullName(), entity.getPhone(), entity.getMessName());
            case MANAGER -> new Manager(entity.getId(), entity.getUsername(), entity.getPasswordHash(),
                    entity.getFullName(), entity.getPhone(), entity.getRoomNo(), entity.isActive());
            case STAFF -> new Staff(entity.getId(), entity.getUsername(), entity.getPasswordHash(),
                    entity.getFullName(), entity.getPhone(), entity.getJobTitle(), java.math.BigDecimal.ZERO);
            case MEMBER -> new Member(entity.getId(), entity.getUsername(), entity.getPasswordHash(),
                    entity.getFullName(), entity.getPhone(), entity.getRoomNo(), entity.isActive());
        };
    }

    /** Domain user -> new database row (used when creating a user). */
    public UserEntity toEntity(User domain) {
        UserEntity entity = new UserEntity();
        entity.setId(domain.getId());
        entity.setUsername(domain.getUsername());
        entity.setPasswordHash(domain.getPasswordHash());
        entity.setFullName(domain.getFullName());
        entity.setPhone(domain.getPhone());
        entity.setCreatedAt(domain.getCreatedAt());
        entity.setRole(roleOf(domain));
        if (domain instanceof Admin admin) {
            entity.setMessName(admin.getMessName());
        } else if (domain instanceof Staff staff) {
            entity.setJobTitle(staff.getJobTitle());
        } else if (domain instanceof Member member) {
            entity.setRoomNo(member.getRoomNo());
            entity.setActive(member.isActive());
        }
        return entity;
    }

    /** Copies editable fields of a domain user onto an existing row. */
    public void copyEditableFields(UserEntity target, User source) {
        target.setFullName(source.getFullName());
        target.setPhone(source.getPhone());
        target.setPasswordHash(source.getPasswordHash());
        if (source instanceof Member member) {
            target.setRoomNo(member.getRoomNo());
            target.setActive(member.isActive());
        } else if (source instanceof Admin admin) {
            target.setMessName(admin.getMessName());
        } else if (source instanceof Staff staff) {
            target.setJobTitle(staff.getJobTitle());
        }
    }

    /** instanceof chain: the class of the object decides the stored role. */
    public static UserRole roleOf(User user) {
        if (user instanceof Admin) {
            return UserRole.ADMIN;
        }
        if (user instanceof Manager) {
            return UserRole.MANAGER;
        }
        if (user instanceof Staff) {
            return UserRole.STAFF;
        }
        return UserRole.MEMBER;
    }
}
