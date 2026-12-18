package com.smart.sport.repository;

import com.smart.sport.entity.User;
import com.smart.sport.entity.UserRole;
import com.smart.sport.entity.UserStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Cac lenh update chi ghi dung cot can doi, de khong de len thay doi dong thoi (vd admin khoa tai khoan). */
public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByEmail(String email);

    /** Quyen hien tai cua tai khoan. Luon doc tu DB vi role trong token co the da cu. */
    interface Access {
        UserStatus getStatus();

        UserRole getRole();
    }

    @Query("select u.status as status, u.role as role from User u where u.id = :id")
    Optional<Access> findAccessById(Integer id);

    Optional<User> findFirstByRoleOrderById(UserRole role);

    List<User> findByRoleIn(Collection<UserRole> roles);

    List<User> findAllByOrderByCreatedAtDesc();

    long countByCreatedAtGreaterThanEqual(Instant since);

    @Modifying
    @Transactional
    @Query("update User u set u.status = :status where u.id = :id")
    void updateStatus(Integer id, UserStatus status);

    @Modifying
    @Transactional
    @Query("update User u set u.verified = true, u.password = '' where u.id = :id")
    void claimByEmailOwner(Integer id);

    @Modifying
    @Transactional
    @Query("update User u set u.password = :hash where u.id = :id")
    void updatePassword(Integer id, String hash);
}
