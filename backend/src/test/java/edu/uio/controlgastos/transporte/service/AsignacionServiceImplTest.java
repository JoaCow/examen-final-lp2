package edu.uio.controlgastos.transporte.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.uio.controlgastos.shared.exception.ConflictoException;
import edu.uio.controlgastos.shared.exception.DatosInvalidosException;
import edu.uio.controlgastos.shared.exception.RecursoNoEncontradoException;
import edu.uio.controlgastos.transporte.dto.AsignacionRequest;
import edu.uio.controlgastos.transporte.mapper.AsignacionMapper;
import edu.uio.controlgastos.transporte.model.Asignacion;
import edu.uio.controlgastos.transporte.model.EstadoAsignacion;
import edu.uio.controlgastos.transporte.model.RutaEscolar;
import edu.uio.controlgastos.transporte.repository.AsignacionRepository;
import edu.uio.controlgastos.transporte.repository.RutaEscolarRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** Pruebas de la regla del cupo, el código único y la ruta inexistente. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AsignacionServiceImplTest {

    private static final int CAPACIDAD = 5;
    private static final Long ID_RUTA = 1L;
    private static final Long ID_ASIGNACION = 7L;

    @Mock
    private AsignacionRepository asignaciones;

    @Mock
    private RutaEscolarRepository rutas;

    private final RutaEscolar ruta = new RutaEscolar("Norte", CAPACIDAD);
    private AsignacionServiceImpl service;

    @BeforeEach
    void configurar() {
        service = new AsignacionServiceImpl(asignaciones, rutas, new AsignacionMapper());
        ReflectionTestUtils.setField(ruta, "id", ID_RUTA);
        when(rutas.buscarYBloquear(ID_RUTA)).thenReturn(Optional.of(ruta));
        when(asignaciones.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    @Test
    void creaUnaActivaEnElUltimoCupo() {
        ocupadosAlCrear(CAPACIDAD - 1);

        assertThat(service.crear(datos(EstadoAsignacion.ACTIVA)).rutaNombre()).isEqualTo("Norte");
    }

    @Test
    void noCreaUnaActivaEnUnaRutaLlena() {
        ocupadosAlCrear(CAPACIDAD);

        assertThatThrownBy(() -> service.crear(datos(EstadoAsignacion.ACTIVA)))
                .isInstanceOf(ConflictoException.class)
                .hasMessage("La ruta 'Norte' ya llegó a su capacidad de 5 estudiantes activos");
        verify(asignaciones, never()).save(any());
    }

    @Test
    void unaSuspendidaNoOcupaCupo() {
        ocupadosAlCrear(CAPACIDAD);

        assertThatCode(() -> service.crear(datos(EstadoAsignacion.SUSPENDIDA))).doesNotThrowAnyException();
    }

    @Test
    void noReactivaUnaSuspendidaSiLaRutaSeLleno() {
        Asignacion suspendida = guardada(EstadoAsignacion.SUSPENDIDA);
        ocupadosPorOtras(CAPACIDAD);

        assertThatThrownBy(() -> service.actualizar(ID_ASIGNACION, datos(EstadoAsignacion.ACTIVA)))
                .isInstanceOf(ConflictoException.class);
        assertThat(suspendida.getEstado()).isEqualTo(EstadoAsignacion.SUSPENDIDA);
    }

    @Test
    void editaUnaActivaDeUnaRutaLlenaPorqueNoSeCuentaASiMisma() {
        guardada(EstadoAsignacion.ACTIVA);
        ocupadosAlCrear(CAPACIDAD);
        ocupadosPorOtras(CAPACIDAD - 1);

        assertThatCode(() -> service.actualizar(ID_ASIGNACION, datos(EstadoAsignacion.ACTIVA)))
                .doesNotThrowAnyException();
    }

    @Test
    void rechazaUnCodigoRepetido() {
        when(asignaciones.existsByCodigo("ASG-0006")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(datos(EstadoAsignacion.ACTIVA)))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("ASG-0006");
    }

    @Test
    void unaRutaInexistenteEsUnErrorDelCampoRutaId() {
        when(rutas.buscarYBloquear(ID_RUTA)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.crear(datos(EstadoAsignacion.ACTIVA)))
                .isInstanceOfSatisfying(DatosInvalidosException.class,
                        error -> assertThat(error.getCampos()).containsOnlyKeys("rutaId"));
    }

    @Test
    void unCodigoInexistenteDaNoEncontrado() {
        when(asignaciones.findByCodigo("ASG-9999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtenerPorCodigo("ASG-9999"))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessage("No existe la asignación con código ASG-9999");
    }

    private void ocupadosAlCrear(long cantidad) {
        when(asignaciones.countByRutaIdAndEstado(ID_RUTA, EstadoAsignacion.ACTIVA)).thenReturn(cantidad);
    }

    private void ocupadosPorOtras(long cantidad) {
        when(asignaciones.countByRutaIdAndEstadoAndIdNot(ID_RUTA, EstadoAsignacion.ACTIVA, ID_ASIGNACION))
                .thenReturn(cantidad);
    }

    private Asignacion guardada(EstadoAsignacion estado) {
        Asignacion asignacion = new AsignacionMapper().aEntidad(datos(estado), ruta);
        when(asignaciones.findById(ID_ASIGNACION)).thenReturn(Optional.of(asignacion));
        return asignacion;
    }

    private static AsignacionRequest datos(EstadoAsignacion estado) {
        return new AsignacionRequest("ASG-0006", "Ana Ruiz", "0991234567", LocalDate.of(2027, 1, 4),
                new BigDecimal("45.50"), estado, ID_RUTA);
    }
}
