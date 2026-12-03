package com.odam.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Creates incidents in Jira and GitHub and mirrors subsequent status changes. */
@Service
public class IncidentIntegrationsService {
    private final RestClient http = RestClient.builder().build();

    @Value("${integrations.jira.url:}") private String jiraUrl;
    @Value("${integrations.jira.email:}") private String jiraEmail;
    @Value("${integrations.jira.token:}") private String jiraToken;
    @Value("${integrations.jira.project-key:}") private String jiraProject;
    @Value("${integrations.jira.issue-type:Task}") private String jiraIssueType;
    @Value("${integrations.github.token:}") private String githubToken;
    @Value("${integrations.github.repository:}") private String githubRepository;
    @Value("${integrations.jira.status.open:Tareas por hacer}") private String jiraOpenStatus;
    @Value("${integrations.jira.status.in-progress:En curso}") private String jiraInProgressStatus;
    @Value("${integrations.jira.status.resolved:En revisión}") private String jiraResolvedStatus;
    @Value("${integrations.jira.status.closed:Finalizada}") private String jiraClosedStatus;

    public boolean isConfigured() {
        return !blank(jiraUrl) && !blank(jiraEmail) && !blank(jiraToken)
                && !blank(jiraProject) && !blank(githubToken) && !blank(githubRepository);
    }

    public Map<String, String> create(String code, String title, String module, String description,
                                      String priority) {
        requireConfigured();
        String jiraKey = createJira(code, title, module, description, priority);
        String jiraBrowseUrl = jiraUrl.replaceAll("/+$", "") + "/browse/" + jiraKey;
        String githubIssueUrl = createGithub(code, title, module, description, priority, jiraBrowseUrl);
        return Map.of("jira_key", jiraKey, "jira_url", jiraBrowseUrl, "github_url", githubIssueUrl);
    }

    public void updateStatus(String jiraKey, String githubIssueUrl, String status) {
        requireConfigured();
        List<String> errors = new ArrayList<>();
        try {
            transitionJira(jiraKey, status);
        } catch (RuntimeException ex) {
            errors.add("Jira: " + readableError(ex));
        }
        try {
            updateGithub(githubIssueUrl, status);
        } catch (RuntimeException ex) {
            errors.add("GitHub: " + readableError(ex));
        }
        if (!errors.isEmpty()) {
            throw new IllegalStateException("No se pudo sincronizar el estado '" + status + "'. " + String.join(" | ", errors));
        }
    }

    private String createJira(String code, String title, String module, String description, String priority) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("project", Map.of("key", jiraProject));
        fields.put("issuetype", Map.of("name", jiraIssueType));
        fields.put("summary", "[" + code + "] " + title);
        fields.put("description", Map.of("type", "doc", "version", 1, "content", List.of(Map.of(
                "type", "paragraph", "content", List.of(Map.of("type", "text", "text",
                        "Módulo: " + module + "\nPrioridad: " + priority + "\n\n" + description))))));
        Map<?, ?> response = http.post().uri(jiraUrl.replaceAll("/+$", "") + "/rest/api/3/issue")
                .headers(h -> h.setBasicAuth(jiraEmail, jiraToken))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("fields", fields))
                .retrieve().body(Map.class);
        if (response == null || response.get("key") == null) throw new IllegalStateException("Jira no devolvió la clave de la incidencia.");
        return response.get("key").toString();
    }

    private String createGithub(String code, String title, String module, String description,
                                String priority, String jiraUrl) {
        String endpoint = "https://api.github.com/repos/" + githubRepository + "/issues";
        Map<?, ?> response = http.post().uri(endpoint).headers(this::githubHeaders)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "[" + code + "] " + title,
                        "body", "**Módulo:** " + module + "\n\n**Prioridad:** " + priority
                                + "\n\n" + description + "\n\nJira: " + jiraUrl
                                + "\n\n**ODAM Status:** Abierto"))
                .retrieve().body(Map.class);
        if (response == null || response.get("html_url") == null) throw new IllegalStateException("GitHub no devolvió el enlace de la issue.");
        return response.get("html_url").toString();
    }

    private void transitionJira(String key, String status) {
        String base = jiraUrl.replaceAll("/+$", "") + "/rest/api/3/issue/" + key;
        Map<?, ?> issue = http.get().uri(base + "?fields=status").headers(h -> h.setBasicAuth(jiraEmail, jiraToken))
                .retrieve().body(Map.class);
        Object fields = issue == null ? null : issue.get("fields");
        Object currentStatus = fields instanceof Map<?, ?> f ? f.get("status") : null;
        Object currentName = currentStatus instanceof Map<?, ?> s ? s.get("name") : null;
        if (currentName != null && matchesJiraStatus(currentName.toString(), status)) return;
        Map<?, ?> response = http.get().uri(base + "/transitions").headers(h -> h.setBasicAuth(jiraEmail, jiraToken))
                .retrieve().body(Map.class);
        Object rawTransitions = response == null ? null : response.get("transitions");
        List<?> transitions = rawTransitions instanceof List<?> list ? list : List.of();
        Map<?, ?> match = transitions.stream().filter(Map.class::isInstance).map(Map.class::cast)
                .filter(t -> {
                    Object to = t.get("to");
                    String name = to instanceof Map<?, ?> m ? String.valueOf(m.get("name")) : "";
                    return matchesJiraStatus(name, status);
                }).findFirst().orElseThrow(() -> new IllegalStateException(
                        "Jira no ofrece una transición al estado '" + status + "' para " + key + ". Configure el flujo de trabajo de Jira."));
        http.post().uri(base + "/transitions").headers(h -> h.setBasicAuth(jiraEmail, jiraToken))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("transition", Map.of("id", match.get("id").toString())))
                .retrieve().toBodilessEntity();
        Map<?, ?> updatedIssue = http.get().uri(base + "?fields=status").headers(h -> h.setBasicAuth(jiraEmail, jiraToken))
                .retrieve().body(Map.class);
        Object updatedFields = updatedIssue == null ? null : updatedIssue.get("fields");
        Object updatedStatus = updatedFields instanceof Map<?, ?> f ? f.get("status") : null;
        Object updatedName = updatedStatus instanceof Map<?, ?> s ? s.get("name") : null;
        if (updatedName == null || !matchesJiraStatus(updatedName.toString(), status)) {
            throw new IllegalStateException("Jira aceptó la transición, pero el estado actual de " + key
                    + " sigue siendo '" + (updatedName == null ? "desconocido" : updatedName) + "'.");
        }
    }

    private void updateGithub(String issueUrl, String status) {
        String[] parts = issueUrl.replace("https://github.com/", "").split("/");
        if (parts.length < 4 || !issueUrl.startsWith("https://github.com/")
                || !"issues".equals(parts[2]) || !parts[3].matches("\\d+")) {
            throw new IllegalStateException("Enlace de issue de GitHub inválido: " + issueUrl);
        }
        String state = status.equalsIgnoreCase("Cerrado") ? "closed" : "open";
        String endpoint = "https://api.github.com/repos/" + parts[0] + "/" + parts[1] + "/issues/" + parts[3];
        Map<?, ?> issue = http.get().uri(endpoint).headers(this::githubHeaders).retrieve().body(Map.class);
        String body = issue == null || issue.get("body") == null ? "" : issue.get("body").toString();
        String statusLine = "**ODAM Status:** " + status;
        String statusLinePattern = "(?m)^\\*\\*ODAM Status:\\*\\*.*$";
        boolean hasStatus = java.util.regex.Pattern.compile(statusLinePattern).matcher(body).find();
        String updatedBody = hasStatus
                ? body.replaceFirst(statusLinePattern, java.util.regex.Matcher.quoteReplacement(statusLine))
                : body.stripTrailing() + "\n\n" + statusLine;
        http.patch().uri(endpoint).headers(this::githubHeaders).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("state", state, "body", updatedBody))
                .retrieve().toBodilessEntity();
        Map<?, ?> updatedIssue = http.get().uri(endpoint).headers(this::githubHeaders).retrieve().body(Map.class);
        String actualState = updatedIssue == null ? "" : String.valueOf(updatedIssue.get("state"));
        String actualBody = updatedIssue == null || updatedIssue.get("body") == null
                ? "" : updatedIssue.get("body").toString();
        if (!state.equalsIgnoreCase(actualState) || !actualBody.contains(statusLine)) {
            throw new IllegalStateException("GitHub no confirmó el estado '" + status + "' en " + issueUrl + ".");
        }
    }

    private void githubHeaders(HttpHeaders headers) {
        headers.setBearerAuth(githubToken);
        headers.set("Accept", "application/vnd.github+json");
        headers.set("X-GitHub-Api-Version", "2022-11-28");
    }

    private void requireConfigured() {
        if (!isConfigured()) throw new IllegalStateException("Integraciones incompletas: configure las variables JIRA_URL, JIRA_EMAIL, JIRA_API_TOKEN, JIRA_PROJECT_KEY, GITHUB_TOKEN y GITHUB_REPOSITORY.");
        if (!jiraUrl.startsWith("https://") || !githubRepository.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
            throw new IllegalStateException("Configuración inválida: JIRA_URL debe ser HTTPS y GITHUB_REPOSITORY debe tener formato propietario/repositorio.");
        }
    }
    private boolean matchesJiraStatus(String jiraStatus, String odamStatus) {
        String current = compactStatus(jiraStatus);
        String configuredTarget = compactStatus(normalizedStatus(odamStatus));
        if (current.equals(configuredTarget)) return true;

        Set<String> aliases = switch (odamStatus.toLowerCase(Locale.ROOT)) {
            case "abierto" -> Set.of("open", "abierto", "abierta", "todo", "porhacer", "tareasporhacer", "backlog");
            case "en progreso" -> Set.of("inprogress", "enprogreso", "encurso", "doing", "workinprogress");
            case "resuelto" -> Set.of("resolved", "resuelto", "resuelta", "inreview", "enrevision", "review");
            case "cerrado" -> Set.of("closed", "cerrado", "cerrada", "done", "complete", "completed", "finalizado", "finalizada");
            default -> Set.of();
        };
        return aliases.contains(current) || aliases.contains(configuredTarget);
    }

    private String normalizedStatus(String status) {
        String configured = switch (status.toLowerCase(Locale.ROOT)) {
            case "abierto" -> jiraOpenStatus;
            case "en progreso" -> jiraInProgressStatus;
            case "resuelto" -> jiraResolvedStatus;
            case "cerrado" -> jiraClosedStatus;
            default -> status;
        };
        return compactStatus(configured);
    }

    private String compactStatus(String status) {
        return StringUtils.trimAllWhitespace(status).toLowerCase(Locale.ROOT)
                .replace("á", "a").replace("é", "e").replace("í", "i")
                .replace("ó", "o").replace("ú", "u");
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }

    private String readableError(RuntimeException ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) return ex.getClass().getSimpleName();
        return message.length() > 400 ? message.substring(0, 400) : message;
    }
}
