-- ============================================================
-- ODAM - SISTEMA DE GESTION ODONTOLOGICA
-- ============================================================

CREATE TABLE IF NOT EXISTS roles (
    id_rol INT AUTO_INCREMENT PRIMARY KEY,
    nombre_rol VARCHAR(50) NOT NULL UNIQUE,
    descripcion VARCHAR(255),
    estado BOOLEAN DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS usuarios (
    id_usuario INT AUTO_INCREMENT PRIMARY KEY,
    nombre_usuario VARCHAR(100),
    correo VARCHAR(150) UNIQUE,
    contrasena VARCHAR(255) NOT NULL,
    estado BOOLEAN DEFAULT TRUE,
    fecha_creacion DATETIME DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion DATETIME DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    id_rol INT NOT NULL,
    CONSTRAINT fk_usuario_rol
        FOREIGN KEY (id_rol) REFERENCES roles(id_rol)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS pacientes (
    id_paciente INT AUTO_INCREMENT PRIMARY KEY,
    id_usuario INT UNIQUE NULL,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    documento VARCHAR(30) NOT NULL UNIQUE,
    telefono VARCHAR(30),
    correo VARCHAR(150),
    fecha_nacimiento DATE,
    direccion VARCHAR(255),
    sexo VARCHAR(30),
    fecha_registro DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_paciente_usuario
        FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS odontologos (
    id_odontologo INT AUTO_INCREMENT PRIMARY KEY,
    id_usuario INT UNIQUE NULL,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    especialidad VARCHAR(100),
    colegiatura VARCHAR(50) UNIQUE,
    telefono VARCHAR(30),
    correo VARCHAR(150),
    estado BOOLEAN DEFAULT TRUE,
    CONSTRAINT fk_odontologo_usuario
        FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS personal_administrativo (
    id_personal INT AUTO_INCREMENT PRIMARY KEY,
    id_usuario INT UNIQUE NULL,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    area VARCHAR(100) DEFAULT 'RECEPCION',
    telefono VARCHAR(30),
    estado BOOLEAN DEFAULT TRUE,
    CONSTRAINT fk_personal_usuario
        FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- PERSONAL DEL AREA DE MARKETING
CREATE TABLE IF NOT EXISTS marketing (
    id_marketing INT AUTO_INCREMENT PRIMARY KEY,
    id_usuario INT UNIQUE NULL,
    nombres VARCHAR(100) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    canal VARCHAR(100),
    estado BOOLEAN DEFAULT TRUE,
    CONSTRAINT fk_marketing_usuario
        FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- CAMPAÑAS DE MARKETING
-- Tabla independiente para las campañas publicitarias
-- ============================================================
CREATE TABLE IF NOT EXISTS campanas_marketing (
    id_campana INT AUTO_INCREMENT PRIMARY KEY,
    nombre_campana VARCHAR(150) NOT NULL,
    descripcion TEXT,
    fecha_inicio DATE,
    fecha_fin DATE,
    estado BOOLEAN DEFAULT TRUE,
    fecha_creacion DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS servicios (
    id_servicio INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL UNIQUE,
    descripcion VARCHAR(255),
    precio DECIMAL(10,2) NOT NULL,
    estado BOOLEAN DEFAULT TRUE,
    CONSTRAINT chk_servicios_precio CHECK (precio >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS horarios (
    id_horario INT AUTO_INCREMENT PRIMARY KEY,
    id_odontologo INT NOT NULL,
    fecha DATE NOT NULL,
    hora_inicio TIME NOT NULL,
    hora_fin TIME NOT NULL,
    estado ENUM('DISPONIBLE','OCUPADO','BLOQUEADO')
        DEFAULT 'DISPONIBLE',
    UNIQUE KEY uq_horario (
        id_odontologo, fecha, hora_inicio, hora_fin
    ),
    CONSTRAINT fk_horario_odontologo
        FOREIGN KEY (id_odontologo)
        REFERENCES odontologos(id_odontologo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS citas (
    id_cita INT AUTO_INCREMENT PRIMARY KEY,
    id_paciente INT NOT NULL,
    id_odontologo INT NOT NULL,
    id_personal INT NULL,
    id_servicio INT NOT NULL,
    id_horario INT UNIQUE NULL,
    fecha DATE NOT NULL,
    hora TIME NOT NULL,
    estado ENUM(
        'PROGRAMADA','ATENDIDA','CANCELADA','REPROGRAMADA'
    ) DEFAULT 'PROGRAMADA',
    motivo VARCHAR(255),
    observaciones TEXT,
    fecha_creacion DATETIME DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion DATETIME DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cita_paciente
        FOREIGN KEY (id_paciente) REFERENCES pacientes(id_paciente),
    CONSTRAINT fk_cita_odontologo
        FOREIGN KEY (id_odontologo) REFERENCES odontologos(id_odontologo),
    CONSTRAINT fk_cita_personal
        FOREIGN KEY (id_personal)
        REFERENCES personal_administrativo(id_personal),
    CONSTRAINT fk_cita_servicio
        FOREIGN KEY (id_servicio) REFERENCES servicios(id_servicio),
    CONSTRAINT fk_cita_horario
        FOREIGN KEY (id_horario) REFERENCES horarios(id_horario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS historias_clinicas (
    id_historia INT AUTO_INCREMENT PRIMARY KEY,
    id_paciente INT NOT NULL UNIQUE,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    fecha_creacion DATE DEFAULT (CURRENT_DATE),
    antecedentes TEXT,
    alergias TEXT,
    observaciones TEXT,
    CONSTRAINT fk_historia_paciente
        FOREIGN KEY (id_paciente) REFERENCES pacientes(id_paciente)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS evaluaciones_clinicas (
    id_evaluacion INT AUTO_INCREMENT PRIMARY KEY,
    id_historia INT NOT NULL,
    id_odontologo INT NOT NULL,
    fecha DATE NOT NULL,
    diagnostico TEXT NOT NULL,
    observaciones TEXT,
    recomendaciones TEXT,
    CONSTRAINT fk_evaluacion_historia
        FOREIGN KEY (id_historia) REFERENCES historias_clinicas(id_historia),
    CONSTRAINT fk_evaluacion_odontologo
        FOREIGN KEY (id_odontologo) REFERENCES odontologos(id_odontologo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tratamientos (
    id_tratamiento INT AUTO_INCREMENT PRIMARY KEY,
    id_historia INT NOT NULL,
    id_odontologo INT NOT NULL,
    id_servicio INT NOT NULL,
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE NULL,
    diagnostico TEXT,
    descripcion TEXT,
    estado ENUM(
        'PENDIENTE','EN_PROCESO','FINALIZADO','CANCELADO'
    ) DEFAULT 'PENDIENTE',
    CONSTRAINT chk_tratamiento_fechas
        CHECK (fecha_fin IS NULL OR fecha_fin >= fecha_inicio),
    CONSTRAINT fk_tratamiento_historia
        FOREIGN KEY (id_historia) REFERENCES historias_clinicas(id_historia),
    CONSTRAINT fk_tratamiento_odontologo
        FOREIGN KEY (id_odontologo) REFERENCES odontologos(id_odontologo),
    CONSTRAINT fk_tratamiento_servicio
        FOREIGN KEY (id_servicio) REFERENCES servicios(id_servicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS pagos (
    id_pago INT AUTO_INCREMENT PRIMARY KEY,
    id_paciente INT NOT NULL,
    id_cita INT NULL,
    id_servicio INT NOT NULL,
    monto DECIMAL(10,2) NOT NULL,
    metodo_pago ENUM(
        'EFECTIVO','TARJETA','YAPE','PLIN','TRANSFERENCIA'
    ) NOT NULL,
    fecha_pago DATETIME DEFAULT CURRENT_TIMESTAMP,
    estado ENUM('PENDIENTE','PAGADO','ANULADO') DEFAULT 'PENDIENTE',
    referencia VARCHAR(100),
    observaciones TEXT,
    CONSTRAINT chk_pago_monto CHECK (monto > 0),
    CONSTRAINT fk_pago_paciente
        FOREIGN KEY (id_paciente) REFERENCES pacientes(id_paciente),
    CONSTRAINT fk_pago_cita
        FOREIGN KEY (id_cita) REFERENCES citas(id_cita),
    CONSTRAINT fk_pago_servicio
        FOREIGN KEY (id_servicio) REFERENCES servicios(id_servicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reprogramaciones (
    id_reprogramacion INT AUTO_INCREMENT PRIMARY KEY,
    id_cita INT NOT NULL,
    fecha_anterior DATE NOT NULL,
    hora_anterior TIME NOT NULL,
    fecha_nueva DATE NOT NULL,
    hora_nueva TIME NOT NULL,
    motivo VARCHAR(255),
    fecha_reprogramacion DATETIME DEFAULT CURRENT_TIMESTAMP,
    id_usuario INT NULL,
    CONSTRAINT fk_reprogramacion_cita
        FOREIGN KEY (id_cita) REFERENCES citas(id_cita),
    CONSTRAINT fk_reprogramacion_usuario
        FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auditoria (
    id_auditoria BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_usuario INT NULL,
    accion VARCHAR(100) NOT NULL,
    tabla_afectada VARCHAR(100),
    id_registro VARCHAR(50),
    descripcion TEXT,
    fecha DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_auditoria_usuario
        FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
        ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================
-- DATOS INICIALES
-- ============================================================
INSERT IGNORE INTO roles (nombre_rol, descripcion) VALUES
('ADMINISTRADOR', 'Control total del sistema'),
('PACIENTE', 'Acceso del paciente'),
('ODONTOLOGO', 'Gestion clinica'),
('RECEPCION', 'Gestion de recepcion'),
('MARKETING', 'Gestion de marketing');

INSERT IGNORE INTO servicios (nombre, descripcion, precio) VALUES
('Consulta odontológica', 'Consulta general', 50.00),
('Limpieza dental', 'Limpieza dental', 80.00),
('Endodoncia', 'Tratamiento de conductos', 350.00),
('Cirugía / Extracción dental', 'Extracción dental', 120.00),
('Blanqueamiento dental', 'Blanqueamiento', 250.00),
('Ortodoncia', 'Tratamiento de ortodoncia', 300.00);

-- ============================================================
-- INDICES
-- ============================================================
CREATE INDEX idx_usuarios_rol_estado ON usuarios (id_rol, estado);
CREATE INDEX idx_pacientes_nombres ON pacientes (apellidos, nombres);
CREATE INDEX idx_citas_fecha_estado ON citas (fecha, estado);
CREATE INDEX idx_horarios_fecha_estado ON horarios (fecha, estado);
CREATE INDEX idx_pagos_fecha_estado ON pagos (fecha_pago, estado);
CREATE INDEX idx_auditoria_fecha ON auditoria (fecha);

CREATE DATABASE IF NOT EXISTS odontologia_odam
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE odontologia_odam;

CREATE TABLE IF NOT EXISTS estado_ticket (
  id_estado INT AUTO_INCREMENT PRIMARY KEY,
  nombre_estado VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS prioridad (
  id_prioridad INT AUTO_INCREMENT PRIMARY KEY,
  nombre_prioridad VARCHAR(50) NOT NULL UNIQUE,
  tiempo_sla_minutos INT NOT NULL
);

CREATE TABLE IF NOT EXISTS asignado_a (
  id_asignado_a INT AUTO_INCREMENT PRIMARY KEY,
  nombre_responsable VARCHAR(100) NOT NULL,
  nivel_soporte VARCHAR(80) NOT NULL
);

CREATE TABLE IF NOT EXISTS ticket (
  id_ticket INT AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(20) NOT NULL UNIQUE,
  titulo VARCHAR(150) NOT NULL,
  modulo_afectado VARCHAR(100) NOT NULL,
  descripcion TEXT NOT NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  id_estado INT NOT NULL,
  id_prioridad INT NOT NULL,
  id_usuario_reporta INT NULL,
  id_asignado_a INT NULL,
  CONSTRAINT fk_ticket_estado FOREIGN KEY (id_estado) REFERENCES estado_ticket(id_estado),
  CONSTRAINT fk_ticket_prioridad FOREIGN KEY (id_prioridad) REFERENCES prioridad(id_prioridad),
  CONSTRAINT fk_ticket_asignado FOREIGN KEY (id_asignado_a) REFERENCES asignado_a(id_asignado_a)
);

-- Referencias a los tickets creados en Jira y GitHub. Para bases existentes,
-- ejecutar este CREATE TABLE también como migración antes de desplegar el backend.
CREATE TABLE IF NOT EXISTS ticket_integracion (
  id_ticket INT PRIMARY KEY,
  jira_key VARCHAR(40) NOT NULL UNIQUE,
  jira_url VARCHAR(500) NOT NULL,
  github_url VARCHAR(500) NOT NULL,
  CONSTRAINT fk_ticket_integracion_ticket FOREIGN KEY (id_ticket)
    REFERENCES ticket(id_ticket) ON DELETE CASCADE
);

INSERT IGNORE INTO estado_ticket (id_estado, nombre_estado) VALUES
  (1, 'Abierto'), (2, 'En Progreso'), (3, 'Resuelto'), (4, 'Cerrado');

INSERT IGNORE INTO prioridad (id_prioridad, nombre_prioridad, tiempo_sla_minutos) VALUES
  (1, 'P1 - Crítico', 15), (2, 'P2 - Alto', 60), (3, 'P3 - Normal', 240), (4, 'P4 - Bajo', 1440);

INSERT IGNORE INTO asignado_a (id_asignado_a, nombre_responsable, nivel_soporte) VALUES
  (1, 'Mesa de Ayuda ODAM', 'Nivel 1 - Help Desk'),
  (2, 'Equipo de Desarrollo ODAM', 'Nivel 2 - Desarrollo'),
  (3, 'Administración BD / Infraestructura', 'Nivel 3 - Infraestructura');
