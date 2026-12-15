package edu.uio.controlgastos.transporte.repository;

import edu.uio.controlgastos.transporte.model.Asignacion;
import edu.uio.controlgastos.transporte.model.EstadoAsignacion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Acceso a datos de las asignaciones. Spring Data arma cada consulta a partir del nombre del método. */
public interface AsignacionRepository extends JpaRepository<Asignacion, Long> {

    /** Trae la ruta en la misma consulta (JOIN), para no hacer una consulta más por cada fila. */
    @EntityGraph(attributePaths = "ruta")
    List<Asignacion> findAllByOrderByCodigoAsc();

    Optional<Asignacion> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    boolean existsByCodigoAndIdNot(String codigo, Long id);

    long countByRutaIdAndEstado(Long rutaId, EstadoAsignacion estado);

    long countByRutaIdAndEstadoAndIdNot(Long rutaId, EstadoAsignacion estado, Long id);
}
