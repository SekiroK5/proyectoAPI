-- Segundo nombre de 2 a 200 letras y apellidos de 3 a 62 (las reglas de formato se validan en la API).
ALTER TABLE clientes ALTER COLUMN segundo_nombre TYPE VARCHAR(200);
ALTER TABLE clientes ALTER COLUMN apellido_paterno TYPE VARCHAR(62);
ALTER TABLE clientes ALTER COLUMN apellido_materno TYPE VARCHAR(62);
