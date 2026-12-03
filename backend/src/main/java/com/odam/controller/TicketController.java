package com.odam.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import com.odam.service.IncidentIntegrationsService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
@CrossOrigin(origins = "*")
public class TicketController {

    private final JdbcTemplate jdbcTemplate;
    private final IncidentIntegrationsService integrations;

    public TicketController(JdbcTemplate jdbcTemplate, IncidentIntegrationsService integrations) {
        this.jdbcTemplate = jdbcTemplate;
        this.integrations = integrations;
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listarTickets() {
        String sql = """
                SELECT
                    t.id_ticket,
                    t.codigo,
                    t.titulo,
                    t.modulo_afectado,
                    t.descripcion,
                    t.fecha_creacion,
                    t.id_estado,
                    e.nombre_estado,
                    t.id_prioridad,
                    p.nombre_prioridad,
                    p.tiempo_sla_minutos,
                    t.id_asignado_a,
                    a.nombre_responsable,
                    a.nivel_soporte,
                    x.jira_key, x.jira_url, x.github_url
                FROM ticket t
                JOIN estado_ticket e ON t.id_estado = e.id_estado
                JOIN prioridad p ON t.id_prioridad = p.id_prioridad
                LEFT JOIN asignado_a a ON t.id_asignado_a = a.id_asignado_a
                LEFT JOIN ticket_integracion x ON x.id_ticket = t.id_ticket
                ORDER BY t.id_ticket DESC
                """;

        List<Map<String, Object>> tickets = jdbcTemplate.queryForList(sql);
        return ResponseEntity.ok(tickets);
    }

    @PostMapping
    public ResponseEntity<?> crearTicket(@RequestBody Map<String, Object> body) {
        try {
            Object rawTitulo = body.get("titulo");
            Object rawModulo = body.get("modulo_afectado") != null
                    ? body.get("modulo_afectado")
                    : body.get("moduloAfectado");
            Object rawDescripcion = body.get("descripcion");
            Object rawPrioridad = body.get("id_prioridad") != null
                    ? body.get("id_prioridad")
                    : body.get("idPrioridad");

            if (rawTitulo == null || rawTitulo.toString().isBlank()
                    || rawDescripcion == null || rawDescripcion.toString().isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "El título y la descripción son obligatorios."));
            }

            int idPrioridad = 2;
            if (rawPrioridad != null) {
                idPrioridad = Integer.parseInt(rawPrioridad.toString());
            }
            if (idPrioridad < 1 || idPrioridad > 4) {
                return ResponseEntity.badRequest().body(Map.of("error", "La prioridad debe estar entre 1 y 4."));
            }

            // Asignación automática según prioridad:
            // P1 (1) -> Nivel 3 (id 3), P2 (2) -> Nivel 2 (id 2), P3/P4 (3, 4) -> Nivel 1 (id 1)
            int idAsignadoA = switch (idPrioridad) {
                case 1 -> 3;
                case 2 -> 2;
                default -> 1;
            };

            Integer total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ticket", Integer.class);
            int siguienteNumero = (total != null ? total : 0) + 1;
            String codigo = String.format("#INC-%03d", siguienteNumero);

            String titulo = rawTitulo.toString().trim();
            String moduloAfectado = rawModulo != null && !rawModulo.toString().isBlank()
                    ? rawModulo.toString().trim()
                    : "General";
            String descripcion = rawDescripcion.toString().trim();
            if (titulo.length() > 150 || moduloAfectado.length() > 100) {
                return ResponseEntity.badRequest().body(Map.of("error", "El título admite hasta 150 caracteres y el módulo hasta 100."));
            }

            String prioridad = jdbcTemplate.queryForObject(
                    "SELECT nombre_prioridad FROM prioridad WHERE id_prioridad = ?", String.class, idPrioridad);
            Map<String, String> externos = integrations.create(codigo, titulo, moduloAfectado, descripcion, prioridad);

            jdbcTemplate.update(
                    """
                    INSERT INTO ticket (
                        codigo, titulo, modulo_afectado, descripcion,
                        id_estado, id_prioridad, id_usuario_reporta, id_asignado_a
                    ) VALUES (?, ?, ?, ?, 1, ?, NULL, ?)
                    """,
                    codigo, titulo, moduloAfectado, descripcion, idPrioridad, idAsignadoA
            );

            Integer idCreado = jdbcTemplate.queryForObject("SELECT id_ticket FROM ticket WHERE codigo = ?", Integer.class, codigo);
            jdbcTemplate.update("INSERT INTO ticket_integracion (id_ticket, jira_key, jira_url, github_url) VALUES (?, ?, ?, ?)",
                    idCreado, externos.get("jira_key"), externos.get("jira_url"), externos.get("github_url"));

            String selectCreado = """
                    SELECT
                        t.id_ticket,
                        t.codigo,
                        t.titulo,
                        t.modulo_afectado,
                        t.descripcion,
                        t.fecha_creacion,
                        t.id_estado,
                        e.nombre_estado,
                        t.id_prioridad,
                        p.nombre_prioridad,
                        p.tiempo_sla_minutos,
                        t.id_asignado_a,
                        a.nombre_responsable,
                        a.nivel_soporte,
                        x.jira_key, x.jira_url, x.github_url
                    FROM ticket t
                    JOIN estado_ticket e ON t.id_estado = e.id_estado
                    JOIN prioridad p ON t.id_prioridad = p.id_prioridad
                    LEFT JOIN asignado_a a ON t.id_asignado_a = a.id_asignado_a
                    LEFT JOIN ticket_integracion x ON x.id_ticket = t.id_ticket
                    WHERE t.codigo = ?
                    LIMIT 1
                    """;

            Map<String, Object> creado = jdbcTemplate.queryForMap(selectCreado, codigo);
            return ResponseEntity.status(HttpStatus.CREATED).body(creado);
        } catch (NumberFormatException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", "La prioridad debe ser un valor numérico válido."));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al crear el ticket: " + ex.getMessage()));
        }
    }

    @PatchMapping("/{id}")
    public ResponseEntity<?> actualizarTicket(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> body) {
        try {
            String selectActual = """
                    SELECT id_ticket, id_estado, id_asignado_a
                    FROM ticket
                    WHERE id_ticket = ?
                    """;
            List<Map<String, Object>> encontrados = jdbcTemplate.queryForList(selectActual, id);
            if (encontrados.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Ticket no encontrado con id: " + id));
            }

            Map<String, Object> actual = encontrados.get(0);
            int idEstado = actual.get("id_estado") != null
                    ? ((Number) actual.get("id_estado")).intValue()
                    : 1;
            Integer idAsignadoA = actual.get("id_asignado_a") != null
                    ? ((Number) actual.get("id_asignado_a")).intValue()
                    : null;

            Object rawEstado = body.get("id_estado") != null
                    ? body.get("id_estado")
                    : body.get("idEstado");
            if (rawEstado != null && !rawEstado.toString().isBlank()) {
                idEstado = Integer.parseInt(rawEstado.toString());
            }
            if (idEstado < 1 || idEstado > 4) {
                return ResponseEntity.badRequest().body(Map.of("error", "El estado debe estar entre 1 y 4."));
            }

            boolean tieneAsignado = body.containsKey("id_asignado_a") || body.containsKey("idAsignadoA");
            if (tieneAsignado) {
                Object rawAsignado = body.containsKey("id_asignado_a")
                        ? body.get("id_asignado_a")
                        : body.get("idAsignadoA");
                if (rawAsignado == null || rawAsignado.toString().isBlank()) {
                    idAsignadoA = null;
                } else {
                    idAsignadoA = Integer.parseInt(rawAsignado.toString());
                }
            }
            if (idAsignadoA != null && jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM asignado_a WHERE id_asignado_a = ?", Integer.class, idAsignadoA) == 0) {
                return ResponseEntity.badRequest().body(Map.of("error", "El responsable seleccionado no existe."));
            }

            Integer estadoAnterior = ((Number) actual.get("id_estado")).intValue();
            if (idEstado != estadoAnterior) {
                List<Map<String, Object>> vinculaciones = jdbcTemplate.queryForList(
                        "SELECT jira_key, github_url FROM ticket_integracion WHERE id_ticket = ?", id);
                if (vinculaciones.isEmpty()) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                            "error", "Este incidente antiguo no tiene vínculos con Jira y GitHub."));
                }
                Map<String, Object> externo = vinculaciones.get(0);
                String estadoNombre = jdbcTemplate.queryForObject(
                        "SELECT nombre_estado FROM estado_ticket WHERE id_estado = ?", String.class, idEstado);
                integrations.updateStatus(String.valueOf(externo.get("jira_key")),
                        String.valueOf(externo.get("github_url")), estadoNombre);
            }

            jdbcTemplate.update(
                    """
                    UPDATE ticket
                    SET id_estado = ?, id_asignado_a = ?
                    WHERE id_ticket = ?
                    """,
                    idEstado, idAsignadoA, id
            );

            String selectActualizado = """
                    SELECT
                        t.id_ticket,
                        t.codigo,
                        t.titulo,
                        t.modulo_afectado,
                        t.descripcion,
                        t.fecha_creacion,
                        t.id_estado,
                        e.nombre_estado,
                        t.id_prioridad,
                        p.nombre_prioridad,
                        p.tiempo_sla_minutos,
                        t.id_asignado_a,
                        a.nombre_responsable,
                        a.nivel_soporte,
                        x.jira_key, x.jira_url, x.github_url
                    FROM ticket t
                    JOIN estado_ticket e ON t.id_estado = e.id_estado
                    JOIN prioridad p ON t.id_prioridad = p.id_prioridad
                    LEFT JOIN asignado_a a ON t.id_asignado_a = a.id_asignado_a
                    LEFT JOIN ticket_integracion x ON x.id_ticket = t.id_ticket
                    WHERE t.id_ticket = ?
                    LIMIT 1
                    """;

            Map<String, Object> actualizado = jdbcTemplate.queryForMap(selectActualizado, id);
            return ResponseEntity.ok(actualizado);
        } catch (NumberFormatException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Valores numéricos inválidos en id_estado o id_asignado_a."));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al actualizar el ticket: " + ex.getMessage()));
        }
    }
}
