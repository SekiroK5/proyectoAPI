package com.proyecto.servicios.repository.sf;

import com.proyecto.servicios.entity.sf.CodigoPostalMx;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CodigoPostalMxRepository extends JpaRepository<CodigoPostalMx, Integer> {

    List<CodigoPostalMx> findByCodigoPostalOrderByAsentamientoAsc(String codigoPostal);
}
