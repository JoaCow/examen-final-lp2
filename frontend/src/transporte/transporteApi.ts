import { peticion } from '../shared/api/clienteHttp.ts'
import type { Asignacion, AsignacionDatos, RutaEscolar } from './transporteTypes.ts'

const RUTA = '/asignaciones'

export function listarAsignaciones(): Promise<Asignacion[]> {
  return peticion<Asignacion[]>(RUTA)
}

export function listarRutas(): Promise<RutaEscolar[]> {
  return peticion<RutaEscolar[]>('/rutas')
}

export function crearAsignacion(datos: AsignacionDatos): Promise<Asignacion> {
  return peticion<Asignacion>(RUTA, { metodo: 'POST', cuerpo: datos })
}

export function actualizarAsignacion(id: number, datos: AsignacionDatos): Promise<Asignacion> {
  return peticion<Asignacion>(`${RUTA}/${id}`, { metodo: 'PUT', cuerpo: datos })
}

export function eliminarAsignacion(id: number): Promise<void> {
  return peticion<void>(`${RUTA}/${id}`, { metodo: 'DELETE' })
}
