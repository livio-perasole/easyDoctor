package it.projectwork.easydoctor.repository;

import it.projectwork.easydoctor.entity.UserAccount;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface UserAccountRepository extends JpaRepository<UserAccount, String> {

    @EntityGraph(attributePaths = "doctor")
    Optional<UserAccount> findByUsernameIgnoreCase(String username);

    Optional<UserAccount> findByDoctorId(Long doctorId);

    List<UserAccount> findAllByDoctorIsNotNull();

    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByEmailIgnoreCase(String email);
}
