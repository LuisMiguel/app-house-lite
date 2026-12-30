package com.apphouse.modules.domain.model;

/**
 * Módulos declarados en código como única fuente de los módulos conocidos y de cuáles son del
 * sistema. Java puro: sin dependencias de framework.
 */
public enum DeclaredModule {
    USERS("users", true),
    GROUPS("groups", true),
    MODULES("modules", true),
    ACCESS_LOGS("access-logs", true),
    MAILBOX("mailbox", false),
    MAIL_FILTERS("mail-filters", false),
    INVOICES("invoices", false);

    private final String code;
    private final boolean system;

    DeclaredModule(String code, boolean system) {
        this.code = code;
        this.system = system;
    }

    public String code() {
        return code;
    }

    public boolean system() {
        return system;
    }

    /**
     * Indica si el código dado corresponde a un módulo del sistema declarado en código.
     */
    public static boolean isSystemCode(String code) {
        if (code == null) {
            return false;
        }
        for (DeclaredModule declared : values()) {
            if (declared.system && declared.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
