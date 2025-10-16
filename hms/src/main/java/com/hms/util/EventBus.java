package com.hms.util;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class EventBus {
    public static final String PATIENTS_CHANGED = "patients_changed";
    public static final String DEPARTMENTS_CHANGED = "departments_changed";
    public static final String EMPLOYEES_CHANGED = "employees_changed";
    public static final String ROOMS_CHANGED = "rooms_changed";
    public static final String APPOINTMENTS_CHANGED = "appointments_changed";
    public static final String BILLS_CHANGED = "bills_changed";

    private static final Map<String, Set<Consumer<String>>> listenersByTopic = new ConcurrentHashMap<>();

    public static AutoCloseable subscribe(String topic, Consumer<String> listener) {
        listenersByTopic.computeIfAbsent(topic, t -> ConcurrentHashMap.newKeySet()).add(listener);
        return () -> unsubscribe(topic, listener);
    }

    public static void unsubscribe(String topic, Consumer<String> listener) {
        Set<Consumer<String>> set = listenersByTopic.get(topic);
        if (set != null) {
            set.remove(listener);
        }
    }

    public static void publish(String topic) {
        Set<Consumer<String>> set = listenersByTopic.get(topic);
        if (set != null) {
            for (Consumer<String> l : set) {
                try { l.accept(topic); } catch (Exception ignored) {}
            }
        }
    }
}


