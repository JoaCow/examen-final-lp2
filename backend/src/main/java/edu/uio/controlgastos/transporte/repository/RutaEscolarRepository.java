package edu.uio.controlgastos.transporte.repository;

import edu.uio.controlgastos.transporte.model.RutaEscolar;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Acceso a datos de las rutas. */
public interface RutaEscolarRepository extends JpaRepository<RutaEscolar, Long> {

    List<RutaEscolar> findAllByOrderByNombreAsc();

    /**
     * Busca la ruta y la bloquea hasta que termine la transacción ({@code SELECT … FOR UPDATE}).
     * Si dos personas piden el último cupo a la vez, la segunda espera y ya cuenta a la primera.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RutaEscolar r where r.id = :id")
    Optional<RutaEscolar> buscarYBloquear(@Param("id") Long id);
}
