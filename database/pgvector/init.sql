-- =====================================================================
-- 链枢 · 向量库（PostgreSQL 16 + pgvector）
-- 只存"供应商侧"检索语料：档案、品类目录、资质文本
-- 业务主数据仍在 MySQL；本库只保存 ID 与检索元数据，可整库重建
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS vector;

-- 统一检索块表：一个供应商的档案 / 每条产品目录 / 每份资质文本
-- 各自按语义分块后写入；payload 用 JSONB 承载过滤条件，避免多表 JOIN
CREATE TABLE IF NOT EXISTS supplier_chunk (
    id           BIGSERIAL PRIMARY KEY,
    supplier_id  BIGINT       NOT NULL,
    source_type  VARCHAR(20)  NOT NULL,   -- PROFILE / PRODUCT / QUALIFICATION
    source_id    BIGINT       NOT NULL DEFAULT 0,  -- 对应 MySQL 表主键（PROFILE 为 supplier.id）
    chunk_index  INT          NOT NULL DEFAULT 0,
    chunk_text   TEXT         NOT NULL,
    meta         JSONB        NOT NULL DEFAULT '{}'::jsonb,
    -- meta 约定字段：
    --   category_code   品类编码（PRODUCT 必填）
    --   region          省市
    --   valid_until     资质到期日（QUALIFICATION）
    --   doc_id          supplier_document.id
    --   material_name / spec
    embedding    vector(1024) NOT NULL,   -- 与所选 Embedding 模型维度一致（bge-large-zh 为 1024）
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (supplier_id, source_type, source_id, chunk_index)
);

CREATE INDEX IF NOT EXISTS idx_chunk_supplier ON supplier_chunk (supplier_id);
CREATE INDEX IF NOT EXISTS idx_chunk_source   ON supplier_chunk (source_type, source_id);
CREATE INDEX IF NOT EXISTS idx_chunk_meta_gin ON supplier_chunk USING gin (meta);

-- HNSW 近似检索（cosine）
CREATE INDEX IF NOT EXISTS idx_chunk_embedding_hnsw
    ON supplier_chunk USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);