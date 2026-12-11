package io.quarkiverse.jberet.it.security;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.RequestScoped;

/**
 * Data of the current request context.
 */
@RequestScoped
public class RequestData {
    /**
     * The values of the request data that were destroyed with their request context.
     */
    static final Set<String> DESTROYED = ConcurrentHashMap.newKeySet();

    private String value = "unset";

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    @PreDestroy
    void destroy() {
        DESTROYED.add(value);
    }
}
