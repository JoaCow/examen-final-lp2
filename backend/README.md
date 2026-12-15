# Control de Gastos · Backend

API para registrar **ingresos y gastos personales**, hecha con **Servlets** (Jakarta Servlet)
para trabajar HTTP "a mano" y entenderlo mejor. La usa el frontend web (React) y, más adelante,
una app móvil; todo se expone como JSON bajo `/api/v1`. Para cargas masivas (y la prueba de estrés)
hay además un **servicio web SOAP** de movimientos en `/ws/movimientos` (JAX-WS, como en la S25).

Stack: **Java 25 · Jakarta Servlet (Tomcat embebido de Spring Boot 4.1.2) · Spring Data JPA ·
Bean Validation · JAX-WS (Metro `jaxws-rt` 4.0.5) · PostgreSQL · Maven**. Spring Boot se usa para arrancar Tomcat, inyectar
dependencias y acceder a la base; la capa web son servlets propios.

## Ejecutar

Requisitos: JDK 25 y PostgreSQL encendido con una base `control_gastos`
creada con `../bd/bd.sql` (tablas, restricciones, índice y semilla). Hibernate no crea tablas
(`ddl-auto=validate`): solo comprueba que las entidades coincidan con la base.

```bash
createdb control_gastos
```

```bash
JAVA_HOME=~/Library/Java/JavaVirtualMachines/temurin-25.0.5.1/Contents/Home ./mvnw spring-boot:run
```

En IntelliJ: abrir `ControlGastosApplication.java` y pulsar ▶ junto a `main`.
La API queda en `http://localhost:8080/api/v1`.

Por defecto se conecta a `jdbc:postgresql://localhost:5432/control_gastos` con tu usuario de
macOS y sin clave. Para usar otros datos, copia `.env.example` como `.env` y carga esas
variables (ver los comentarios del archivo).

Pruebas automáticas (no necesitan la base de datos):

```bash
JAVA_HOME=~/Library/Java/JavaVirtualMachines/temurin-25.0.5.1/Contents/Home ./mvnw test
```

Pruebas manuales: en Postman, **Import** → `../postman/Control-Gastos.postman_collection.json`
y **Run collection**. Las peticiones van en orden: primero crean una cuenta de prueba
(`prueba-postman`) o inician sesión con ella, guardan el token y lo usan en el resto.

Para ver HTTP completo (petición y respuesta con todas las cabeceras):

```bash
curl -v http://localhost:8080/api/v1/categorias
```

## Cómo atiende una petición un servlet

```text
Navegador / app ──HTTP──▶ Tomcat ──▶ Filtros (CorsFilter, RegistroTiempos)
                                       │
                                       ▼  según la URL (registrado con ServletRegistrationBean)
                          AutenticacionServlet  /api/v1/auth/*
                          CategoriaServlet      /api/v1/categorias/*
                          MovimientoServlet     /api/v1/movimientos/*
                          GastoFijoServlet      /api/v1/gastos-fijos/*
                          WSServlet (Metro)     /ws/*   ← SOAP: MovimientosSoap en /ws/movimientos
                                       │
          ServletApi.service() ── elige doGet / doPost / doPut / doDelete según el método HTTP
                                       │   y atrapa las excepciones → código HTTP + JSON de error
                                       ▼
          doGet(...) del servlet: autenticar(token) → leer Ruta y parámetros → leerJson + validar
                                       │
                                       ▼
                     Servicio (reglas de negocio) ──▶ Repositorio ──▶ PostgreSQL
                                       │
                                       ▼
          responder(...): setStatus, cabeceras (Content-Type, Location, X-Total-Count) y JSON
```

Lo que cada servlet hace a mano (y que en un framework REST haría Spring):

| Tarea de HTTP | Dónde está |
|---|---|
| Elegir el método según `GET`/`POST`/`PUT`/`DELETE` | `HttpServlet.service` → `doGet`, `doPost`… |
| Leer la parte de la URL después del servlet (`/5`, `/resumen`) | `Ruta` (usa `getPathInfo()`) |
| Leer `?pagina=0&tipo=GASTO` y convertir tipos | `ParametrosConsulta` (usa `getParameter()`) |
| Comprobar `Authorization: Bearer <token>` | `ServletApi.autenticar` |
| Revisar `Content-Type`, leer el JSON y validar el DTO | `ServletApi.leerJson` (JsonMapper + Validator) |
| Elegir el código de estado y escribir cabeceras y JSON | `ServletApi.responder`, `responderCreado`, `responderSinContenido` |
| Convertir errores en 400/401/403/404/405/409/415/500 | `ServletApi.service` |
| Registrar el servlet en una URL (el antiguo `web.xml`) | `config/*ServletConfig` con `ServletRegistrationBean` |
| CORS (y la consulta previa `OPTIONS` del navegador) | `CorsConfig` (un filtro) |

## Endpoints

Todas las rutas, salvo crear cuenta e iniciar sesión, exigen la cabecera
`Authorization: Bearer <token>`. Sin ella (o con un token vencido o cerrado) responden **401**.
Un método que la ruta no acepta responde **405** con la cabecera `Allow`; un cuerpo que no es JSON,
**415**; una ruta que no existe, **404**.

| Método | Ruta | Qué hace | Respuestas |
|---|---|---|---|
| POST | `/api/v1/auth/registro` | Crea una cuenta (con cédula) y abre sesión (público) | 201, 400, 409 |
| POST | `/api/v1/auth/login` | Abre sesión y devuelve un token (público) | 200, 400, 401 |
| GET | `/api/v1/auth/yo` | Datos del usuario de la sesión | 200, 401 |
| POST | `/api/v1/auth/logout` | Cierra la sesión del token enviado | 204, 401 |
| GET | `/api/v1/categorias` | Lista las categorías (por nombre); cabecera `X-Total-Count` | 200 |
| GET | `/api/v1/categorias/{id}` | Una categoría | 200, 400, 404 |
| POST | `/api/v1/categorias` | Crea una categoría; cabecera `Location` | 201, 400, 409, 415 |
| PUT | `/api/v1/categorias/{id}` | Edita una categoría | 200, 400, 404, 409, 415 |
| DELETE | `/api/v1/categorias/{id}` | Elimina una categoría | 204, 404, 409 |
| GET | `/api/v1/movimientos` | Busca con filtros, orden y paginación (ver abajo) | 200, 400 |
| GET | `/api/v1/movimientos/resumen?desde=&hasta=` | Ingresos, gastos, balance y gastos por categoría del período | 200, 400 |
| GET | `/api/v1/movimientos/{id}` | Un movimiento | 200, 400, 404 |
| POST | `/api/v1/movimientos` | Registra un ingreso o gasto; cabecera `Location` | 201, 400, 404, 415 |
| PUT | `/api/v1/movimientos/{id}` | Edita un movimiento | 200, 400, 404, 415 |
| DELETE | `/api/v1/movimientos/{id}` | Elimina un movimiento | 204, 404 |
| GET | `/api/v1/gastos-fijos` | Lista los gastos fijos (próximo pago primero); cabecera `X-Total-Count` | 200 |
| GET | `/api/v1/gastos-fijos/resumen` | Total anual y mensual, y los pagos de los próximos 7 días | 200 |
| GET | `/api/v1/gastos-fijos/{id}` | Un gasto fijo | 200, 400, 404 |
| POST | `/api/v1/gastos-fijos` | Registra un gasto fijo; cabecera `Location` | 201, 400, 409, 415 |

Ejemplos de cuerpo:

```json
{ "nombre": "Comida", "tipo": "GASTO", "descripcion": "Almuerzos y supermercado" }
```

```json
{ "monto": 3.50, "fecha": "2026-11-17", "descripcion": "Almuerzo", "categoriaId": 1 }
```

Respuesta de un movimiento (el `tipo` sale de su categoría):

```json
{ "id": 1, "monto": 3.50, "fecha": "2026-11-17", "descripcion": "Almuerzo",
  "tipo": "GASTO", "categoriaId": 1, "categoriaNombre": "Comida" }
```

### Búsqueda y paginación de movimientos

`GET /api/v1/movimientos` filtra, ordena y pagina **en PostgreSQL** (no trae la tabla entera).
Todos los parámetros son opcionales y los filtros se combinan con AND:

| Parámetro | Ejemplo | Por defecto | Regla |
|---|---|---|---|
| `q` | `?q=almuerzo` | sin filtro | Busca en la descripción o en el nombre de la categoría, sin distinguir mayúsculas ni tildes |
| `tipo` | `?tipo=GASTO` | todos | `INGRESO` o `GASTO` |
| `categoriaId` | `?categoriaId=3` | todas | Una categoría del usuario |
| `desde` / `hasta` | `?desde=2026-11-01&hasta=2026-11-30` | sin límite | Fechas `AAAA-MM-DD`, incluidas; `desde` ≤ `hasta` |
| `orden` | `?orden=monto` | `fecha` | Lista blanca: `fecha` (recientes primero), `monto` (mayor primero), `categoria` (A–Z) |
| `pagina` | `?pagina=0` | `0` | Empieza en 0; no puede ser negativa |
| `tamano` | `?tamano=10` | `10` | Entre 1 y 50 |

Respuesta (`Pagina<T>` en `shared/response`), con la cabecera `X-Total-Count` igual a `totalElementos`
y `Cache-Control: no-store`:

```json
{ "contenido": [ { "id": 18, "monto": 4.00, "fecha": "2026-11-16", … } ],
  "pagina": 0, "tamano": 10, "totalElementos": 18, "totalPaginas": 2 }
```

- Una página posterior a la última devuelve `contenido` vacío con el mismo total (no es error).
- **SQL dinámico seguro:** `MovimientoEspecificaciones` agrega cada condición solo si llega el filtro
  (Criteria API de JPA: la misma idea que el `WHERE 1 = 1 AND …` de la S15). El texto del usuario
  viaja siempre como parámetro, nunca concatenado; además se escapan `%` y `_` para buscarlos como
  texto. `?q=' OR '1'='1` devuelve 0 resultados.
- **Conteo con los mismos filtros:** Spring Data hace el `COUNT(*)` con la misma `Specification`,
  así que la lista y el total nunca se contradicen.
- **Orden:** `ORDER BY` no acepta parámetros, por eso `OrdenMovimientos` traduce el texto a un criterio
  fijo (lista blanca) y cualquier otro valor responde 400. Todos los órdenes terminan en `id` para que
  las páginas no repitan filas.
- **Sin tildes en la base:** se usa `translate()` de PostgreSQL (no requiere la extensión `unaccent`).

`GET /api/v1/movimientos/resumen?desde=2026-11-01&hasta=2026-11-30` suma con un `GROUP BY` en la base:

```json
{ "desde": "2026-11-01", "hasta": "2026-11-30", "ingresos": 920.00, "gastos": 92.30, "balance": 827.70,
  "gastosPorCategoria": [ { "categoriaId": 1, "nombre": "Comida", "total": 85.00 }, … ] }
```

### Gastos fijos (módulo con JDBC puro)

Pagos que se repiten cada cierto tiempo: arriendo, internet, transporte, gimnasio… Es el mismo patrón
del módulo producto del CRM Artesanal (S22), aplicado al tema del proyecto. Cuerpo para crear uno:

```json
{ "nombre": "Internet del hogar", "monto": 28.50, "frecuencia": "MENSUAL",
  "medioPago": "TARJETA_DEBITO", "proximoPago": "2026-12-13" }
```

- `frecuencia`: `SEMANAL`, `MENSUAL`, `TRIMESTRAL` o `ANUAL`. `medioPago`: `EFECTIVO`, `TARJETA_DEBITO`,
  `TARJETA_CREDITO` o `TRANSFERENCIA`.
- `GET /api/v1/gastos-fijos/resumen` convierte cada gasto a lo que cuesta en un año
  (monto × veces que se paga: 52, 12, 4 o 1), los suma y divide para 12. `porPagar` lista los gastos
  cuyo próximo pago vence en 7 días o menos (incluidos los atrasados), del más urgente al menos urgente:

  ```json
  { "totalAnual": 3974.00, "totalMensual": 331.17, "diasAviso": 7,
    "porPagar": [ { "id": 3, "nombre": "Transporte (bus)", "proximoPago": "2026-12-02", … } ] }
  ```

- **Tabla y datos de ejemplo:** la tabla `gastos_fijos` y sus 5 gastos de ejemplo están en `../bd/bd.sql`,
  junto con el resto del esquema (este módulo no tiene entidades JPA).
- **Transacciones:** `JdbcGastoFijoRepository` envuelve el `DataSource` en `TransactionAwareDataSourceProxy`.
  Sin eso, al crear la primera cuenta el `UPDATE` de los datos sin dueño usaba otra conexión, no veía al
  usuario recién insertado (todavía sin confirmar) y fallaba la llave foránea.

### Reglas de negocio

- **Cada usuario ve y modifica solo sus categorías y movimientos.** Pedir o usar un id de otro
  usuario responde 404 (como si no existiera). Dos usuarios pueden tener categorías con el mismo nombre.
- **Categoría:** nombre obligatorio (máx. 50) y único sin distinguir mayúsculas; tipo `INGRESO` o `GASTO`.
  No se puede **cambiar el tipo** ni **eliminar** una categoría que ya tiene movimientos (409).
- **Gasto fijo:** nombre obligatorio (máx. 60) y único por usuario sin distinguir mayúsculas (409);
  monto mayor que cero con hasta 2 decimales (se guarda con 2); frecuencia y medio de pago obligatorios;
  la fecha del próximo pago no puede estar en el pasado.
- **Movimiento:** monto mayor que cero con hasta 2 decimales (se guarda siempre con 2: `460` → `460.00`);
  fecha obligatoria en formato `AAAA-MM-DD` y no futura; la categoría debe existir (404).
- Los textos se guardan sin espacios en los extremos; una descripción en blanco se guarda como `null`.

### Formato de los errores

Todos los errores tienen la misma forma (`RespuestaError`, escrita por `ServletApi`),
para que web y móvil los muestren igual:

```json
{
  "estado": 400,
  "error": "Bad Request",
  "mensaje": "Hay datos inválidos en la petición",
  "campos": { "monto": "El monto debe ser mayor que cero" },
  "ruta": "/api/v1/movimientos",
  "fecha": "2026-11-17T15:57:53.934Z"
}
```

Un error no previsto responde 500 con un mensaje genérico; el detalle solo queda en el log del servidor.

### Tiempos de respuesta

`RegistroTiempos` (un filtro de Servlet) anota en el log cuánto tardó cada petición:
`GET /api/v1/categorias → 200 en 1,84 ms`.

## Servicio SOAP de movimientos (cargas masivas)

Además de la API JSON, los movimientos se pueden registrar y consultar con **SOAP**, pensado para
cargas masivas y la prueba de estrés. Usa **JAX-WS** con **Metro** (`jaxws-rt`), igual que la S25,
y el mismo servicio de negocio (`MovimientoService`) que la API JSON: las reglas son las mismas.

| | |
|---|---|
| Endpoint | `POST http://localhost:8080/ws/movimientos` |
| Contrato (WSDL) | `http://localhost:8080/ws/movimientos?wsdl` (los tipos en `?xsd=1`) |
| Namespace | `http://controlgastos.uio.edu/movimientos` |
| Cabeceras | `Content-Type: text/xml; charset=utf-8`, `SOAPAction: ""` y `Authorization: Bearer <token>` |
| Versión | SOAP 1.1, estilo *document/literal wrapped* |

El token es el mismo de la API JSON (se obtiene con `POST /api/v1/auth/login`).

### Operaciones

| Operación | Qué hace |
|---|---|
| `registrarMovimientos` | Guarda de 1 a **1000** movimientos en **una sola transacción**: si uno falla, no se guarda ninguno. Responde cuántos se guardaron y sus ids, en el orden en que llegaron. |
| `buscarMovimientos` | La misma búsqueda de `GET /api/v1/movimientos`: `texto`, `tipo`, `categoriaId`, `desde`, `hasta`, `orden`, `pagina`, `tamano` (todos opcionales; tamaño de 1 a 50). |
| `consultarMovimiento` | Devuelve un movimiento por su código (`<codigo>` = id). Si no existe o es de otro usuario: SOAP Fault 404. |

Lo que llega por `registrarMovimientos` se guarda con `origen = SOAP` (lo registrado desde el frontend queda con `WEB`).

Petición para registrar un lote:

```xml
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                  xmlns:mov="http://controlgastos.uio.edu/movimientos">
  <soapenv:Header/>
  <soapenv:Body>
    <mov:registrarMovimientos>
      <movimiento>
        <monto>3.50</monto>
        <fecha>2026-12-01</fecha>
        <descripcion>Almuerzo</descripcion>
        <categoriaId>1</categoriaId>
      </movimiento>
      <movimiento>
        <monto>460.00</monto>
        <fecha>2026-12-02</fecha>
        <categoriaId>2</categoriaId>
      </movimiento>
    </mov:registrarMovimientos>
  </soapenv:Body>
</soapenv:Envelope>
```

Respuesta:

```xml
<S:Envelope xmlns:S="http://schemas.xmlsoap.org/soap/envelope/">
  <S:Body>
    <ns2:registrarMovimientosResponse xmlns:ns2="http://controlgastos.uio.edu/movimientos">
      <resultado><registrados>2</registrados><id>15</id><id>16</id></resultado>
    </ns2:registrarMovimientosResponse>
  </S:Body>
</S:Envelope>
```

Con curl (guarda el sobre en `lote.xml`):

```bash
curl -X POST http://localhost:8080/ws/movimientos -H 'Content-Type: text/xml; charset=utf-8' -H 'SOAPAction: ""' -H "Authorization: Bearer $TOKEN" --data-binary @lote.xml
```

En SoapUI: *File → New SOAP Project* y pega la URL del WSDL. En Postman está la carpeta **SOAP (movimientos)**.

### Errores (SOAP Fault)

En SOAP 1.1 **todo error responde HTTP 500** con un `Fault`. Para que el cliente sepa qué pasó,
`faultcode` dice de quién es la culpa (`Client` = la petición, `Server` = el servidor) y el `detail`
trae el código HTTP equivalente de la API JSON y los errores por campo, con la posición en el lote:

```xml
<S:Fault>
  <faultcode>S:Client</faultcode>
  <faultstring>Hay datos inválidos en la petición</faultstring>
  <detail>
    <falla xmlns="http://controlgastos.uio.edu/fallas">
      <estado>400</estado>
      <campo nombre="movimiento[1].monto">El monto debe ser mayor que cero</campo>
    </falla>
  </detail>
</S:Fault>
```

| `estado` | Cuándo |
|---|---|
| 400 | Datos inválidos, lote vacío o de más de 1000, filtro mal escrito (`<tipo>OTRO</tipo>`, `<desde>01/12/2026</desde>`) |
| 401 | Sin token, o token vencido o cerrado |
| 404 | Una categoría que no existe o es de otro usuario (no se guarda nada del lote) |
| 500 | Error inesperado: el detalle queda solo en el log del servidor |

### Cómo está hecho

- `movimiento/soap/MovimientosSoap`: la clase con `@WebService` y `@WebMethod` (como la `Calculadora` de la S25).
  Lee el token con el `WebServiceContext` que inyecta Metro (`@Resource`, como en la S29) y delega en el servicio.
- `shared/config/SoapConfig`: Spring Boot no usa `web.xml` ni `sun-jaxws.xml`, así que aquí se hace a mano lo
  que hacía el `WSServletContextListener`: crear cada endpoint y registrar el `WSServlet` de Metro en `/ws/*`.
  Cada módulo declara su servicio con un `@Bean EndpointSoap` (`movimiento/config/MovimientoSoapConfig`).
- `shared/soap/SoapApi`: lo común a los servicios SOAP (leer el token y convertir excepciones en `Fault`),
  como `ServletApi` para los servlets.
- `MovimientoSoapEntrada`, `MovimientoSoapSalida`, `PaginaMovimientosSoap`, `ResultadoLoteSoap`: JavaBeans
  para JAXB (todavía no admite records). `AdaptadorFecha` convierte `LocalDate` ↔ `AAAA-MM-DD`.
- Validación: cada movimiento del lote se revisa con las anotaciones de `MovimientoRequest` (las mismas de
  JSON) y se juntan todos los errores en una sola respuesta.
- Los filtros de `buscarMovimientos` llegan como texto y los convierte `ParametrosConsulta` (el mismo que usa
  el servlet). Con tipos de JAXB, un valor inválido como `<tipo>OTRO</tipo>` se volvía `null` sin avisar y la
  búsqueda ignoraba el filtro.
- Seguridad: las fallas no incluyen la traza de Java, el `GET /ws/movimientos` sin `?wsdl` no muestra la página
  de estado de Metro, y Metro rechaza las entidades externas en el XML (XXE).
- `RegistroTiempos` también mide `/ws/`: `POST /ws/movimientos → 200 en 249,66 ms` (lote de 1000, en la M3).

**Decisiones (Recomendación de Claude, no decidida):** el servicio es de **movimientos** (la tabla que más
crece); el límite de **1000 por lote** y el "todo o nada" en una transacción; las fallas con `<estado>` en el
`detail`; y la sesión con el mismo `Bearer` de la API JSON (la S29 usa usuario y clave BASIC del servidor).
La búsqueda mantiene el máximo de 50 por página de la API JSON. Estos valores se pueden ajustar cuando se
defina la carga de la prueba de estrés.

## Autenticación

Login sencillo hecho a mano, sin Spring Security ni librerías extra:

1. **Crear cuenta o iniciar sesión** devuelve un **JWT** firmado (HMAC-SHA256, `FirmadorJwt`) y su fecha de vencimiento:

   ```json
   { "token": "eyJ…", "expiraEn": "2026-11-24T16:58:14Z",
     "usuario": { "id": 1, "usuario": "joaquin", "nombre": "Joaquín" } }
   ```

2. El cliente (web o móvil) lo envía en cada petición: `Authorization: Bearer eyJ…`.
3. Cada servlet llama a `ServletApi.autenticar`, que lee la cabecera y valida el token con
   `ValidadorSesiones`; con el `UsuarioAutenticado` que devuelve, el servlet trabaja solo con sus datos.
4. `POST /auth/logout` borra la sesión. Las sesiones vencen a los 7 días (`app.sesion.duracion-dias`).

### Cédula al crear la cuenta

Crear cuenta pide la **cédula ecuatoriana**; iniciar sesión sigue siendo con usuario y contraseña:

```json
{ "nombre": "Joaquín", "cedula": "0900000001", "usuario": "joaquin", "contrasena": "una-clave-larga" }
```

La revisa `AutenticacionServiceImpl.registrar` con la clase `CedulaEcuatoriana` (solo Java, sin librerías),
que sigue el algoritmo del gist de vickoman (<https://gist.github.com/vickoman/7800717>):

| Paso | Regla | Mensaje en `campos.cedula` (400) |
|---|---|---|
| 1 | Exactamente 10 números | «La cédula debe tener exactamente 10 números» |
| 2 | Los dos primeros son la provincia: 01 a 24, o 30 (emitida en el exterior) | «Los dos primeros números de la cédula deben ser una provincia…» |
| 3 | El tercero es menor que 6 | «El tercer número de la cédula debe ser menor que 6» |
| 4 | Dígito verificador: los 9 primeros × 2, 1, 2, 1…; si un producto pasa de 9 se le resta 9; se suma todo y el décimo dígito debe ser `(10 − suma % 10) % 10` | «La cédula no es válida: revisa que la hayas escrito bien» |

Ejemplo: `1710034065` → 1·2 + 7·1 + 1·2 + 0 + 0 + 3·1 + 4·2 + 0 + (6·2 = 12 → 3) = 25 → 30 − 25 = **5** ✓.

- **Diferencias con el gist** (Recomendación de Claude, no decidida): el gist no revisa que sean solo números
  ni el tercer dígito, no acepta la provincia 30 y calcula la decena con el primer dígito de la suma, que
  falla cuando la suma es exactamente 9 (da 91 en vez de 1 y rechaza cédulas válidas como `0900000001`).
  Aquí se usa el módulo, que da el mismo resultado que el gist en todos los demás casos.
- **Una cuenta por cédula:** la columna `usuarios.cedula` es única; repetirla responde 409
  («Ya existe una cuenta con esa cédula»). Las cuentas creadas antes (2026-12-02) quedan con la cédula vacía
  y siguen entrando normalmente; Hibernate agrega la columna sola al arrancar.
- La cédula no se devuelve en ninguna respuesta (`UsuarioResponse` no la incluye).
- El frontend hace la misma revisión antes de enviar (`frontend/src/autenticacion/cedula.ts`), pero la que
  vale es la del backend: la del navegador se puede saltar.

Seguridad:

- Las contraseñas se guardan cifradas con **PBKDF2-HMAC-SHA256**, sal aleatoria y 600 000 iteraciones
  (lo que recomienda OWASP), con la clase `CifradorPbkdf2` usando solo Java. Formato:
  `pbkdf2-sha256$iteraciones$sal$hash`. Las iteraciones se cambian con `app.contrasenas.iteraciones`;
  como cada hash guarda las suyas, cambiar el valor no rompe las contraseñas ya guardadas.
- De los tokens se guarda solo su **hash SHA-256** (tabla `sesiones`): quien lea la base no puede usarlos.
- Si el usuario o la contraseña no coinciden, el mensaje es el mismo («Usuario o contraseña incorrectos»).
- El nombre de usuario se guarda en minúsculas: `Joaquin` y `joaquin` son la misma cuenta.
- No hay límite de intentos ni recuperación de contraseña (fuera del alcance del prototipo).

> En la MacBook Air 2018 (i5-8210Y) cifrar con 600 000 iteraciones tarda unos **4–6 segundos**,
> así que iniciar sesión o crear cuenta demora eso (solo esas dos acciones). En equipos más rápidos
> tarda menos de un segundo.

### Datos creados antes del login

Las categorías y movimientos que existían antes de agregar el login no tienen dueño (`usuario_id` nulo).
**El primer usuario que crea una cuenta los recibe automáticamente** (`DatosSinDueno`).
Para migrar una base de antes del login hay que quitar una sola vez la restricción vieja de nombre
único global (el nombre exacto de la restricción se ve con `\d categorias` en `psql`):

```sql
ALTER TABLE categorias DROP CONSTRAINT <nombre_de_la_restriccion_unique_de_nombre>;
```

Hibernate crea el resto al arrancar: las columnas `usuario_id`, la restricción
`uk_categorias_usuario_nombre` y las tablas `usuarios` y `sesiones`.

## Arquitectura

**Monolito modular** organizado por funcionalidad (*package by feature*): cada módulo tiene sus
propias capas y lo común va en `shared`.

```text
src/main/java/edu/uio/controlgastos
├── ControlGastosApplication.java
├── shared/
│   ├── servlet/       ServletApi (base de los servlets), Ruta, ParametrosConsulta, HerramientasServlet
│   ├── config/        CorsConfig (filtro CORS), RegistroTiempos (filtro), ServletApiConfig, RelojConfig,
│   │                  SoapConfig (publica los servicios SOAP)
│   ├── soap/          SoapApi (sesión y fallas), EndpointSoap, AdaptadorFecha
│   ├── exception/     Excepciones (cada una corresponde a un código HTTP) y RespuestaError
│   ├── response/      Pagina<T> (respuesta paginada reutilizable)
│   ├── seguridad/     UsuarioAutenticado, ValidadorSesiones, TokenBearer
│   └── util/          Textos (limpieza de texto)
├── autenticacion/
│   ├── controller/    AutenticacionServlet (Controlador)
│   ├── config/        AutenticacionServletConfig (registra el servlet)
│   ├── service/       AutenticacionService, CifradorContrasenas, CifradorPbkdf2,
│   │                  DatosSinDueno, AutenticacionServiceImpl, Tokens
│   ├── repository/    UsuarioRepository, SesionRepository
│   ├── model/         Usuario, Sesion
│   └── dto/           RegistroRequest, LoginRequest, SesionResponse, UsuarioResponse
├── categoria/
│   ├── controller/    CategoriaServlet (Controlador)
│   ├── config/        CategoriaServletConfig (registra el servlet)
│   ├── service/       CategoriaService, BuscadorCategorias, VerificadorUsoCategoria, CategoriaServiceImpl,
│   │                  CategoriasSinDueno
│   ├── repository/    CategoriaRepository
│   ├── model/         Categoria, TipoMovimiento
│   ├── dto/           CategoriaRequest, CategoriaResponse
│   └── mapper/        CategoriaMapper
└── movimiento/
    ├── controller/    MovimientoServlet (Controlador)
    ├── soap/          MovimientosSoap (@WebService), MovimientoSoapEntrada/Salida, PaginaMovimientosSoap,
    │                  ResultadoLoteSoap, MovimientoSoapMapper
    ├── config/        MovimientoServletConfig (registra el servlet), MovimientoSoapConfig (declara el endpoint SOAP)
    ├── service/       MovimientoService, MovimientoServiceImpl, OrdenMovimientos,
    │                  VerificadorUsoCategoriaPorMovimientos, MovimientosSinDueno
    ├── repository/    MovimientoRepository, MovimientoEspecificaciones (filtros), TotalPorCategoria
    ├── model/         Movimiento
    ├── dto/           MovimientoRequest, MovimientoResponse, FiltroMovimientos, ResumenResponse,
    │                  TotalCategoriaResponse
    └── mapper/        MovimientoMapper
└── gastofijo/                      (JDBC puro, sin JPA: el patrón del módulo producto de la S22)
    ├── controller/    GastoFijoServlet: GET, GET /{id}, POST y GET /resumen
    ├── config/        GastoFijoServletConfig (registra el servlet)
    ├── service/       GastoFijoService, GastoFijoServiceImpl, GastosFijosSinDueno
    ├── repository/    GastoFijoRepository (contrato), JdbcGastoFijoRepository (SQL con PreparedStatement)
    ├── model/         GastoFijo (JavaBean), Frecuencia y MedioPago (enums), ResumenGastosFijos (record)
    ├── dto/           GastoFijoRequest, GastoFijoResponse, ResumenGastosFijosResponse
    ├── mapper/        GastoFijoMapper
    └── exception/     GastoFijoNoEncontradoException (404), AccesoDatosException (envuelve SQLException → 500)

```

En este proyecto el "handler" de errores no se copia en cada módulo: es `ServletApi.service`, que ya
convierte las excepciones en códigos HTTP. Por eso `GastoFijoNoEncontradoException` hereda de
`RecursoNoEncontradoException` y responde 404 sin tocar `ServletApi`.

Para agregar un módulo nuevo (por ejemplo `presupuesto`), se crea su carpeta con las mismas
subcarpetas, un servlet en `controller/` que extienda `ServletApi` y su `config/*ServletConfig`; no hace falta tocar los demás.

### MVC con servlets

| Parte | Dónde está | Qué hace |
|---|---|---|
| **Modelo** | `model/` (+ `repository/` y `service/`) | Entidades JPA, acceso a datos y reglas de negocio |
| **Vista** | `dto/` (`*Response`) | El JSON que ve el cliente; no expone las entidades |
| **Controlador** | `controller/` (`*Servlet`) | Recibe la petición HTTP, la traduce y delega en el servicio. En MVC con Java web (Modelo 2), el servlet es el controlador |

### SOLID

| Principio | Cómo se aplica |
|---|---|
| **S** · Responsabilidad única | Servlet = HTTP; servicio = reglas; repositorio = datos; mapper = conversión; `ServletApi` = errores y JSON; `Ruta` y `ParametrosConsulta` = leer la URL. |
| **O** · Abierto/cerrado | Un módulo nuevo es otro servlet que extiende `ServletApi`, sin modificarla; un filtro de búsqueda nuevo es un método más en `MovimientoEspecificaciones`. |
| **L** · Sustitución de Liskov | Los cuatro servlets se pueden usar donde se espera un `ServletApi`/`HttpServlet`; trabajan con `CategoriaService`/`MovimientoService`, y cualquier implementación (la real o un mock en los tests) funciona igual. |
| **I** · Segregación de interfaces | El módulo movimiento solo ve `BuscadorCategorias` (un método), no todo el CRUD de categorías; los servlets solo ven `ValidadorSesiones`, no el registro ni el login. |
| **D** · Inversión de dependencias | Todo se inyecta por constructor y contra interfaces. `VerificadorUsoCategoria` la define categoria y la implementa movimiento; `DatosSinDueno` la define autenticacion y la implementan categoria y movimiento; `ValidadorSesiones` la define `shared` y la implementa autenticacion. Así no hay ciclos entre módulos. |

## Pruebas

119 pruebas en `src/test/java`:

- `*ServletTest`: cada servlet se ejecuta con peticiones simuladas (`MockHttpServletRequest`), sin
  levantar Tomcat: rutas, métodos (405 con `Allow`), códigos HTTP, cabeceras, validación, formato de
  errores y que sin token se responda 401 sin llegar al servicio. `ServletDePrueba` reúne las ayudas.
- `MovimientosSoapTest`: el servicio SOAP sin levantar Metro (con un `WebServiceContext` simulado): lote,
  errores por posición, filtros mal escritos, sin token y error inesperado sin detalles internos.
- `RutaYParametrosTest`: lectura de la ruta y de los parámetros de la URL.
- `*ServiceImplTest`: reglas de negocio con Mockito, sin base de datos (incluye registro, login,
  sesiones vencidas con un reloj fijo, paginación y la asignación de datos al primer usuario).
- `CifradorPbkdf2Test`, `PaginaTest`, `OrdenMovimientosTest`, `MovimientoEspecificacionesTest`.
- `ResumenGastosFijosTest`: totales por frecuencia, redondeo y qué gastos entran en «por pagar».
- `CedulaEcuatorianaTest`: cédulas válidas (incluida la provincia 30 y el caso de suma 9) y cada motivo de rechazo.
- `JdbcGastoFijoRepository` no tiene prueba automática (necesitaría PostgreSQL); se probó a mano con `curl`
  sobre una copia de la base y sobre una base vacía.

## Versión anterior con REST

El proyecto empezó con controladores REST de Spring (`@RestController`) y se pasó a Servlets el 2026-11-24
para aprender HTTP a fondo; las rutas `/api/v1` no cambiaron.
