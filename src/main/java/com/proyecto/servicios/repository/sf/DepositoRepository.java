package com.proyecto.servicios.repository.sf;

import com.proyecto.servicios.entity.sf.Deposito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DepositoRepository extends JpaRepository<Deposito, Integer> {

    /** Suma de los depositos de la cuenta desde una fecha (p. ej. el inicio del mes). */
    @org.springframework.data.jpa.repository.Query(
            "select coalesce(sum(d.monto), 0) from Deposito d where d.cuenta.id = :cuentaId and d.fechaCreacion >= :desde")
    java.math.BigDecimal sumarDesde(@org.springframework.data.repository.query.Param("cuentaId") Integer cuentaId,
                                    @org.springframework.data.repository.query.Param("desde") java.time.LocalDateTime desde);
}
