export type EstadoAsignacion = 'ACTIVA' | 'SUSPENDIDA'

export const ESTADOS: EstadoAsignacion[] = ['ACTIVA', 'SUSPENDIDA']

export const ETIQUETA_ESTADO: Record<EstadoAsignacion, string> = {
  ACTIVA: 'Activa',
  SUSPENDIDA: 'Suspendida',
}

/** Ruta del transporte (RutaResponse). */
export interface RutaEscolar {
  id: number
  nombre: string
  capacidad: number
}

/** Asignación tal como la devuelve la API (AsignacionResponse). */
export interface Asignacion {
  id: number
  codigo: string
  estudianteNombre: string
  representanteTelefono: string
  /** Fecha AAAA-MM-DD. */
  fechaInicio: string
  pension: number
  estado: EstadoAsignacion
  rutaId: number
  rutaNombre: string
}

/** Datos para crear o editar (AsignacionRequest). Un valor null significa "no lo llenó". */
export interface AsignacionDatos {
  codigo: string
  estudianteNombre: string
  representanteTelefono: string
  fechaInicio: string | null
  pension: number | null
  estado: EstadoAsignacion
  rutaId: number | null
}
