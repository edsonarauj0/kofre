package com.kofre.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "telegram_user_links")
public class TelegramUserLink extends EntidadeAuditavel {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "telegram_chat_id", nullable = false, length = 100)
    private String telegramChatId;

    @Column(name = "telegram_user_id", nullable = false, length = 100)
    private String telegramUserId;

    @Column(name = "ativo", nullable = false)
    private Boolean ativo = true;
}
