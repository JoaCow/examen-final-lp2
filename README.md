# Control de Gastos

Proyecto personal de **Lenguaje de Programación 2** (ITQ, Desarrollo de Software, PAO II 2026).
Aplicación web para llevar la cuenta de **ingresos y gastos personales**, con un servicio SOAP que recibe datos de un
sistema externo (un banco simulado).

> **Examen final, tema 10 (Transporte escolar):** está en el módulo `transporte`. Cómo levantarlo, los usuarios de prueba
> por rol y las peticiones están en [`transporte-escolar/README.md`](transporte-escolar/README.md).

### Pruebas del examen en Postman

Resultado del 15 de diciembre de 2026 a las 11:10: 21 peticiones y **30 comprobaciones, todas correctas**. Los códigos en
rojo (400, 401, 403, 404, 409 y 500) son los errores que cada prueba espera.

| | |
|---|---|
| ![Entrar con cada rol, listar rutas y asignaciones, y crear una asignación: todo en verde](transporte-escolar/capturas/postman-1.webp) | ![Buscar y editar con 200, sin token 401, datos inválidos 400 y ruta llena 409](transporte-escolar/capturas/postman-2.webp) |
| ![Código repetido 409, id inexistente 404, eliminar sin ser administrador 403 y WSDL 200](transporte-escolar/capturas/postman-3.webp) | ![SOAP con un código existente, los dos SOAP Fault, eliminar con 204 y el 404 final](transporte-escolar/capturas/postman-4.webp) |


```mermaid
flowchart LR
    F["Frontend React<br/>:5173"] -- "JSON + Bearer<br/>/api/v1" --> B["Backend Spring Boot<br/>Servlets :8080"]
    S["Simulador Banco Andino<br/>:5174"] -- "SOAP (XML)<br/>/ws/movimientos" --> B
    B -- "JPA y JDBC" --> P[("PostgreSQL<br/>control_gastos")]
```

| Quién llama | Cómo | Para qué |
|---|---|---|
| Frontend (usuarios) | **Servlets** (`HttpServlet` con JSON) en `/api/v1`, con token Bearer | CRUD de categorías, movimientos y gastos fijos, búsqueda y resumen |
| Simulador del banco | **SOAP** (JAX-WS): WSDL en `/ws/movimientos?wsdl` | Consultar un movimiento por su código y registrar consumos de tarjeta |

Las dos entradas llaman al **mismo `MovimientoService`**, así que las reglas no se duplican.

## Estructura

```text
├── backend/          Java 25 + Spring Boot 4 + Servlets + JAX-WS (Metro) + PostgreSQL (ver backend/README.md)
├── frontend/         React 19 + Vite 8 + TypeScript (ver frontend/README.md)
├── simulador-banco/  Pantalla del sistema externo: una página HTML que consume el SOAP
├── bd/bd.sql         Tablas, restricciones, índice y semilla
├── docs/             Modelo entidad-relación
├── transporte-escolar/  Examen final: bd.sql, colección de Postman y README del módulo
├── postman/          Colección con las peticiones JSON y SOAP
├── pruebas-estres/   Prueba de estrés del SOAP (2 000 a 100 000 movimientos) y sus resultados
└── IA.md             Declaración de uso de inteligencia artificial
```

## Cómo levantarlo

Requisitos: JDK 25, PostgreSQL 18, Node.js y pnpm.

### 1. Base de datos

```bash
createdb control_gastos
```

```bash
psql -d control_gastos -v ON_ERROR_STOP=1 -f bd/bd.sql
```

Si tu base es anterior a los roles, actualízala (no borra nada; también crea los usuarios de prueba):

```bash
psql -d control_gastos -v ON_ERROR_STOP=1 -f bd/roles.sql
```

El back no arranca sin las tablas del módulo de transporte:

```bash
psql -d control_gastos -v ON_ERROR_STOP=1 -f transporte-escolar/bd.sql
```

La conexión se configura con variables de entorno (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; ver
`backend/.env.example`). Sin ellas usa `localhost:5432/control_gastos` con tu usuario del sistema y sin clave.
Las cuentas de la semilla tienen contraseñas aleatorias que no se guardaron: para entrar, **crea tu cuenta** en el frontend.

### 2. Backend (puerto 8080)

```bash
cd backend && ./mvnw spring-boot:run
```

O en IntelliJ: `ControlGastosApplication` → ▶. Necesita `JAVA_HOME` apuntando a un JDK 25.

### 3. Frontend (puerto 5173)

```bash
cd frontend && pnpm install && pnpm dev
```

### 4. Simulador del sistema externo (puerto 5174)

```bash
jwebserver -p 5174 -d "$PWD/simulador-banco"
```

`jwebserver` viene con el JDK. Abre <http://localhost:5174>, vincula tu cuenta, registra un consumo y búscalo en el
frontend: aparece con `origen = SOAP` en la base. Si el backend está en otro puerto: `http://localhost:5174/?backend=http://localhost:8081`.

### Pruebas

```bash
cd backend && ./mvnw test
```

Postman: **Import** → `postman/Control-Gastos.postman_collection.json` y ejecutar la colección completa.

## Validación en tres barreras

1. **Frontend:** todos los formularios validan mientras se escribe (las mismas reglas del backend), muestran el error
   debajo de cada campo y dejan **Guardar deshabilitado** mientras haya errores. Los errores del back también se ven en el campo.
2. **Backend:** Bean Validation en los DTO (`@NotBlank`, `@Positive`, `@Digits`, `@PastOrPresent`…), con 400 y errores por
   campo. Lo que llega por SOAP pasa por **las mismas** reglas y, si falla, responde un SOAP Fault.
3. **Base de datos:** `UNIQUE`, `CHECK` y `FOREIGN KEY` como última barrera. Si se violan, el back responde **409**
   (o un SOAP Fault con estado 409).

## Códigos HTTP

`201` + `Location` al crear · `204` al eliminar · `400` datos inválidos · `401` sin sesión ·
`403` el rol no lo permite · `404` no existe ·
`409` duplicado o regla violada.

## Seguridad

- Contraseñas cifradas con PBKDF2 (600 000 iteraciones); de los tokens solo se guarda su hash SHA-256.
- La sesión es un **JWT** firmado con HMAC-SHA256 (`JWT_SECRETO`). Al salir se borra su fila en `sesiones` y deja de valer.
- Roles ADMIN y USUARIO: el registro siempre crea USUARIO, y el rol se lee de la base en cada petición, no del token.
- Ninguna credencial en el código: la conexión sale de variables de entorno y `.env` está en `.gitignore`.
- CORS solo para el frontend (5173) y el simulador (5174).
- Cada usuario ve solo sus datos: pedir un movimiento ajeno responde 404.

## Conclusión

Llevar el control de gastos a un CRUD completo me enseñó que la misma regla tiene que cumplirse en tres lugares:
el formulario avisa al instante, Bean Validation la vuelve a revisar en el backend y PostgreSQL es la última barrera
con `CHECK`, `UNIQUE` y `FOREIGN KEY`. Trabajar con Servlets en lugar de REST me obligó a entender HTTP de verdad:
leer el JSON a mano, elegir cada código (201, 204, 400, 404, 409) y armar las respuestas de error.

Lo que más me costó fue SOAP: publicar el servicio dentro de Spring Boot sin `web.xml`, entender el WSDL y lograr que
los errores salieran como SOAP Fault. La prueba de estrés también me enseñó algo que no esperaba: la carga de 100 000
movimientos no falló, pero la búsqueda se volvió lenta porque faltaba un índice. Eso se ve en el plan de ejecución
(`Seq Scan`) y se corrige con el índice `ix_movimientos_usuario_fecha`.

Si lo hiciera de nuevo, empezaría por el `bd.sql` y el modelo entidad-relación antes que por el código, y agregaría
los índices desde el principio en lugar de descubrir su falta con la prueba de estrés.
