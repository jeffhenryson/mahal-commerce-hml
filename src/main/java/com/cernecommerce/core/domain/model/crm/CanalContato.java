package com.cernecommerce.core.domain.model.crm;

/** Por onde a loja falou com o cliente. */
public enum CanalContato {
    /** Abriu a conversa pelo {@code wa.me}; quem confirma o envio é a pessoa. */
    WHATSAPP_LINK,
    WHATSAPP_API,
    COPIADO,
    /** Automação de marketing: só o sistema grava. */
    AUTOMACAO
}
