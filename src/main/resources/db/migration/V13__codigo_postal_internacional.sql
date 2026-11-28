-- Domicilios de cualquier pais: el codigo postal deja de ser solo de 5 digitos (Mexico).
-- Se aceptan de 3 a 10 caracteres alfanumericos con espacios o guiones intermedios (p. ej. "SW1A 1AA", "K1A 0B1").
-- La regla de 5 digitos para Mexico se valida en la API segun el pais.
ALTER TABLE domicilios DROP CONSTRAINT IF EXISTS chk_domicilios_cp;

ALTER TABLE domicilios
    ALTER COLUMN codigo_postal TYPE VARCHAR(10);

ALTER TABLE domicilios
    ADD CONSTRAINT chk_domicilios_cp CHECK (codigo_postal ~ '^[A-Za-z0-9][A-Za-z0-9 -]{1,8}[A-Za-z0-9]$');
