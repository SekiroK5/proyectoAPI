-- Catalogo nacional de codigos postales de Correos de Mexico (SEPOMEX): cada fila es un asentamiento
-- (colonia, fraccionamiento, ejido...) con su municipio, estado y ciudad. Se llena una sola vez con el
-- archivo oficial (ver ImportadorSepomex); con el, al escribir el CP se llenan estado y municipio y la
-- persona solo elige su colonia.
CREATE TABLE IF NOT EXISTS codigos_postales_mx (
    id                 SERIAL        PRIMARY KEY,
    codigo_postal      VARCHAR(5)    NOT NULL,
    asentamiento       VARCHAR(150)  NOT NULL,
    tipo_asentamiento  VARCHAR(60),
    municipio          VARCHAR(150)  NOT NULL,
    estado             VARCHAR(100)  NOT NULL,
    ciudad             VARCHAR(150)
);

CREATE INDEX IF NOT EXISTS idx_codigos_postales_mx_cp ON codigos_postales_mx (codigo_postal);

COMMENT ON TABLE codigos_postales_mx IS 'Codigos postales de Mexico (SEPOMEX): asentamiento, municipio, estado y ciudad';
