DROP TABLE IF EXISTS person;
DROP TABLE IF EXISTS family_tree;

CREATE TABLE app_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NULL,
    google_sub    VARCHAR(64)  NULL,
    display_name  VARCHAR(120) NOT NULL,
    locale        VARCHAR(5)   NOT NULL DEFAULT 'fr',
    consent_at    DATETIME(6)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uq_user_email UNIQUE (email),
    CONSTRAINT uq_user_google UNIQUE (google_sub)
);

CREATE TABLE refresh_token (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_refresh_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

CREATE TABLE family_tree (
    id                  BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(255) NOT NULL,
    share_mode          VARCHAR(16)  NOT NULL DEFAULT 'NONE',
    share_token         VARCHAR(64)  NULL,
    share_password_hash VARCHAR(100) NULL,
    created_at          DATETIME(6)  NOT NULL,
    CONSTRAINT uq_tree_share_token UNIQUE (share_token)
);

CREATE TABLE tree_member (
    id      BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id BIGINT      NOT NULL,
    user_id BIGINT      NOT NULL,
    role    VARCHAR(16) NOT NULL,
    CONSTRAINT uq_tree_member UNIQUE (tree_id, user_id),
    CONSTRAINT fk_member_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE,
    CONSTRAINT fk_member_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

CREATE TABLE tree_invitation (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id    BIGINT       NOT NULL,
    email      VARCHAR(255) NOT NULL,
    role       VARCHAR(16)  NOT NULL,
    token      VARCHAR(64)  NOT NULL,
    expires_at DATETIME(6)  NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT uq_invitation_token UNIQUE (token),
    CONSTRAINT fk_invitation_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE
);

CREATE TABLE person (
    id                 BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id            BIGINT       NOT NULL,
    first_name         VARCHAR(120) NOT NULL,
    middle_names       VARCHAR(255) NULL,
    last_name          VARCHAR(120) NOT NULL,
    birth_name         VARCHAR(120) NULL,
    nickname           VARCHAR(120) NULL,
    sex                VARCHAR(8)   NOT NULL,
    birth_year         INT          NULL,
    birth_month        INT          NULL,
    birth_day          INT          NULL,
    birth_approx       BOOLEAN      NOT NULL DEFAULT FALSE,
    birth_place        VARCHAR(255) NULL,
    death_year         INT          NULL,
    death_month        INT          NULL,
    death_day          INT          NULL,
    death_approx       BOOLEAN      NOT NULL DEFAULT FALSE,
    death_place        VARCHAR(255) NULL,
    deceased           BOOLEAN      NOT NULL DEFAULT FALSE,
    birth_kind         VARCHAR(16)  NOT NULL DEFAULT 'LIVE',
    twin_group         VARCHAR(40)  NULL,
    occupation         VARCHAR(255) NULL,
    biography          TEXT         NULL,
    source             VARCHAR(500) NULL,
    source_reliability VARCHAR(16)  NULL,
    photo_file         VARCHAR(80)  NULL,
    deleted_at         DATETIME(6)  NULL,
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6)  NOT NULL,
    CONSTRAINT fk_person_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE
);
CREATE INDEX idx_person_tree ON person (tree_id, deleted_at);
CREATE INDEX idx_person_name ON person (tree_id, last_name, first_name);

CREATE TABLE parent_child (
    id        BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id   BIGINT      NOT NULL,
    parent_id BIGINT      NOT NULL,
    child_id  BIGINT      NOT NULL,
    link_type VARCHAR(16) NOT NULL DEFAULT 'BIOLOGICAL',
    CONSTRAINT uq_parent_child UNIQUE (parent_id, child_id),
    CONSTRAINT fk_pc_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE,
    CONSTRAINT fk_pc_parent FOREIGN KEY (parent_id) REFERENCES person (id) ON DELETE CASCADE,
    CONSTRAINT fk_pc_child FOREIGN KEY (child_id) REFERENCES person (id) ON DELETE CASCADE
);
CREATE INDEX idx_pc_child ON parent_child (child_id);

CREATE TABLE couple (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id      BIGINT       NOT NULL,
    person1_id   BIGINT       NOT NULL,
    person2_id   BIGINT       NOT NULL,
    couple_type  VARCHAR(16)  NOT NULL DEFAULT 'MARRIAGE',
    start_year   INT          NULL,
    start_month  INT          NULL,
    start_day    INT          NULL,
    start_approx BOOLEAN      NOT NULL DEFAULT FALSE,
    start_place  VARCHAR(255) NULL,
    end_year     INT          NULL,
    end_month    INT          NULL,
    end_day      INT          NULL,
    end_approx   BOOLEAN      NOT NULL DEFAULT FALSE,
    end_reason   VARCHAR(16)  NULL,
    CONSTRAINT fk_couple_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE,
    CONSTRAINT fk_couple_p1 FOREIGN KEY (person1_id) REFERENCES person (id) ON DELETE CASCADE,
    CONSTRAINT fk_couple_p2 FOREIGN KEY (person2_id) REFERENCES person (id) ON DELETE CASCADE
);

CREATE TABLE person_relation (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id       BIGINT       NOT NULL,
    person_id     BIGINT       NOT NULL,
    related_id    BIGINT       NOT NULL,
    relation_type VARCHAR(16)  NOT NULL,
    note          VARCHAR(255) NULL,
    CONSTRAINT fk_rel_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE,
    CONSTRAINT fk_rel_person FOREIGN KEY (person_id) REFERENCES person (id) ON DELETE CASCADE,
    CONSTRAINT fk_rel_related FOREIGN KEY (related_id) REFERENCES person (id) ON DELETE CASCADE
);

CREATE TABLE person_comment (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id    BIGINT      NOT NULL,
    person_id  BIGINT      NOT NULL,
    author_id  BIGINT      NULL,
    content    TEXT        NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_comment_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_person FOREIGN KEY (person_id) REFERENCES person (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_author FOREIGN KEY (author_id) REFERENCES app_user (id) ON DELETE SET NULL
);

CREATE TABLE history_entry (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tree_id     BIGINT       NOT NULL,
    user_id     BIGINT       NULL,
    entity_type VARCHAR(24)  NOT NULL,
    entity_id   BIGINT       NULL,
    action      VARCHAR(24)  NOT NULL,
    label       VARCHAR(255) NULL,
    snapshot    TEXT         NULL,
    created_at  DATETIME(6)  NOT NULL,
    CONSTRAINT fk_history_tree FOREIGN KEY (tree_id) REFERENCES family_tree (id) ON DELETE CASCADE
);
CREATE INDEX idx_history_tree ON history_entry (tree_id, created_at);
