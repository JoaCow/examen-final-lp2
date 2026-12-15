import { useEffect, useState, type ComponentType } from 'react'
import './App.css'
import { useSesion } from './autenticacion/contextoSesion.ts'
import { PantallaAcceso } from './autenticacion/PantallaAcceso.tsx'
import type { Usuario } from './autenticacion/autenticacionTypes.ts'
import { ProveedorSesion } from './autenticacion/ProveedorSesion.tsx'
import { CategoriasPagina } from './categorias/CategoriasPagina.tsx'
import { GastosFijosPagina } from './gastosFijos/GastosFijosPagina.tsx'
import { MovimientosPagina } from './movimientos/MovimientosPagina.tsx'
import { ProveedorNotificaciones } from './shared/notificaciones/ProveedorNotificaciones.tsx'
import { TransportePagina } from './transporte/TransportePagina.tsx'

type Pestana = 'movimientos' | 'gastosFijos' | 'categorias' | 'transporte'

const PESTANAS: { id: Pestana; etiqueta: string }[] = [
  { id: 'movimientos', etiqueta: 'Movimientos' },
  { id: 'gastosFijos', etiqueta: 'Gastos fijos' },
  { id: 'categorias', etiqueta: 'Categorías' },
  { id: 'transporte', etiqueta: 'Transporte escolar' },
]

/** Qué pantalla se dibuja en cada pestaña. */
const PANTALLAS: Record<Pestana, ComponentType> = {
  movimientos: MovimientosPagina,
  gastosFijos: GastosFijosPagina,
  categorias: CategoriasPagina,
  transporte: TransportePagina,
}

/** Nombre e ícono del encabezado: el transporte escolar es un módulo aparte de los gastos. */
const MARCA_GASTOS = { logo: '$', nombre: 'Control de Gastos' }
const MARCA_TRANSPORTE = { logo: '🚌', nombre: 'Transporte Escolar' }

/** La pestaña que indica la URL: `/#/transporte` abre Transporte escolar. Sin ruta conocida, Movimientos. */
function pestanaDeLaUrl(): Pestana {
  const ruta = window.location.hash.replace('#/', '')
  return PESTANAS.find(({ id }) => id === ruta)?.id ?? 'movimientos'
}

/** La app para un usuario con sesión: encabezado, pestañas y la pantalla elegida. */
function AppConSesion({ usuario, onSalir }: { usuario: Usuario; onSalir: () => void }) {
  const [pestana, setPestana] = useState<Pestana>(pestanaDeLaUrl)
  const Pantalla = PANTALLAS[pestana]
  const marca = pestana === 'transporte' ? MARCA_TRANSPORTE : MARCA_GASTOS

  // Al cambiar la URL (un clic en las pestañas, o Atrás y Adelante del navegador) cambia la pantalla.
  useEffect(() => {
    const actualizar = () => setPestana(pestanaDeLaUrl())
    window.addEventListener('hashchange', actualizar)
    return () => window.removeEventListener('hashchange', actualizar)
  }, [])

  return (
    <div className="app">
      <header className="encabezado">
        <h1 className="encabezado__titulo">
          <span className="encabezado__logo" aria-hidden="true">
            {marca.logo}
          </span>
          {marca.nombre}
        </h1>
        <nav className="pestanas" aria-label="Secciones">
          {PESTANAS.map(({ id, etiqueta }) => (
            <button
              key={id}
              type="button"
              className={`pestanas__boton${pestana === id ? ' pestanas__boton--activa' : ''}`}
              aria-current={pestana === id ? 'page' : undefined}
              onClick={() => (window.location.hash = `/${id}`)}
            >
              {etiqueta}
            </button>
          ))}
        </nav>
        <div className="cuenta">
          <span className="cuenta__nombre" title={`@${usuario.usuario}`}>
            Hola, {usuario.nombre}
          </span>
          <button type="button" className="boton boton--chico" onClick={onSalir}>
            Salir
          </button>
        </div>
      </header>

      <main className="contenido">
        <Pantalla />
      </main>
    </div>
  )
}

/** Decide qué mostrar según la sesión: cargando, pantalla de acceso o la app. */
function Contenido() {
  const { estado, salir } = useSesion()

  if (estado.tipo === 'verificando') {
    return <p className="cargando-pantalla">Cargando…</p>
  }
  if (estado.tipo === 'anonimo') {
    return <PantallaAcceso />
  }
  // La key hace que al cambiar de usuario se empiece desde cero (sin datos del anterior).
  return <AppConSesion key={estado.usuario.id} usuario={estado.usuario} onSalir={salir} />
}

function App() {
  return (
    <ProveedorNotificaciones>
      <ProveedorSesion>
        <Contenido />
      </ProveedorSesion>
    </ProveedorNotificaciones>
  )
}

export default App
