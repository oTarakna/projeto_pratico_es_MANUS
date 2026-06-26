-- ============================================================
-- SeuPix - Auth Service - Migração V1
-- Criação das tabelas de usuários e auditoria
-- ============================================================

-- Tabela de usuários (US32, US33, US19, US27)
CREATE TABLE IF NOT EXISTS users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    cpf             VARCHAR(11) NOT NULL UNIQUE,
    email           VARCHAR(255) NOT NULL UNIQUE,
    phone           VARCHAR(20) NOT NULL UNIQUE,
    full_name       VARCHAR(150) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    role            VARCHAR(30) NOT NULL CHECK (role IN ('ELDERLY', 'TUTOR', 'SUPPORT_SPECIALIST', 'ADMIN')),

    -- US02: Biometria
    biometric_enabled           BOOLEAN NOT NULL DEFAULT FALSE,

    -- US01: Saldo oculto por padrão
    hide_balance_by_default     BOOLEAN NOT NULL DEFAULT TRUE,

    -- Controle de acesso
    active                      BOOLEAN NOT NULL DEFAULT TRUE,
    locked                      BOOLEAN NOT NULL DEFAULT FALSE,
    locked_until                TIMESTAMP,
    failed_login_attempts       INTEGER NOT NULL DEFAULT 0,

    -- LGPD (RN4 US32)
    lgpd_consent                BOOLEAN NOT NULL DEFAULT FALSE,
    lgpd_consent_date           TIMESTAMP,

    -- Keycloak
    keycloak_id                 VARCHAR(255),

    created_at                  TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Índices para performance de autenticação
CREATE INDEX IF NOT EXISTS idx_users_cpf ON users(cpf);
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_users_phone ON users(phone);
CREATE INDEX IF NOT EXISTS idx_users_role ON users(role);
CREATE INDEX IF NOT EXISTS idx_users_active ON users(active);

-- Tabela de logs de auditoria (US09, US33 RN8, US31 RN2)
CREATE TABLE IF NOT EXISTS audit_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL,
    action      VARCHAR(100) NOT NULL,
    details     TEXT,
    ip_address  VARCHAR(45),
    user_agent  VARCHAR(500),
    result      VARCHAR(20) NOT NULL CHECK (result IN ('SUCCESS', 'FAILURE', 'BLOCKED')),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Índices para consultas de auditoria
CREATE INDEX IF NOT EXISTS idx_audit_user_id ON audit_logs(user_id);
CREATE INDEX IF NOT EXISTS idx_audit_created_at ON audit_logs(created_at);
CREATE INDEX IF NOT EXISTS idx_audit_action ON audit_logs(action);
CREATE INDEX IF NOT EXISTS idx_audit_result ON audit_logs(result);

-- Trigger para atualizar updated_at automaticamente
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER update_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Comentários nas colunas para documentação
COMMENT ON TABLE users IS 'Usuários do SeuPix: Idosos, Tutores e Especialistas de Suporte';
COMMENT ON COLUMN users.cpf IS 'CPF sem pontuação - identificador único (RN1 US32)';
COMMENT ON COLUMN users.hide_balance_by_default IS 'Saldo oculto por padrão (US01)';
COMMENT ON COLUMN users.biometric_enabled IS 'Autenticação biométrica habilitada (US02)';
COMMENT ON COLUMN users.lgpd_consent IS 'Consentimento LGPD aceito (RN4 US32)';
COMMENT ON TABLE audit_logs IS 'Logs de auditoria para rastreabilidade (US09, US33 RN8)';
