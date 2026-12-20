package com.apphouse.ping.domain.model;

/**
 * Estado del ping. Java puro: sin dependencias de framework.
 */
public enum PingStatus {

    OK("ok");

    private final String value;

    PingStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
