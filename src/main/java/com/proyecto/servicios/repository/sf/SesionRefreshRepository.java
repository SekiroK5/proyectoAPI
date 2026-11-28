package com.proyecto.servicios.repository.sf;

import com.proyecto.servicios.entity.sf.SesionRefresh;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface SesionRefreshRepository extends JpaRepository<SesionRefresh, Long> {

    Optional<SesionRefresh> findByTokenHash(String tokenHash);

    /** Marca el token como usado solo si nadie lo uso antes: de dos renovaciones simultaneas, solo una gana. */
    @Modifying
    @Transactional("sfTransactionManager")
    @Query("update SesionRefresh s set s.usado = true where s.id = :id and s.usado = false and s.revocado = false")
    int marcarUsado(@Param("id") Long id);

    @Modifying
    @Transactional("sfTransactionManager")
    @Query("update SesionRefresh s set s.revocado = true where s.familia = :familia")
    int revocarFamilia(@Param("familia") String familia);

    @Modifying
    @Transactional("sfTransactionManager")
    @Query("delete from SesionRefresh s where s.expira < :ahora")
    int borrarVencidos(@Param("ahora") LocalDateTime ahora);
}
