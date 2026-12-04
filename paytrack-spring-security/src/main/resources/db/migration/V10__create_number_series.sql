CREATE TABLE number_series (
    id BIGSERIAL PRIMARY KEY,

    organisation_id BIGINT NOT NULL,

    financial_year VARCHAR(10) NOT NULL,

    prefix VARCHAR(20) NOT NULL DEFAULT 'INV',

    current_value BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT fk_number_series_organisation
        FOREIGN KEY (organisation_id)
        REFERENCES organisations(id),

    CONSTRAINT uq_number_series
        UNIQUE (organisation_id, financial_year, prefix),

    CONSTRAINT chk_number_series_value
        CHECK (current_value >= 0)
);