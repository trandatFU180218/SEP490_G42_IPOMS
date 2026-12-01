CREATE TABLE rx_order_service (
    rx_order_id BIGINT NOT NULL,
    additional_service_id BIGINT NOT NULL,
    unit_price DECIMAL(15, 0) NOT NULL,
    PRIMARY KEY (rx_order_id, additional_service_id),
    CONSTRAINT fk_rx_order_service_order
        FOREIGN KEY (rx_order_id) REFERENCES rx_order (id),
    CONSTRAINT fk_rx_order_service_catalog
        FOREIGN KEY (additional_service_id) REFERENCES additional_service (id),
    CONSTRAINT chk_rx_order_service_price CHECK (unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE additional_service
    DROP CHECK chk_additional_service_unit,
    ADD CONSTRAINT chk_additional_service_unit
        CHECK (price_unit IN ('PAIR', 'PIECE', 'ORDER'));
