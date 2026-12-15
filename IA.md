# Declaración de uso de inteligencia artificial

Examen final de LP2, tema 10: **Transporte escolar**. Al final está la declaración anterior, la del proyecto base.

## 1. Herramientas y versión

**Claude Code** (pestaña Code de la app de escritorio de Claude, de Anthropic) con el modelo **Claude Opus 5.5**
(`claude-opus-5-5`), el 15 de diciembre de 2026.

## 2. Para qué la usé

- Analizar el PDF del examen y comparar mis proyectos para elegir la base.
- Preparar la base (commit `base-examen`): sesión con JWT, roles ADMIN y USUARIO y respuesta 403.
- Escribir el módulo de transporte: `bd.sql`, API REST, regla del cupo, SOAP, pantalla en React, pruebas, colección de
  Postman y documentación.
- Crear el repositorio y los commits.

## 3. Prompts principales (copiados tal como los escribí)

1. > analiza el documento, mi tema es el 10
2. > no entiendo lo que dispone el profe, porque usar la base del control de gastos en vez de hacer todo de acuerdo al tema desde cero, y aunque si al control de gastos solo le falta roles y 403
3. > ok comienza con la actividad, usemos jwt, veras que el tema es transporte escolar: asignacion a rutas
4. > entonces este examen subelo a su propio repo en github el nombre estaba en el documento no me acuerdo cual
5. Después de consultarlo con el docente, sobre si valían los Servlets:
   > solo rest controller

## 4. Qué partes fueron asistidas por IA

**Todo el código del módulo lo generó la IA**, igual que sus pruebas, el `bd.sql`, la colección de Postman y este documento.

## 5. Qué modifiqué del código generado

**Cambio 1, aplicado por mí en el editor.** En `frontend/src/transporte/AsignacionFormulario.tsx`, función `validar`. Al
escribir 0 en Pensión, el mensaje hablaba de «El monto», porque reutilizaba la validación de los gastos. La IA señaló el
detalle y me propuso el código; yo lo apliqué:

```tsx
// Antes: «El monto debe ser mayor que cero»
pension: errorDeMonto(valores.pension, DIGITOS_ENTEROS_PENSION),

// Después: «La pensión debe ser mayor que cero»
pension:
  parsearMonto(valores.pension) === 0
    ? 'La pensión debe ser mayor que cero'
    : errorDeMonto(valores.pension, DIGITOS_ENTEROS_PENSION),
```

**Cambio 2, pedido por mí y aplicado por la IA.** Pasar el módulo de Servlets a `@RestController`, después de consultarlo
con el docente:

| Antes (lo que propuso la IA) | Después (lo que pedí) |
|---|---|
| `AsignacionServlet extends ServletApi`, con `doGet`, `doPost`, `doPut` y `doDelete` | `AsignacionController` con `@GetMapping`, `@PostMapping`, `@PutMapping` y `@DeleteMapping` |
| El JSON y la validación se leían a mano con `leerJson` | `@Valid @RequestBody AsignacionRequest` |
| Cada método llamaba a `autenticar(peticion)` | `InterceptorSesion` revisa la sesión y el rol antes del controlador |
| Los errores los convertía `ServletApi.service` | Los convierte `ManejadorErroresRest` (`@RestControllerAdvice`) |

El `AsignacionService`, la regla del cupo y el SOAP no cambiaron, porque no dependen de cómo llega la petición.

## 6. Cómo se verificó

Lo ejecutó la IA el 15 de diciembre de 2026, y lo repitió después del cambio a `@RestController` (salvo las pruebas en
`psql` y en el navegador):

- 148 pruebas automáticas del back, sin fallos.
- Las 21 peticiones de la colección contra el servidor y PostgreSQL: 200, 201, 204, 400, 401, 403, 404, 409 y SOAP Fault.
- En `psql`, 7 sentencias inválidas (capacidad 4, nombre repetido, estado inexistente, pensión 0, código repetido, ruta
  inexistente y teléfono corto): la base rechazó todas.
- 10 peticiones simultáneas por el último cupo de una ruta: una recibió 201 y las otras nueve, 409.
- En el navegador: errores por campo, Guardar deshabilitado, el 409 visible, y crear, editar y eliminar. Después del cambio
  de la pensión se repitió el formulario: mensaje nuevo con 0, Guardar deshabilitado y el 409 de la ruta llena.

Lo ejecuté yo:

- En la terminal, `bd/roles.sql` y `transporte-escolar/bd.sql` sobre mi base: los dos corrieron sin errores.
- En Postman, la colección completa a las 11:10: 21 peticiones y 30 comprobaciones correctas, incluidos los errores 400, 401,
  403, 404 y 409 y los SOAP Fault. Las capturas están en el README.

## 7. Un error o limitación de la IA

**La IA hizo el módulo con Servlets y no con `@RestController`.** Siguió la costumbre de mi proyecto base, aunque el examen
pide una API REST con Controller. La propia IA lo dejó anotado como duda para el docente; se lo consulté, me confirmó que
solo vale `@RestController` y pedí el cambio. Se comprobó repitiendo las 21 peticiones: respondieron los mismos códigos.

## 8. Qué decidí y escribí sin IA

- Decidí usar **JWT** para la sesión.
- Decidí publicar el examen en un repositorio propio y privado.
- Consulté con el docente qué tecnología aceptaba y decidí el cambio a `@RestController`.

**Código:** no escribí código del módulo sin IA. El cambio de la pensión (apartado 5) lo apliqué yo, pero a partir de una
propuesta de la IA.

---

# Declaración del proyecto base (Control de Gastos)

Es la declaración que ya tenía el proyecto antes del examen.

### 1. Herramientas y versión

| | |
|---|---|
| Herramienta | **Claude Code** (pestaña Code de la app de escritorio de Claude, de Anthropic) |
| Modelo | Claude Opus (la última sesión, de diciembre de 2026, con **Claude Opus 5.5**, `claude-opus-5-5`) |
| Período | Del 17 de noviembre al 12 de diciembre de 2026 |

### 2. Para qué la usé

- Generar el backend (Servlets, servicios, repositorios, DTO, validación y manejo de errores) y el frontend en React.
- Explicarme las diapositivas de clase (S14, S15, S22, S25) y aplicarlas al proyecto.
- El servicio SOAP de movimientos, la prueba de estrés, el `bd.sql`, el simulador del banco y la documentación.
- Redactar el borrador de esta sección 6 y de la conclusión del README a partir de lo que hice y decidí.
- Revisar la seguridad: versiones sin vulnerabilidades, que no se suban credenciales y que la API no filtre datos.

### 3. Prompts principales (copiados tal como los escribí)

1. > Control de gastos app web y futura app mobil, se va usar java spring, por ahora crud, primero backend

   y después:

   > tambien aplicar SOLID, MVC, organizacion de la carpetas MODULAR

2. > todo el proyecto vamos usar servlet, si seria mejor rest pero por ahora servelt

3. > no soap el tipo de api para datos masivos, ya que vamos hacer el proceso de estres, primero soap y ya despues te digo como va ser la carga

   y la carga de la prueba:

   > bien prosigue la prueba sera: Saturar los datos con  2 mil, 5 mil,10k,20k,50k,100k

### 4. Qué generó la IA y qué cambié yo

**Lo generó la IA:** casi todo el código del backend y del frontend, las pruebas unitarias, la colección de Postman,
el `bd.sql`, el simulador del banco y los README.

**Lo decidí o cambié yo:**

- El tema (control de gastos) y que fuera **modular**: cada módulo (`autenticacion`, `categoria`, `movimiento`,
  `gastofijo`) con sus propias capas.
- **Servlets en lugar de REST**, para aprender HTTP a fondo. Primero, por indicación del docente, comparamos un módulo
  con Servlets y otro con REST; después elegí Servlets para todo el proyecto.
- Pedir la **validación de la cédula ecuatoriana** basándome en un algoritmo público
  (<https://gist.github.com/vickoman/7800717>), en el servicio y en el formulario de registro.
- Usar **SOAP para las cargas masivas** y definir los niveles de la prueba de estrés (de 2 000 a 100 000 movimientos).

**Ejemplo concreto:** en la primera versión del backend escribí "sabes que noto, que no hay MVC, no veo los controller".
La IA había puesto los servlets sin separar el controlador. Le pedí reorganizarlo como el profesor y desde entonces cada
módulo tiene `controller`, `service`, `repository`, `dto` y `model`.

### 5. Un error de la IA que detecté y cómo se corrigió

- **Faltaba MVC (lo detecté yo):** como se explica arriba, los servlets no tenían una capa de controlador clara.
  Se corrigió reorganizando cada módulo en capas.
- **Fecha en UTC en el simulador del banco (se detectó al probarlo):** el simulador ponía la fecha de "hoy" con
  `valueAsDate`, que usa la hora UTC. De noche en Ecuador ya era el día siguiente, y el backend rechazó el registro con
  un SOAP Fault ("La fecha no puede estar en el futuro"). Se corrigió usando la fecha local del navegador.
- **Ruta de Java equivocada en el README:** los comandos apuntaban a una versión de Java que ya no estaba instalada en
  mi Mac nueva. Se corrigió al preparar la entrega.

### 6. Qué partes escribí sin IA

La mayor parte del código la generó la IA. Lo que hice yo sin IA fue:

- **Elegir y defender el tema** y el alcance: control de gastos, primero el backend y después el frontend.
- **Las decisiones de arquitectura:** Servlets en vez de REST, estructura modular con MVC en cada módulo y SOAP para
  las cargas masivas, después de hablarlo con el docente en clase.
- **Definir la prueba de estrés:** los niveles (2 000 a 100 000 movimientos) y qué se quería medir.
- **Probar la aplicación a mano:** crear cuentas, registrar movimientos y gastos fijos, revisar los datos en DBeaver.
- **Revisar el código generado:** así noté que faltaba la capa de controladores (MVC) y pedí reorganizarlo.
- **El cambio en vivo** que pida el docente en la revisión.
