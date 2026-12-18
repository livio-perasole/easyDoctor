package it.projectwork.easydoctor.repository;

import it.projectwork.easydoctor.constants.MedicalSpecialization;
import it.projectwork.easydoctor.entity.MedicalCenter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MedicalCenterRepository extends JpaRepository<MedicalCenter, Long> {

    @Query("""
            select distinct c from MedicalCenter c
            left join fetch c.specializations
            where c.active = true
            order by c.name
            """)
    List<MedicalCenter> findActiveDetailed();

    @Query("""
            select distinct c from MedicalCenter c
            join fetch c.specializations s
            where c.active = true and s = :specialization
            order by c.name
            """)
    List<MedicalCenter> findActiveBySpecialization(@Param("specialization") MedicalSpecialization specialization);

    @Query("select distinct c from MedicalCenter c left join fetch c.specializations where c.id = :id")
    Optional<MedicalCenter> findDetailedById(@Param("id") Long id);

    Optional<MedicalCenter> findByNameIgnoreCase(String name);
}
