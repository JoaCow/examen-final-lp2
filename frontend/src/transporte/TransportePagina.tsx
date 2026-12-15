import { useState } from 'react'
import { useSesion } from '../autenticacion/contextoSesion.ts'
import { Aviso } from '../shared/components/Aviso.tsx'
import { formatearMonto } from '../shared/formato.ts'
import { useLista } from '../shared/hooks/useLista.ts'
import { useNotificar } from '../shared/notificaciones/contextoNotificaciones.ts'
import { AsignacionFormulario } from './AsignacionFormulario.tsx'
import { listarAsignaciones } from './transporteApi.ts'
import { ETIQUETA_ESTADO, type Asignacion } from './transporteTypes.ts'

/** Pantalla del transporte escolar: la lista de asignaciones con su ruta y el formulario para crear o editar. */
export function TransportePagina() {
  const { estado } = useSesion()
  const esAdministrador = estado.tipo === 'autenticado' && estado.usuario.rol === 'ADMIN'
  const { datos: asignaciones, cargando, error, recargar } = useLista(listarAsignaciones)
  // undefined = ventana cerrada; null = asignación nueva; una asignación = se está editando.
  const [enFormulario, setEnFormulario] = useState<Asignacion | null | undefined>(undefined)
  const notificar = useNotificar()

  function terminar(mensaje: string) {
    setEnFormulario(undefined)
    notificar(mensaje)
    recargar()
  }

  return (
    <>
      <div className="barra">
        <p className="barra__texto">
          Toca una asignación para editarla{esAdministrador ? ' o eliminarla' : ''}.
        </p>
        <button type="button" className="boton boton--principal" onClick={() => setEnFormulario(null)}>
          + Nueva asignación
        </button>
      </div>

      <Aviso mensaje={error} />

      <section className="tarjeta">
        <h2 className="tarjeta__titulo">
          Estudiantes asignados
          <span className="contador">{asignaciones.length}</span>
        </h2>
        {asignaciones.length > 0 ? (
          <ul className={`filas${cargando ? ' lista-cargando' : ''}`}>
            {asignaciones.map((asignacion) => (
              <li key={asignacion.id}>
                <button type="button" className="fila" onClick={() => setEnFormulario(asignacion)}>
                  <span className="fila__principal">
                    <span className="fila__titulo">{asignacion.estudianteNombre}</span>
                    <span className="fila__detalle">
                      {asignacion.codigo} · {asignacion.rutaNombre} · {ETIQUETA_ESTADO[asignacion.estado]} · Desde{' '}
                      {asignacion.fechaInicio} · Tel. {asignacion.representanteTelefono}
                    </span>
                  </span>
                  <span className="monto">{formatearMonto(asignacion.pension)}</span>
                  <span className="fila__flecha" aria-hidden="true">
                    ›
                  </span>
                </button>
              </li>
            ))}
          </ul>
        ) : (
          !cargando && !error && <p className="vacio">Todavía no hay asignaciones.</p>
        )}
      </section>

      {enFormulario !== undefined && (
        <AsignacionFormulario
          asignacion={enFormulario}
          puedeEliminar={esAdministrador}
          onTerminar={terminar}
          onCerrar={() => setEnFormulario(undefined)}
        />
      )}
    </>
  )
}
