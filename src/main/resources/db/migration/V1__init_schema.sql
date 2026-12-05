CREATE TABLE bonds (
    id                      UUID PRIMARY KEY,
    bond_code               VARCHAR(64),
    face_value              NUMERIC(20, 6) NOT NULL CHECK (face_value > 0),
    coupon_rate             NUMERIC(18, 10) NOT NULL CHECK (coupon_rate >= 0),
    coupon_frequency        VARCHAR(20) NOT NULL,
    issue_date              DATE NOT NULL,
    maturity_date           DATE NOT NULL,
    settlement_date         DATE NOT NULL,
    currency                VARCHAR(3) NOT NULL,
    day_count_convention    VARCHAR(32) NOT NULL,
    redemption_value        NUMERIC(20, 6) NOT NULL CHECK (redemption_value > 0),
    first_coupon_date       DATE,
    penultimate_coupon_date DATE,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_bonds_dates CHECK (maturity_date > issue_date),
    CONSTRAINT chk_bonds_settlement CHECK (settlement_date >= issue_date AND settlement_date <= maturity_date)
);

CREATE INDEX idx_bonds_bond_code ON bonds (bond_code);
CREATE INDEX idx_bonds_currency ON bonds (currency);
CREATE INDEX idx_bonds_maturity_date ON bonds (maturity_date);

CREATE TABLE market_data_snapshots (
    id            UUID PRIMARY KEY,
    snapshot_name VARCHAR(100) NOT NULL,
    currency      VARCHAR(3) NOT NULL,
    as_of_date    DATE NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_mds_currency_asof ON market_data_snapshots (currency, as_of_date DESC);

CREATE TABLE market_data_curve_points (
    id          UUID PRIMARY KEY,
    snapshot_id UUID NOT NULL REFERENCES market_data_snapshots (id) ON DELETE CASCADE,
    tenor_years NUMERIC(12, 6) NOT NULL CHECK (tenor_years >= 0),
    rate        NUMERIC(18, 10) NOT NULL CHECK (rate > -0.99),
    CONSTRAINT uq_mds_point_tenor UNIQUE (snapshot_id, tenor_years)
);

CREATE INDEX idx_mdcp_snapshot_id ON market_data_curve_points (snapshot_id);

CREATE TABLE pricing_results (
    id                   UUID PRIMARY KEY,
    bond_id              UUID REFERENCES bonds (id) ON DELETE SET NULL,
    snapshot_id          UUID REFERENCES market_data_snapshots (id) ON DELETE SET NULL,
    settlement_date      DATE NOT NULL,
    yield_used           NUMERIC(18, 10),
    clean_price          NUMERIC(20, 6) NOT NULL,
    dirty_price          NUMERIC(20, 6) NOT NULL,
    accrued_interest     NUMERIC(20, 6) NOT NULL,
    price_per_100        NUMERIC(20, 6) NOT NULL,
    day_count_convention VARCHAR(32) NOT NULL,
    created_at           TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_pr_bond_created ON pricing_results (bond_id, created_at DESC);

CREATE TABLE pricing_audit_logs (
    id             UUID PRIMARY KEY,
    operation_type VARCHAR(32) NOT NULL,
    bond_id        UUID,
    status         VARCHAR(20) NOT NULL,
    error_code     VARCHAR(64),
    error_message  VARCHAR(1000),
    details        VARCHAR(1000),
    duration_ms    BIGINT NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_pal_created ON pricing_audit_logs (created_at DESC);
CREATE INDEX idx_pal_bond_id ON pricing_audit_logs (bond_id);
CREATE INDEX idx_pal_op_status ON pricing_audit_logs (operation_type, status);
