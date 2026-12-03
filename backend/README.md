# ODAM Backend

Spring Boot 3 + Java 17 + Spring Security + JJWT + BCrypt + Spring Data JPA + MySQL.

## Seguridad
- STATELESS sessions.
- JWT con claims correo, rol, issuedAt y expiration.
- JJWT `verifyWith(key)` + `parseSignedClaims()`.
- BCryptPasswordEncoder.
- `JwtAuthenticationFilter` antes de UsernamePasswordAuthenticationFilter.
- `/api/admin/**` protegido con ROLE_ADMINISTRADOR.
- Bean Validation en DTOs.

## Arranque
`mvn spring-boot:run`

## Incidentes en Jira y GitHub
Al registrar un incidente, el backend crea una issue en el proyecto de Jira y otra en el repositorio de GitHub, y almacena ambas referencias en `ticket_integracion`. Los cambios se reflejan en Jira y GitHub; GitHub conserva sus estados `open`/`closed` y el cuerpo de la issue incluye la marca `ODAM Status` para distinguir los cuatro estados de ODAM. Jira debe tener transiciones disponibles hacia los estados configurados.

Configura en el entorno del backend (Variables del servicio backend en Railway) `JIRA_URL`, `JIRA_EMAIL`, `JIRA_API_TOKEN`, `JIRA_PROJECT_KEY`, `JIRA_ISSUE_TYPE`, `GITHUB_TOKEN` y `GITHUB_REPOSITORY` (formato `propietario/repositorio`). El token de GitHub debe permitir crear y editar issues; el usuario de Jira necesita permisos para crear y transicionar issues en el proyecto. Los secretos se mantienen únicamente en el backend. Los estados Jira de destino se pueden ajustar con `JIRA_STATUS_OPEN`, `JIRA_STATUS_IN_PROGRESS`, `JIRA_STATUS_RESOLVED` y `JIRA_STATUS_CLOSED`; los valores predeterminados corresponden a las columnas del tablero `Tareas por hacer`, `En curso`, `En revisión` y `Finalizada`. En GitHub, Abierto/En Progreso/Resuelto permanecen abiertos y Cerrado pasa a cerrado; el cuerpo conserva el estado ODAM exacto.

Para una base Railway ya creada, ejecuta `database/migrations/20261203_ticket_integracion.sql` contra la base de ODAM antes del redeploy. Incidentes anteriores a la integración no tienen referencias externas y no se pueden sincronizar hasta asociarlos con sus issues.
