/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fx.platform.modern;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Reflective access to whatever is missing from the 1.9.4 API.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Api {

    private Api() {
    }

    static final class Call {

        private final Method method;

        private Call(Method method) {
            this.method = method;
        }

        boolean exists() {
            return method != null;
        }

        /**
         * Returns {@code null} if the method doesn't exist.
         */
        Object on(Object target, Object... args) {
            if (method == null) return null;
            try {
                return method.invoke(target, args);
            } catch (InvocationTargetException exception) {
                if (exception.getCause() instanceof RuntimeException cause) throw cause;
                if (exception.getCause() instanceof Error cause) throw cause;
                throw new IllegalStateException(method.toString(), exception.getCause());
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(method.toString(), exception);
            }
        }
    }

    static Class<?> type(String name) {
        try {
            return Class.forName(name, false, Api.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            return null;
        }
    }

    static Call method(Class<?> owner, String name, Class<?>... parameters) {
        if (owner == null || Arrays.asList(parameters).contains(null)) return new Call(null);
        try {
            return new Call(owner.getMethod(name, parameters));
        } catch (NoSuchMethodException exception) {
            return new Call(null);
        }
    }

    /**
     * Method that takes a {@code Consumer}, from Bukkit or Java depending on the version.
     */
    static Call configurable(Class<?> owner, String name, Class<?>... parameters) {
        for (String consumer : new String[]{"java.util.function.Consumer", "org.bukkit.util.Consumer"}) {
            Class<?>[] all = Arrays.copyOf(parameters, parameters.length + 1);
            all[parameters.length] = type(consumer);
            Call call = method(owner, name, all);
            if (call.exists()) return call;
        }
        return new Call(null);
    }

    @SuppressWarnings("unchecked")
    static Object consumer(Call call, Consumer<Object> action) {
        Class<?>[] parameters = call.method.getParameterTypes();
        Class<?> type = parameters[parameters.length - 1];
        if (type == Consumer.class) return action;
        return Proxy.newProxyInstance(Api.class.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "accept":
                    action.accept(args[0]);
                    return null;
                case "equals":
                    return proxy == args[0];
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "toString":
                    return "Consumer";
                default:
                    return null;
            }
        });
    }
}
