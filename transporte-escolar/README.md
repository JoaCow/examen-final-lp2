# Transporte escolar: asignación a rutas

**Examen final de Lenguajes de Programación II, tema 10** (ITQ, PAO II 2026). Una cooperativa asigna estudiantes a rutas
con capacidad limitada. Es un módulo nuevo sobre el proyecto base Control de Gastos, del que reutiliza el login con
**JWT**, los roles, el formato de errores y la publicación SOAP. La API del tema usa `@RestController`; los módulos
anteriores del proyecto base siguen con Servlets.

## Dónde está cada cosa

| Requisito | Archivo |
|---|---|
| R1 Base de datos | `transporte-escolar/bd.sql` |
| R2 API REST en capas | `backend/src/main/java/edu/uio/controlgastos/transporte/` (`controller` → `service` → `repository`) |
| R3 Regla de negocio | `transporte/service/AsignacionServiceImpl.java`, método `verificarCupo` |
| R3 Validación | `transporte/dto/AsignacionRequest.java` |
| R4 Front reactivo | `frontend/src/transporte/`, en la URL `/#/transporte` |
| R5 Seguridad por rol | `shared/seguridad/InterceptorSesion.java` (401 sin sesión, 403 al eliminar sin ser ADMIN) |
| R6 SOAP | `transporte/soap/AsignacionesSoap.java` |
| R7 Evidencias | Este README, `IA.md` en la raíz y `Transporte-Escolar.postman_collection.json` |

## Modelo

```mermaid
erDiagram
    ruta ||--o{ asignacion : "tiene"
    ruta {
        bigint id PK
        varchar nombre UK
        integer capacidad "entre 5 y 45"
    }
    asignacion {
        bigint id PK
        varchar codigo UK "ASG-0001"
        varchar estudiante_nombre
        varchar representante_telefono "10 dígitos"
        date fecha_inicio
        numeric pension "mayor que 0"
        varchar estado "ACTIVA o SUSPENDIDA"
        bigint ruta_id FK
    }
```

## Cómo levantarlo

Requisitos: JDK 25, PostgreSQL 18, Node.js y pnpm. Los comandos se ejecutan desde la raíz del repositorio.

1. Crea la base desde cero (si ya tienes `control_gastos`, salta este paso):

```bash
createdb control_gastos && psql -d control_gastos -v ON_ERROR_STOP=1 -f bd/bd.sql
```

2. Agrega los roles y los usuarios de prueba (no borra nada):

```bash
psql -d control_gastos -v ON_ERROR_STOP=1 -f bd/roles.sql
```

3. Crea las 2 tablas del tema con su semilla (si ya existían, las reemplaza):

```bash
psql -d control_gastos -v ON_ERROR_STOP=1 -f transporte-escolar/bd.sql
```

4. Levanta el back, en el puerto 8080:

```bash
cd backend && ./mvnw spring-boot:run
```

5. Levanta el front en otra terminal y abre <http://localhost:5173/#/transporte>:

```bash
cd frontend && pnpm install && pnpm dev
```

La variable `JWT_SECRETO` (mínimo 32 caracteres) firma los tokens. Es opcional en local: sin ella, el back genera un
secreto al arrancar y hay que volver a iniciar sesión cada vez que se reinicia.

## Usuarios de prueba

| Usuario | Contraseña | Rol | Puede |
|---|---|---|---|
| `admin.prueba` | `Admin-Prueba-10` | ADMIN | Todo, incluido eliminar |
| `usuario.prueba` | `Usuario-Prueba-10` | USUARIO | Listar, consultar, crear y editar |

Son cuentas solo para probar en local. Quien se registra desde el front siempre recibe el rol USUARIO.

## API

| Método | Ruta | Respuestas |
|---|---|---|
| GET | `/api/v1/asignaciones` | 200, 401 |
| GET | `/api/v1/asignaciones/{id}` | 200, 401, 404 |
| POST | `/api/v1/asignaciones` | 201 + `Location`, 400, 401, 409 |
| PUT | `/api/v1/asignaciones/{id}` | 200, 400, 401, 404, 409 |
| DELETE | `/api/v1/asignaciones/{id}` | 204, 401, **403** si no es ADMIN, 404 |
| GET | `/api/v1/rutas` | 200, 401 (para el select del formulario) |

**SOAP:** `consultarAsignacionPorCodigo(codigo)` en `/ws/asignaciones`; el contrato está en
<http://localhost:8080/ws/asignaciones?wsdl>. Llama al mismo `AsignacionService` que REST y también exige el token en la
cabecera `Authorization`. Si el código no existe responde un SOAP Fault, que en SOAP 1.1 siempre viaja con HTTP 500; el
código equivalente (404) va dentro de `detail`.

## Regla de negocio

Una ruta no puede tener más asignaciones **ACTIVAS** que su capacidad; si está llena, responde **409**.

- Se revisa al **crear** y al **editar**: reactivar una asignación suspendida o cambiarla de ruta también ocupa un cupo.
- Al editar no se cuenta a sí misma; si lo hiciera, en una ruta llena no se podría ni corregir un teléfono.
- La ruta se bloquea con `SELECT … FOR UPDATE` mientras se cuenta y se guarda. Sin ese bloqueo, dos personas podrían
  ocupar el último cupo a la vez.
- Un `CHECK` no sirve para esta regla: solo ve la fila que se guarda, no puede contar las demás.

## Cómo probarlo

En Postman: **Import** → `Transporte-Escolar.postman_collection.json` → **Run collection**. Son 21 peticiones en orden, que
incluyen el 400, 401, 403, 404, 409 y los dos SOAP Fault. Necesita la semilla recién cargada (paso 3).

Resultado del 15 de diciembre de 2026 a las 11:10: 21 peticiones y **30 comprobaciones, todas correctas**. Los códigos en
rojo (400, 401, 403, 404, 409 y 500) son los errores que cada prueba espera.

![Resultado de la colección en Postman: 30 comprobaciones correctas y 0 fallos](capturas/postman-1.webp)

Para ver el **JWT**, envía «Entrar como administrador» y abre la vista **Visualize** de la respuesta: muestra el token, su
contenido (usuario, rol y vencimiento) y la firma.

La ruta «Norte - Carcelén» viene llena a propósito (5 de 5): crear ahí una asignación activa provoca el 409 al instante.
El 403 se prueba con Postman, porque el front no le muestra «Eliminar» al usuario común.

Pruebas automáticas (no necesitan la base de datos):

```bash
cd backend && ./mvnw test
```
