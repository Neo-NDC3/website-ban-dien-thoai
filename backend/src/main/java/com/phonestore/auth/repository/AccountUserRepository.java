package com.phonestore.auth.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.phonestore.auth.model.AccountUser;
import com.phonestore.auth.model.UserRole;

public interface AccountUserRepository extends JpaRepository<AccountUser, Long> {

    Optional<AccountUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<AccountUser> findAllByOrderByCreatedAtDesc();

    List<AccountUser> findAllByRoleOrderByCreatedAtDesc(com.phonestore.auth.model.UserRole role);

    @Query("""
            select user
            from AccountUser user
            where user.role = :role
              and user.active = true
              and (
                  lower(user.fullName) like lower(concat('%', :query, '%'))
                  or lower(user.email) like lower(concat('%', :query, '%'))
                  or user.phone like concat('%', :query, '%')
              )
            order by user.fullName
            """)
    List<AccountUser> searchActiveCustomers(
            @Param("role") UserRole role,
            @Param("query") String query,
            Pageable pageable);
}
