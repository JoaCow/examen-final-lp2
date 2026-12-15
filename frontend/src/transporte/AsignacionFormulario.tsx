import { useState, type FormEvent } from 'react'
import { AccionesFormulario } from '../shared/components/AccionesFormulario.tsx'
import { Aviso } from '../shared/components/Aviso.tsx'
import { Campo } from '../shared/components/Campo.tsx'
import { Dialogo } from '../shared/components/Dialogo.tsx'
import { fechaDeHoy } from '../shared/fechas.ts'
import { montoATexto, parsearMonto } from '../shared/formato.ts'
import { useCamposTocados } from '../shared/hooks/useCamposTocados.ts'
import { useGuardado } from '../shared/hooks/useGuardado.ts'
import { useLista } from '../shared/hooks/useLista.ts'
import { errorDeMonto, errorDeTexto, hayErrores, type Errores } from '../shared/validacionCampos.ts'
import { actualizarAsignacion, crearAsignacion, eliminarAsignacion, listarRutas } from './transporteApi.ts'
import { ESTADOS, ETIQUETA_ESTADO, type Asignacion, type EstadoAsignacion } from './transporteTypes.ts'

interface AsignacionFormularioProps {
  /** Asignación a editar; si es null, el formulario crea una nueva. */
  asignacion: Asignacion | null
  /** Solo el administrador ve "Eliminar". El backend lo vuelve a comprobar y responde 403. */
  puedeEliminar: boolean
  /** Se llama después de guardar o eliminar, con el mensaje para notificar. */
  onTerminar: (mensaje: string) => void
  onCerrar: () => void
}

/** Lo que el usuario escribe en los controles (como texto, igual que lo entregan los <input> y <select>). */
interface Valores {
  codigo: string
  estudianteNombre: string
  representanteTelefono: string
  fechaInicio: string
  pension: string
  estado: EstadoAsignacion
  rutaId: string
}

/* Las mismas reglas que AsignacionRequest en el backend. */
const PATRON_CODIGO = /^ASG-[0-9]{4}$/
const LARGO_CODIGO = 8
const PATRON_TELEFONO = /^[0-9]{10}$/
const LARGO_TELEFONO = 10
const LARGO_MAXIMO_ESTUDIANTE = 100
const DIGITOS_ENTEROS_PENSION = 8

function validar(valores: Valores): Errores {
  return {
    codigo: PATRON_CODIGO.test(valores.codigo) ? undefined : 'Usa el formato ASG-0001',
    estudianteNombre: errorDeTexto(
      valores.estudianteNombre,
      'El nombre del estudiante es obligatorio',
      LARGO_MAXIMO_ESTUDIANTE,
    ),
    representanteTelefono: PATRON_TELEFONO.test(valores.representanteTelefono)
      ? undefined
      : 'El teléfono debe tener 10 dígitos',
    fechaInicio: valores.fechaInicio ? undefined : 'La fecha de inicio es obligatoria',
    pension:
        parsearMonto(valores.pension) === 0
            ? 'La pensión debe ser mayor que cero'
            : errorDeMonto(valores.pension, DIGITOS_ENTEROS_PENSION),
    rutaId: valores.rutaId ? undefined : 'Elige una ruta',
  }
}

function valoresIniciales(asignacion: Asignacion | null): Valores {
  if (!asignacion) {
    return {
      codigo: '',
      estudianteNombre: '',
      representanteTelefono: '',
      fechaInicio: fechaDeHoy(),
      pension: '',
      estado: 'ACTIVA',
      rutaId: '',
    }
  }
  return {
    codigo: asignacion.codigo,
    estudianteNombre: asignacion.estudianteNombre,
    representanteTelefono: asignacion.representanteTelefono,
    fechaInicio: asignacion.fechaInicio,
    pension: montoATexto(asignacion.pension),
    estado: asignacion.estado,
    rutaId: String(asignacion.rutaId),
  }
}

/** Ventana para crear, editar o eliminar una asignación. */
export function AsignacionFormulario({ asignacion, puedeEliminar, onTerminar, onCerrar }: AsignacionFormularioProps) {
  const [valores, setValores] = useState<Valores>(() => valoresIniciales(asignacion))
  const rutas = useLista(listarRutas)
  const { guardar, guardando, mensaje, campos } = useGuardado()
  const { eventosFormulario, tocado } = useCamposTocados()
  const errores = validar(valores)
  const errorDe = (campo: string) => (tocado(campo) ? errores[campo] : undefined) ?? campos[campo]

  function cambiar<K extends keyof Valores>(campo: K, valor: Valores[K]) {
    setValores((anteriores) => ({ ...anteriores, [campo]: valor }))
  }

  function enviar(evento: FormEvent) {
    evento.preventDefault()
    void guardar(async () => {
      const datos = {
        ...valores,
        fechaInicio: valores.fechaInicio || null,
        pension: parsearMonto(valores.pension),
        rutaId: Number(valores.rutaId) || null,
      }
      if (asignacion) {
        const guardada = await actualizarAsignacion(asignacion.id, datos)
        onTerminar(`Asignación ${guardada.codigo} actualizada`)
      } else {
        const creada = await crearAsignacion(datos)
        onTerminar(`Asignación ${creada.codigo} creada en ${creada.rutaNombre}`)
      }
    })
  }

  function eliminar(id: number) {
    void guardar(async () => {
      await eliminarAsignacion(id)
      onTerminar('Asignación eliminada')
    })
  }

  return (
    <Dialogo titulo={asignacion ? 'Editar asignación' : 'Nueva asignación'} onCerrar={onCerrar}>
      <form className="formulario" onSubmit={enviar} noValidate {...eventosFormulario}>
        <Aviso mensaje={mensaje ?? rutas.error} />

        <div className="formulario__fila">
          <Campo etiqueta="Código" error={errorDe('codigo')}>
            <input
              name="codigo"
              value={valores.codigo}
              onChange={(e) => cambiar('codigo', e.target.value.toUpperCase())}
              maxLength={LARGO_CODIGO}
              autoComplete="off"
              placeholder="ASG-0001"
            />
          </Campo>

          <Campo etiqueta="Estado" error={errorDe('estado')}>
            <select
              name="estado"
              value={valores.estado}
              onChange={(e) => cambiar('estado', e.target.value as EstadoAsignacion)}
            >
              {ESTADOS.map((estado) => (
                <option key={estado} value={estado}>
                  {ETIQUETA_ESTADO[estado]}
                </option>
              ))}
            </select>
          </Campo>
        </div>

        <Campo etiqueta="Estudiante" error={errorDe('estudianteNombre')}>
          <input
            name="estudianteNombre"
            value={valores.estudianteNombre}
            onChange={(e) => cambiar('estudianteNombre', e.target.value)}
            maxLength={LARGO_MAXIMO_ESTUDIANTE}
            autoComplete="off"
          />
        </Campo>

        <Campo etiqueta="Ruta" error={errorDe('rutaId')}>
          <select name="rutaId" value={valores.rutaId} onChange={(e) => cambiar('rutaId', e.target.value)}>
            <option value="">{rutas.cargando ? 'Cargando rutas…' : 'Elige una ruta'}</option>
            {rutas.datos.map((ruta) => (
              <option key={ruta.id} value={ruta.id}>
                {ruta.nombre} (capacidad {ruta.capacidad})
              </option>
            ))}
          </select>
        </Campo>

        <Campo etiqueta="Teléfono del representante" error={errorDe('representanteTelefono')}>
          <input
            name="representanteTelefono"
            value={valores.representanteTelefono}
            onChange={(e) => cambiar('representanteTelefono', e.target.value)}
            maxLength={LARGO_TELEFONO}
            inputMode="numeric"
            autoComplete="off"
            placeholder="0991234567"
          />
        </Campo>

        <div className="formulario__fila">
          <Campo etiqueta="Fecha de inicio" error={errorDe('fechaInicio')}>
            <input
              name="fechaInicio"
              type="date"
              value={valores.fechaInicio}
              onChange={(e) => cambiar('fechaInicio', e.target.value)}
            />
          </Campo>

          <Campo etiqueta="Pensión mensual (USD)" error={errorDe('pension')}>
            <input
              name="pension"
              inputMode="decimal"
              autoComplete="off"
              value={valores.pension}
              onChange={(e) => cambiar('pension', e.target.value)}
              placeholder="0,00"
            />
          </Campo>
        </div>

        <AccionesFormulario
          textoGuardar={asignacion ? 'Guardar' : 'Crear asignación'}
          guardando={guardando}
          deshabilitado={hayErrores(errores)}
          onCancelar={onCerrar}
          onEliminar={asignacion && puedeEliminar ? () => eliminar(asignacion.id) : undefined}
          textoConfirmar="¿Eliminar esta asignación?"
        />
      </form>
    </Dialogo>
  )
}
