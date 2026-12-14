-- V5: product catalog for the Products page and the Solar Adviser's matching products.
-- Names are plain descriptions (no company names). Prices start empty: an admin adds them on the Admin page.

CREATE TABLE products (
    id            BIGSERIAL     PRIMARY KEY,
    category      VARCHAR(30)   NOT NULL,
    name          VARCHAR(120)  NOT NULL,
    description   VARCHAR(500),
    va            INTEGER,          -- inverters / UPS / solar PCU
    kw            NUMERIC(7, 2),    -- solar inverters
    system_volts  NUMERIC(6, 1),    -- battery bank voltage (12, 24, 48 V) or lithium pack voltage (12.8, 25.6, 51.2 V)
    battery_ah    INTEGER,
    battery_kwh   NUMERIC(7, 2),
    panel_watts   INTEGER,
    warranty      VARCHAR(60),
    price         INTEGER,          -- selling price in rupees; NULL = "Ask for price"
    active        BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT products_category_check CHECK (category IN ('HOME_UPS', 'TUBULAR_BATTERY', 'LITHIUM_BATTERY',
        'SOLAR_PANEL', 'ONGRID_INVERTER', 'HYBRID_INVERTER', 'OFFGRID_INVERTER')),
    CONSTRAINT products_price_check CHECK (price IS NULL OR price >= 0)
);

CREATE INDEX products_category_idx ON products (category);

-- Starting list: standard sizes that the Solar Adviser recommends. No prices yet.
INSERT INTO products (category, name, description, va, system_volts) VALUES
 ('HOME_UPS', 'Pure sine wave home UPS 600 VA', 'For lights, fans, Wi-Fi and a TV in a small home. Runs on one 12 V battery.', 600, 12),
 ('HOME_UPS', 'Pure sine wave home UPS 900 VA', 'For lights, fans, TV and Wi-Fi. Runs on one 12 V battery.', 900, 12),
 ('HOME_UPS', 'Pure sine wave home UPS 1100 VA', 'For lights, fans, TV, Wi-Fi and a computer. Runs on one 12 V battery.', 1100, 12),
 ('HOME_UPS', 'Pure sine wave home UPS 1500 VA', 'For a full home with a fridge. Runs on two 12 V batteries (24 V).', 1500, 24),
 ('HOME_UPS', 'Pure sine wave home UPS 2000 VA', 'For a larger home with a fridge and a small pump. Runs on two 12 V batteries (24 V).', 2000, 24),
 ('HOME_UPS', 'Pure sine wave home UPS 2500 VA', 'For a large home with a fridge and a pump. Runs on two 12 V batteries (24 V).', 2500, 24),
 ('HOME_UPS', 'Pure sine wave home UPS 3500 VA', 'For a large home with heavy appliances. Runs on four 12 V batteries (48 V).', 3500, 48),
 ('HOME_UPS', 'Pure sine wave home UPS 5000 VA', 'For a large home or a small office. Runs on four 12 V batteries (48 V).', 5000, 48);

INSERT INTO products (category, name, description, system_volts, battery_ah) VALUES
 ('TUBULAR_BATTERY', 'Tall tubular battery 100 Ah', 'Long-life 12 V tubular battery for inverters and solar.', 12, 100),
 ('TUBULAR_BATTERY', 'Tall tubular battery 120 Ah', 'Long-life 12 V tubular battery for inverters and solar.', 12, 120),
 ('TUBULAR_BATTERY', 'Tall tubular battery 150 Ah', 'Long-life 12 V tubular battery for inverters and solar. The most common size for homes.', 12, 150),
 ('TUBULAR_BATTERY', 'Tall tubular battery 180 Ah', 'Long-life 12 V tubular battery for longer backup.', 12, 180),
 ('TUBULAR_BATTERY', 'Tall tubular battery 200 Ah', 'Long-life 12 V tubular battery for the longest backup.', 12, 200);

INSERT INTO products (category, name, description, system_volts, battery_ah, battery_kwh) VALUES
 ('LITHIUM_BATTERY', 'Lithium (LiFePO4) battery 12.8 V 100 Ah', 'Light, no maintenance, charges fast and lasts many more cycles than lead-acid. For 12 V systems.', 12.8, 100, 1.28),
 ('LITHIUM_BATTERY', 'Lithium (LiFePO4) battery 25.6 V 100 Ah', 'Light, no maintenance, charges fast. For 24 V systems.', 25.6, 100, 2.56),
 ('LITHIUM_BATTERY', 'Lithium (LiFePO4) battery 51.2 V 100 Ah', 'Light, no maintenance, charges fast. For 48 V systems and hybrid solar.', 51.2, 100, 5.12);

INSERT INTO products (category, name, description, panel_watts) VALUES
 ('SOLAR_PANEL', 'Mono PERC solar panel 440 W', 'High-efficiency panel for smaller roofs.', 440),
 ('SOLAR_PANEL', 'Mono PERC solar panel 550 W', 'High-efficiency panel. The standard size for home rooftop systems.', 550);

INSERT INTO products (category, name, description, kw) VALUES
 ('ONGRID_INVERTER', 'On-grid solar inverter 1 kW', 'Connects rooftop solar to the KSEB grid (net metering). Single phase.', 1),
 ('ONGRID_INVERTER', 'On-grid solar inverter 2 kW', 'Connects rooftop solar to the KSEB grid (net metering). Single phase.', 2),
 ('ONGRID_INVERTER', 'On-grid solar inverter 3 kW', 'Connects rooftop solar to the KSEB grid (net metering). Single phase.', 3),
 ('ONGRID_INVERTER', 'On-grid solar inverter 5 kW', 'Connects rooftop solar to the KSEB grid (net metering). Single phase.', 5),
 ('ONGRID_INVERTER', 'On-grid solar inverter 10 kW', 'Connects rooftop solar to the KSEB grid (net metering). Three phase.', 10);

INSERT INTO products (category, name, description, kw, system_volts) VALUES
 ('HYBRID_INVERTER', 'Hybrid solar inverter 1 kW (24 V)', 'Solar, battery and grid in one: lower bills and backup in power cuts.', 1, 24),
 ('HYBRID_INVERTER', 'Hybrid solar inverter 2 kW (24 V)', 'Solar, battery and grid in one: lower bills and backup in power cuts.', 2, 24),
 ('HYBRID_INVERTER', 'Hybrid solar inverter 3 kW (48 V)', 'Solar, battery and grid in one: lower bills and backup in power cuts.', 3, 48),
 ('HYBRID_INVERTER', 'Hybrid solar inverter 5 kW (48 V)', 'Solar, battery and grid in one: lower bills and backup in power cuts.', 5, 48);

INSERT INTO products (category, name, description, va, system_volts) VALUES
 ('OFFGRID_INVERTER', 'Solar PCU (off-grid) 1000 VA, MPPT', 'Solar inverter with battery charger for homes with little or no grid power.', 1000, 12),
 ('OFFGRID_INVERTER', 'Solar PCU (off-grid) 2000 VA, MPPT', 'Solar inverter with battery charger for homes with little or no grid power.', 2000, 24),
 ('OFFGRID_INVERTER', 'Solar PCU (off-grid) 3000 VA, MPPT', 'Solar inverter with battery charger for homes with little or no grid power.', 3000, 48),
 ('OFFGRID_INVERTER', 'Solar PCU (off-grid) 5000 VA, MPPT', 'Solar inverter with battery charger for larger off-grid homes.', 5000, 48);
