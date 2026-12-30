package com.admitflow.Security.Auth.Repo;

import com.admitflow.Security.Auth.Entity.Role;
import com.admitflow.Security.Auth.Entity.Users;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepo extends JpaRepository<Users, Long> {

    boolean existsByInstitutionIdAndEmail(Long institutionId, String email);

    Optional<Users> findByEmail(String email);

    List<Users> findAllByEmailIgnoreCase(String email);

    Optional<Users> findByInstitutionIdAndEmail(Long institutionId, String email);

    boolean existsByRole(Role superAdmin);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Users u
        SET u.passwordHash = :passwordHash
        WHERE u.userId = :userId
        """)
    int updatePasswordHashById(@Param("userId") Long userId, @Param("passwordHash") String passwordHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Users u
        SET u.role = :role
        WHERE u.userId = :userId
        """)
    int updateRoleById(@Param("userId") Long userId, @Param("role") Role role);

    int countByRole(Role superAdmin);

    long countByInstitutionIdAndRole(Long institutionId, Role adminStaff);

    Optional<Users> findByEmailAndInstitutionId(String email, Long institutionId);

    List<Users> findAllByInstitutionIdAndRoleNot(Long institutionId, Role applicant);
}