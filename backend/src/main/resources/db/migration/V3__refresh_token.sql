-- Plan §8 : refresh token opaque, stocké uniquement sous forme de hash SHA-256, rotation à chaque usage.
-- family_id (ajout au schéma du plan) : tous les tokens issus d'un même login partagent la même famille,
-- ce qui permet de tout révoquer d'un coup si un token déjà consommé est rejoué (détection de vol).
CREATE TABLE refresh_token (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    family_id  UUID        NOT NULL,
    token_hash TEXT        NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_refresh_token_family ON refresh_token (family_id);
CREATE INDEX idx_refresh_token_user ON refresh_token (user_id);
