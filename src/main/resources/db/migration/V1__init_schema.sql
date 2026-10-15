CREATE TABLE IF NOT EXISTS categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    type VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    icon VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS places (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    category_id BIGINT NOT NULL,
    address VARCHAR(1000) NOT NULL,
    city VARCHAR(255),
    state VARCHAR(255),
    country VARCHAR(255),
    postal_code VARCHAR(255),
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    phone VARCHAR(255),
    email VARCHAR(255),
    website VARCHAR(255),
    description VARCHAR(2000),
    rating DOUBLE PRECISION,
    review_count INTEGER,
    open_now BOOLEAN,
    opening_hours VARCHAR(255),
    extra_details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_places_category FOREIGN KEY (category_id) REFERENCES categories(id)
);
