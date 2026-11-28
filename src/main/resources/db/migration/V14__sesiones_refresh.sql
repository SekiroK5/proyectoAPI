-- =====================================================================
-- V14: Tokens de renovacion (refresh) rotatorios
-- =====================================================================
-- El token de acceso dura 5 minutos. Para seguir conectado sin volver a escribir la contrasena se usa un
-- token de renovacion de un solo uso: cada renovacion lo marca como usado y entrega otro de la misma
-- "familia" (sesion). Si alguien presenta uno ya usado (posible robo), se revoca toda la familia.
-- Solo se guarda el hash SHA-256 del token, nunca el token.
CREATE TABLE IF NOT EXISTS sesiones_refresh (
    id              BIGSERIAL      PRIMARY KEY,
    familia         VARCHAR(36)    NOT NULL,
    cliente_id      INTEGER        NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    token_hash      VARCHAR(64)    NOT NULL UNIQUE,
    usado           BOOLEAN        NOT NULL DEFAULT FALSE,
    revocado        BOOLEAN        NOT NULL DEFAULT FALSE,
    expira          TIMESTAMP      NOT NULL,
    fecha_creacion  TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sesiones_refresh_familia ON sesiones_refresh (familia);
CREATE INDEX IF NOT EXISTS idx_sesiones_refresh_expira ON sesiones_refresh (expira);

COMMENT ON TABLE sesiones_refresh IS 'Tokens de renovacion de sesion (hash), de un solo uso y rotatorios';
