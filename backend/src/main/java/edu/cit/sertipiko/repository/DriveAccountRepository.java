package edu.cit.sertipiko.repository;

import edu.cit.sertipiko.entity.DriveAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DriveAccountRepository extends JpaRepository<DriveAccount, Long> {

    Optional<DriveAccount> findByUser_Id(Long userId);
}
