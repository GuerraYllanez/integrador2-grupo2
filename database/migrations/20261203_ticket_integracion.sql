CREATE TABLE IF NOT EXISTS ticket_integracion (
  id_ticket INT PRIMARY KEY,
  jira_key VARCHAR(40) NOT NULL UNIQUE,
  jira_url VARCHAR(500) NOT NULL,
  github_url VARCHAR(500) NOT NULL,
  CONSTRAINT fk_ticket_integracion_ticket FOREIGN KEY (id_ticket)
    REFERENCES ticket(id_ticket) ON DELETE CASCADE
);
