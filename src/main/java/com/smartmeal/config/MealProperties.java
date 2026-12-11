package com.smartmeal.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the {@code meal.*} keys from {@code application.properties} into a
 * typed Java object - the Spring Boot way of reading configuration.
 */
@ConfigurationProperties(prefix = "meal")
public class MealProperties {

    private String currency = "BDT";
    private int roundingScale = 4;
    private final Socket socket = new Socket();

    public static class Socket {
        private int port = 9090;

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public int getRoundingScale() {
        return roundingScale;
    }

    public void setRoundingScale(int roundingScale) {
        this.roundingScale = roundingScale;
    }

    public Socket getSocket() {
        return socket;
    }
}
