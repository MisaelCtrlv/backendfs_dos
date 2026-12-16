# Backend – Ferretería Los Maestros

API REST en **Spring Boot 3 (Java 21)** con **Amazon RDS for PostgreSQL**, JWT y Swagger.
Proyecto semestral DSY1104 · Desarrollo Fullstack II · Sección DSY1104-005D.

**Integrantes:** Misael Concha, Bastián Araneda
**Frontend:** https://github.com/Bastian0711/Ferreteria-los-maestros

## Arquitectura

Arquitectura **cliente-servidor**: el frontend React consume directamente dos **servicios REST separados por dominio**.

| Servicio | Puerto | Tablas | Responsabilidad |
| --- | --- | --- | --- |
| `ms-usuarios` | 8081 | rol, usuarios | Registro, login con JWT, usuarios y roles |
| `ms-catalogo` | 8082 | categoria, producto, pedido, detalle_pedido | Catálogo, pedidos con control de stock, reportes y cobertura |

Ambos corren en una instancia EC2 (Ubuntu 24.04) y se conectan con TLS a una base RDS PostgreSQL
privada (`ferreteria-db`, sin acceso público; el security group solo acepta el puerto 5432 desde la EC2).

## Base de datos

Los scripts están en `sql/` y se ejecutan con `psql` desde la EC2:

1. `01_esquema.sql`: tablas del MER con claves primarias, foráneas, `UNIQUE` y `CHECK`.
2. `02_datos.sql`: 4 roles, 10 categorías y 85 productos (los mismos datos simulados del frontend).
3. `03_usuario_app.sql`: usuario `app_ferreteria` con permisos solo sobre los datos.
4. `04_subcategorias.sql`: agrega la columna `subcategoria` y la completa con el Excel del caso (se puede ejecutar más de una vez).

## Cómo ejecutar

Requisitos en la EC2: Java 21, Maven y acceso de red a la RDS.

```bash
cp .env.example .env      # completar DB_URL, DB_PASSWORD y JWT_SECRET
./ejecutar.sh ms-usuarios # puerto 8081 (en una terminal)
./ejecutar.sh ms-catalogo # puerto 8082 (en otra terminal)
```

- Swagger de ms-usuarios: `http://100.56.42.152:8081/swagger-ui.html`
- Swagger de ms-catalogo: `http://100.56.42.152:8082/swagger-ui.html`

Ambos usan el mismo `.env`. ms-catalogo no emite tokens: valida con la misma `JWT_SECRET` los que entrega ms-usuarios.

Al arrancar, ms-usuarios crea un usuario de prueba por rol si no existe (`admin@maestros.cl`, `vendedor@maestros.cl`,
`contratista@maestros.cl` y `cliente@maestros.cl`). Sus contraseñas se definen en el `.env` (`SEED_*_PASSWORD`) y
**no se publican en el repositorio**; se entregan al docente por un canal privado.

## Endpoints de ms-usuarios

| Método | Ruta | Acceso | Respuestas |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/registro` | Público (el servidor asigna el rol `cliente`) | 201, 400, 409 |
| POST | `/api/v1/auth/login` | Público | 200 con `accessToken`, 400, 401 |
| GET | `/api/v1/auth/me` | Con token | 200, 401 |
| GET | `/api/v1/usuarios` | admin | 200, 401, 403 |
| GET | `/api/v1/usuarios/{id}` | admin o el mismo usuario | 200, 401, 403, 404 |
| POST | `/api/v1/usuarios` | admin | 201, 400, 403, 409 |
| PUT | `/api/v1/usuarios/{id}` | admin o el mismo usuario (rol y estado: solo admin) | 200, 400, 403, 404 |
| DELETE | `/api/v1/usuarios/{id}` | admin (desactiva la cuenta) | 204, 403, 404, 409 |
| GET | `/api/v1/roles` | admin | 200, 401, 403 |

## Endpoints de ms-catalogo

| Método | Ruta | Acceso | Respuestas |
| --- | --- | --- | --- |
| GET | `/api/v1/categorias` | Público | 200 |
| GET | `/api/v1/categorias/{id}` | Público | 200, 404 |
| POST | `/api/v1/categorias` | admin | 201, 400, 401, 403, 409 (nombre repetido) |
| PUT | `/api/v1/categorias/{id}` | admin | 200, 400, 401, 403, 404, 409 |
| DELETE | `/api/v1/categorias/{id}` | admin | 204, 401, 403, 404, 409 (tiene productos) |
| GET | `/api/v1/productos?categoria=&subcategoria=&texto=` | Público | 200 |
| GET | `/api/v1/productos/{codigo}` | Público | 200, 404 |
| POST | `/api/v1/productos` | admin | 201, 400, 401, 403, 409 |
| PUT | `/api/v1/productos/{codigo}` | admin o vendedor | 200, 400, 401, 403, 404 |
| DELETE | `/api/v1/productos/{codigo}` | admin | 204, 401, 403, 404, 409 (tiene pedidos) |
| POST | `/api/v1/pedidos` | cliente o contratista | 201, 400, 401, 403, **409 sin stock** |
| GET | `/api/v1/pedidos?usuario=` | Con token (los propios; admin y vendedor ven todos o los de un usuario) | 200, 401, 403 |
| GET | `/api/v1/pedidos/{numero}` | Dueño, admin o vendedor | 200, 401, 403, 404 |
| PATCH | `/api/v1/pedidos/{numero}/estado` | admin o vendedor | 200, 400, 403, 404, **409 transición inválida** |
| PATCH | `/api/v1/pedidos/{numero}/anular` | Dueño (si está Pendiente), admin o vendedor | 200, 403, 404, 409 |
| GET | `/api/v1/pedidos/saldo` | contratista | 200, 401, 403 |
| GET | `/api/v1/reportes/ventas?desde=&hasta=` | admin o vendedor | 200, 400, 401, 403 |
| GET | `/api/v1/reportes/mas-vendidos?desde=&hasta=&limite=` | admin o vendedor | 200, 400, 401, 403 |
| GET | `/api/v1/reportes/clientes?desde=&hasta=` | admin o vendedor | 200, 400, 401, 403 |
| GET | `/api/v1/reportes/stock-critico` | admin o vendedor | 200, 401, 403 |
| GET | `/api/v1/cobertura?lat=&lng=` | Público | 200, 400 |

Los reportes se calculan desde los pedidos guardados (fechas `AAAA-MM-DD`; sin fechas, los últimos 30 días) y no
cuentan los pedidos anulados. La cobertura indica si una dirección de obra está dentro del radio de despacho
(10 km desde el local en La Serena, configurable en el `.env`).

### Regla de negocio: el pedido no puede superar el stock

Al crear un pedido, el servicio bloquea las filas de los productos (`SELECT ... FOR UPDATE`), revisa que cada
cantidad no supere el stock y, si alcanza, descuenta el stock y guarda el pedido en **una sola transacción**.
Si un producto no alcanza, responde **409** con el detalle y no se guarda nada. El bloqueo evita que dos clientes
compren al mismo tiempo la última unidad. Precios, total, condición de pago y usuario los calcula el servidor:
el contratista queda con "Pago pendiente a fin de mes"; el resto, "Pago al retirar o recibir".

Los errores responden siempre `{ "mensaje": "...", "detalles": [...] }`.

## Seguridad

- Contraseñas guardadas con hash **BCrypt**; nunca se devuelven en las respuestas.
- **JWT** firmado con HS256 (`JWT_SECRET`), con `sub`, `id`, `rol`, `iss`, `aud` y vencimiento de 2 horas.
- Sin token, con token alterado o vencido: **401**. Con rol insuficiente o sobre datos ajenos: **403**.
- El rol de un registro público lo asigna el servidor; solo un administrador cambia roles.
- CORS limitado a los orígenes de `CORS_ORIGINS`. Credenciales solo en `.env`, fuera de Git.

## Estado del trabajo

| Operación | Diseñado | Implementado | Probado |
| --- | --- | --- | --- |
| Tabla de usuarios | Sí | Sí | Sí |
| Inicio de sesión (JWT) | Sí | Sí | Sí |
| Registro de usuario | Sí | Sí | Sí |
| Modificar usuario | Sí | Sí | No |
| Listar usuarios | Sí | Sí | No |
| Eliminar o desactivar usuario | Sí | Sí | No |
| CRUD de productos y categorías | Sí | Sí | Sí |
| Subcategorías del Excel | Sí | Sí | Sí |
| Reportes (ventas, más vendidos, clientes, stock crítico) | Sí | Sí | Sí |
| Cobertura de despacho | Sí | Sí | Sí |
| Pedidos con control de stock (409) | Sí | Sí | No |
| Cambio de estado, anulación y saldo | Sí | Sí | No |

