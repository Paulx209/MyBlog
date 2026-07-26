CREATE TABLE chat_conversations (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    conversation_code VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL,
    related_post_id BIGINT,
    last_message_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_chat_conversations_code UNIQUE (conversation_code),
    CONSTRAINT fk_chat_conversations_post FOREIGN KEY (related_post_id) REFERENCES posts (id) ON DELETE SET NULL
);

CREATE TABLE chat_messages (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    conversation_id BIGINT NOT NULL,
    sender VARCHAR(24) NOT NULL,
    delivery_mode VARCHAR(24) NOT NULL,
    content TEXT NOT NULL,
    ip_address VARCHAR(64),
    read_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_chat_messages_conversation FOREIGN KEY (conversation_id) REFERENCES chat_conversations (id) ON DELETE CASCADE
);

CREATE INDEX idx_chat_conversations_last_message ON chat_conversations (last_message_at);
CREATE INDEX idx_chat_messages_conversation_created ON chat_messages (conversation_id, created_at);
CREATE INDEX idx_chat_messages_unread ON chat_messages (conversation_id, sender, read_at);
CREATE INDEX idx_chat_messages_ip_created ON chat_messages (ip_address, created_at);
