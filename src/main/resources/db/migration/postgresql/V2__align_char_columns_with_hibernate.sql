-- Align PostgreSQL fixed-width character columns with Hibernate String mappings.
-- Preserve the existing reference and asset data while converting CHAR to VARCHAR.

ALTER TABLE analytic_ref_detail
    DROP CONSTRAINT analytic_ref_detail_analytic_code_fkey;
ALTER TABLE immobilisations
    DROP CONSTRAINT immobilisations_analytic_code_fkey;
ALTER TABLE immobilisations
    DROP CONSTRAINT immobilisations_nature_code_fkey;

ALTER TABLE analytic_ref
    ALTER COLUMN analytic_code TYPE VARCHAR(2)
    USING RTRIM(analytic_code)::VARCHAR(2);

ALTER TABLE nature_ref
    ALTER COLUMN nature_code TYPE VARCHAR(2)
    USING RTRIM(nature_code)::VARCHAR(2);

ALTER TABLE analytic_ref_detail
    ALTER COLUMN analytic_code TYPE VARCHAR(2)
    USING RTRIM(analytic_code)::VARCHAR(2);

ALTER TABLE immobilisations
    ALTER COLUMN analytic_code TYPE VARCHAR(2)
    USING RTRIM(analytic_code)::VARCHAR(2),
    ALTER COLUMN nature_code TYPE VARCHAR(2)
    USING RTRIM(nature_code)::VARCHAR(2),
    ALTER COLUMN sequence_code TYPE VARCHAR(3)
    USING RTRIM(sequence_code)::VARCHAR(3);

ALTER TABLE amortissements
    ALTER COLUMN periode TYPE VARCHAR(7)
    USING RTRIM(periode)::VARCHAR(7);

ALTER TABLE analytic_ref_detail
    ADD CONSTRAINT analytic_ref_detail_analytic_code_fkey
    FOREIGN KEY (analytic_code) REFERENCES analytic_ref(analytic_code);

ALTER TABLE immobilisations
    ADD CONSTRAINT immobilisations_analytic_code_fkey
    FOREIGN KEY (analytic_code) REFERENCES analytic_ref(analytic_code);

ALTER TABLE immobilisations
    ADD CONSTRAINT immobilisations_nature_code_fkey
    FOREIGN KEY (nature_code) REFERENCES nature_ref(nature_code);
