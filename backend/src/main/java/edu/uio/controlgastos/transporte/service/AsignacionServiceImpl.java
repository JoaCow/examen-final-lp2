package edu.uio.controlgastos.transporte.service;

import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.DatosInvalidosException;
import edu.uio.controlgastos.shared.exception.RecursoNoEncontradoException;
import edu.uio.controlgastos.transporte.dto.AsignacionRequest;
import edu.uio.controlgastos.transporte.dto.AsignacionResponse;
import edu.uio.controlgastos.transporte.dto.RutaResponse;
import edu.uio.controlgastos.transporte.mapper.AsignacionMapper;
import edu.uio.controlgastos.transporte.model.Asignacion;
import edu.uio.controlgastos.transporte.model.EstadoAsignacion;
import edu.uio.controlgastos.transporte.model.RutaEscolar;
import edu.uio.controlgastos.transporte.repository.AsignacionRepository;
import edu.uio.controlgastos.transporte.repository.RutaEscolarRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reglas de negocio del transporte escolar:
 * <ul>
 *   <li><b>Cupo:</b> una ruta no puede tener más asignaciones ACTIVAS que su capacidad (409). Se
 *       revisa al crear y también al editar, porque reactivar una asignación suspendida o cambiarla
 *       de ruta ocupa un cupo igual que crearla.</li>
 *   <li>El código no se repite (409).</li>
 *   <li>La ruta elegida debe existir (400 en el campo {@code rutaId}).</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class AsignacionServiceImpl implements AsignacionService {

    static final String RUTA_INEXISTENTE = "La ruta elegida no existe";
    private static final String RECURSO = "la asignación";
    private static final String CAMPO_RUTA = "rutaId";

    private final AsignacionRepository asignaciones;
    private final RutaEscolarRepository rutas;
    private final AsignacionMapper mapper;

    public AsignacionServiceImpl(
            AsignacionRepository asignaciones, RutaEscolarRepository rutas, AsignacionMapper mapper) {
        this.asignaciones = asignaciones;
        this.rutas = rutas;
        this.mapper = mapper;
    }

    @Override
    public List<AsignacionResponse> listar() {
        return asignaciones.findAllByOrderByCodigoAsc().stream().map(mapper::aRespuesta).toList();
    }

    @Override
    public AsignacionResponse obtener(Long id) {
        return mapper.aRespuesta(buscar(id));
    }

    @Override
    public AsignacionResponse obtenerPorCodigo(String codigo) {
        return asignaciones.findByCodigo(codigo)
                .map(mapper::aRespuesta)
                .orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, codigo));
    }

    @Override
    @Transactional
    public AsignacionResponse crear(AsignacionRequest request) {
        if (asignaciones.existsByCodigo(request.codigo())) {
            throw codigoRepetido(request.codigo());
        }
        RutaEscolar ruta = buscarRuta(request.rutaId());
        if (request.estado() == EstadoAsignacion.ACTIVA) {
            verificarCupo(ruta, asignaciones.countByRutaIdAndEstado(ruta.getId(), EstadoAsignacion.ACTIVA));
        }
        return mapper.aRespuesta(asignaciones.save(mapper.aEntidad(request, ruta)));
    }

    @Override
    @Transactional
    public AsignacionResponse actualizar(Long id, AsignacionRequest request) {
        Asignacion asignacion = buscar(id);
        if (asignaciones.existsByCodigoAndIdNot(request.codigo(), id)) {
            throw codigoRepetido(request.codigo());
        }
        RutaEscolar ruta = buscarRuta(request.rutaId());
        if (request.estado() == EstadoAsignacion.ACTIVA) {
            // No se cuenta a sí misma: si no, una ruta llena no dejaría ni corregir un teléfono.
            verificarCupo(ruta, asignaciones.countByRutaIdAndEstadoAndIdNot(ruta.getId(), EstadoAsignacion.ACTIVA, id));
        }
        mapper.actualizarEntidad(asignacion, request, ruta);
        return mapper.aRespuesta(asignacion);
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        asignaciones.delete(buscar(id));
    }

    @Override
    public List<RutaResponse> listarRutas() {
        return rutas.findAllByOrderByNombreAsc().stream().map(mapper::aRespuesta).toList();
    }

    private Asignacion buscar(Long id) {
        return asignaciones.findById(id).orElseThrow(() -> new RecursoNoEncontradoException(RECURSO, id));
    }

    /** La ruta queda bloqueada hasta terminar de guardar, para que nadie más ocupe el cupo que se está contando. */
    private RutaEscolar buscarRuta(Long id) {
        return rutas.buscarYBloquear(id)
                .orElseThrow(() -> new DatosInvalidosException(RUTA_INEXISTENTE, Map.of(CAMPO_RUTA, RUTA_INEXISTENTE)));
    }

    private static void verificarCupo(RutaEscolar ruta, long ocupados) {
        if (ocupados >= ruta.getCapacidad()) {
            throw new ConflictoException("La ruta '%s' ya llegó a su capacidad de %d estudiantes activos"
                    .formatted(ruta.getNombre(), ruta.getCapacidad()));
        }
    }

    private static ConflictoException codigoRepetido(String codigo) {
        return new ConflictoException("Ya existe una asignación con el código %s".formatted(codigo));
    }
}
