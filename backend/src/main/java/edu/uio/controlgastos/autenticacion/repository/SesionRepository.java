package edu.uio.controlgastos.autenticacion.repository;

import edu.uio.controlgastos.autenticacion.model.Sesion;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acceso a datos de las sesiones abiertas. */
public interface SesionRepository extends JpaRepository<Sesion, Long> {

    boolean existsByTokenHash(String tokenHash);

    void deleteByTokenHash(String tokenHash);
}
