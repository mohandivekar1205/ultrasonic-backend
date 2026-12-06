-- ==========================================
-- Supabase / PostgreSQL schema (with relationships)
-- ==========================================

-- 1. USERS
CREATE TABLE IF NOT EXISTS public.users (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT now(),
    display_name VARCHAR(255),
    password_hash VARCHAR(255) NOT NULL,
    username VARCHAR(255) NOT NULL UNIQUE
);

-- 2. CONTACTS (user -> contact)
CREATE TABLE IF NOT EXISTS public.contacts (
    contact_id UUID NOT NULL,
    user_id UUID NOT NULL,
    added_at TIMESTAMP(6) DEFAULT now(),
    PRIMARY KEY (contact_id, user_id),
    CONSTRAINT fk_contacts_contact
        FOREIGN KEY (contact_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT fk_contacts_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT chk_contacts_not_self CHECK (contact_id <> user_id)
);
CREATE INDEX IF NOT EXISTS idx_contacts_user ON public.contacts(user_id);

-- 3. CONVERSATIONS (1:1 chat)
CREATE TABLE IF NOT EXISTS public.conversations (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT now(),
    user_a_id UUID NOT NULL,
    user_b_id UUID NOT NULL,
    CONSTRAINT uq_conversations_users UNIQUE (user_a_id, user_b_id),
    CONSTRAINT fk_conv_user_a
        FOREIGN KEY (user_a_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT fk_conv_user_b
        FOREIGN KEY (user_b_id) REFERENCES public.users(id) ON DELETE CASCADE,
    -- always store the smaller UUID in user_a_id, so (A,B) and (B,A) can't both exist
    CONSTRAINT chk_conv_order CHECK (user_a_id < user_b_id)
);
CREATE INDEX IF NOT EXISTS idx_conv_user_b ON public.conversations(user_b_id);

-- 4. GROUPS
CREATE TABLE IF NOT EXISTS public.groups (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT now(),
    created_by UUID,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    CONSTRAINT fk_groups_creator
        FOREIGN KEY (created_by) REFERENCES public.users(id) ON DELETE SET NULL
);

-- 5. GROUP MEMBERS
CREATE TABLE IF NOT EXISTS public.group_members (
    group_id UUID NOT NULL,
    user_id UUID NOT NULL,
    joined_at TIMESTAMP(6) DEFAULT now(),
    last_read_at TIMESTAMP(6),
    PRIMARY KEY (group_id, user_id),
    CONSTRAINT fk_gm_group
        FOREIGN KEY (group_id) REFERENCES public.groups(id) ON DELETE CASCADE,
    CONSTRAINT fk_gm_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_gm_user ON public.group_members(user_id);

-- 6. CHANNELS (one-way broadcast)
CREATE TABLE IF NOT EXISTS public.channels (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT now(),
    created_by UUID,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    CONSTRAINT fk_channels_creator
        FOREIGN KEY (created_by) REFERENCES public.users(id) ON DELETE SET NULL
);

-- 7. CHANNEL SUBSCRIBERS
CREATE TABLE IF NOT EXISTS public.channel_subscribers (
    channel_id UUID NOT NULL,
    user_id UUID NOT NULL,
    subscribed_at TIMESTAMP(6) DEFAULT now(),
    last_read_at TIMESTAMP(6),
    PRIMARY KEY (channel_id, user_id),
    CONSTRAINT fk_cs_channel
        FOREIGN KEY (channel_id) REFERENCES public.channels(id) ON DELETE CASCADE,
    CONSTRAINT fk_cs_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_cs_user ON public.channel_subscribers(user_id);

-- 8. BROADCASTS (WhatsApp-style broadcast list)
CREATE TABLE IF NOT EXISTS public.broadcasts (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) DEFAULT now(),
    created_by UUID,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    CONSTRAINT fk_broadcasts_creator
        FOREIGN KEY (created_by) REFERENCES public.users(id) ON DELETE SET NULL
);

-- 9. BROADCAST MEMBERS
CREATE TABLE IF NOT EXISTS public.broadcast_members (
    broadcast_id UUID NOT NULL,
    user_id UUID NOT NULL,
    added_at TIMESTAMP(6) DEFAULT now(),
    PRIMARY KEY (broadcast_id, user_id),
    CONSTRAINT fk_bm_broadcast
        FOREIGN KEY (broadcast_id) REFERENCES public.broadcasts(id) ON DELETE CASCADE,
    CONSTRAINT fk_bm_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_bm_user ON public.broadcast_members(user_id);

-- 10. CHAT REQUESTS (1:1 messaging permission)
CREATE TABLE IF NOT EXISTS public.chat_requests (
    id UUID PRIMARY KEY,
    sender_id UUID NOT NULL,
    receiver_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) DEFAULT now(),
    updated_at TIMESTAMP(6) DEFAULT now(),
    CONSTRAINT fk_cr_sender FOREIGN KEY (sender_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cr_receiver FOREIGN KEY (receiver_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT chk_cr_not_self CHECK (sender_id <> receiver_id),
    CONSTRAINT uq_cr_pair UNIQUE (sender_id, receiver_id)
);
CREATE INDEX IF NOT EXISTS idx_cr_receiver_status ON public.chat_requests(receiver_id, status);
CREATE INDEX IF NOT EXISTS idx_cr_sender_status   ON public.chat_requests(sender_id, status);

-- 10b. BLOCKED USERS
CREATE TABLE IF NOT EXISTS public.blocked_users (
    id UUID PRIMARY KEY,
    blocker_id UUID NOT NULL,
    blocked_id UUID NOT NULL,
    created_at TIMESTAMP(6) DEFAULT now(),
    CONSTRAINT fk_bu_blocker FOREIGN KEY (blocker_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT fk_bu_blocked FOREIGN KEY (blocked_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT chk_bu_not_self CHECK (blocker_id <> blocked_id),
    CONSTRAINT uq_bu_pair UNIQUE (blocker_id, blocked_id)
);
CREATE INDEX IF NOT EXISTS idx_bu_blocker ON public.blocked_users(blocker_id);
CREATE INDEX IF NOT EXISTS idx_bu_blocked ON public.blocked_users(blocked_id);

-- 11. MESSAGES
CREATE TABLE IF NOT EXISTS public.messages (
    id UUID PRIMARY KEY,
    content VARCHAR NOT NULL,
    conversation_id UUID,
    created_at TIMESTAMP(6) DEFAULT now(),
    delivery_status VARCHAR(20),
    group_id UUID,
    channel_id UUID,
    broadcast_id UUID,
    media_checksum VARCHAR(64),
    media_file_name VARCHAR(255),
    media_mime_type VARCHAR(100),
    media_size_bytes BIGINT,
    sender_id UUID NOT NULL,
    type VARCHAR(20) NOT NULL,
    CONSTRAINT fk_msg_conversation
        FOREIGN KEY (conversation_id) REFERENCES public.conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_group
        FOREIGN KEY (group_id) REFERENCES public.groups(id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_channel
        FOREIGN KEY (channel_id) REFERENCES public.channels(id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_broadcast
        FOREIGN KEY (broadcast_id) REFERENCES public.broadcasts(id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_sender
        FOREIGN KEY (sender_id) REFERENCES public.users(id),
    -- a message belongs to exactly one target: a conversation, a group, a channel, OR a broadcast
    CONSTRAINT chk_msg_target CHECK (
        (conversation_id IS NOT NULL AND group_id IS NULL AND channel_id IS NULL AND broadcast_id IS NULL) OR
        (conversation_id IS NULL AND group_id IS NOT NULL AND channel_id IS NULL AND broadcast_id IS NULL) OR
        (conversation_id IS NULL AND group_id IS NULL AND channel_id IS NOT NULL AND broadcast_id IS NULL) OR
        (conversation_id IS NULL AND group_id IS NULL AND channel_id IS NULL AND broadcast_id IS NOT NULL)
    )
);
CREATE INDEX IF NOT EXISTS idx_msg_conv_time      ON public.messages(conversation_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_msg_group_time     ON public.messages(group_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_msg_channel_time   ON public.messages(channel_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_msg_broadcast_time ON public.messages(broadcast_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_msg_sender         ON public.messages(sender_id);
