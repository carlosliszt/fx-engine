/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxcompat;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Replaces {@code Proxy}: up to 1.11, Player has two methods that differ only in return type.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
final class Stub {

    private static final Map<Class<?>, Class<?>> CLASSES = new LinkedHashMap<>();
    private static final String HANDLER = Type.getDescriptor(InvocationHandler.class);

    private Stub() {
    }

    private static final class Loader extends ClassLoader {

        Loader() {
            super(Stub.class.getClassLoader());
        }

        Class<?> define(String name, byte[] code) {
            return defineClass(name, code, 0, code.length);
        }
    }

    static <T> T of(Class<T> type, InvocationHandler handler) {
        try {
            Class<?> stub = CLASSES.get(type);
            if (stub == null) {
                stub = generate(type);
                CLASSES.put(type, stub);
            }
            Object instance = stub.getConstructor().newInstance();
            stub.getField("handler").set(instance, handler);
            return type.cast(instance);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(type.getName(), exception);
        }
    }

    private static Class<?> generate(Class<?> type) throws ReflectiveOperationException {
        String name = "stub/" + type.getSimpleName();
        Map<String, Method> methods = new LinkedHashMap<>();
        for (Method method : type.getMethods()) {
            if (!Modifier.isStatic(method.getModifiers())) {
                methods.putIfAbsent(method.getName() + Type.getMethodDescriptor(method), method);
            }
        }
        for (String object : new String[]{"equals", "hashCode", "toString"}) {
            Method method = object.equals("equals") ? Object.class.getMethod(object, Object.class) : Object.class.getMethod(object);
            methods.putIfAbsent(object + Type.getMethodDescriptor(method), method);
        }

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_6, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", new String[]{Type.getInternalName(type)});
        writer.visitField(Opcodes.ACC_PUBLIC, "handler", HANDLER, null, null).visitEnd();
        // Field name in CraftMetaSkull.
        writer.visitField(Opcodes.ACC_PUBLIC, "profile", "Lcom/mojang/authlib/GameProfile;", null, null).visitEnd();
        writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "methods", "[Ljava/lang/reflect/Method;", null, null).visitEnd();
        MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(0, 0);

        int index = 0;
        for (Method method : methods.values()) implement(writer, name, method, index++);
        Class<?> stub = new Loader().define(name.replace('/', '.'), writer.toByteArray());
        stub.getField("methods").set(null, methods.values().toArray(new Method[0]));
        return stub;
    }

    private static void implement(ClassWriter writer, String owner, Method method, int index) {
        MethodVisitor code = writer.visitMethod(Opcodes.ACC_PUBLIC, method.getName(), Type.getMethodDescriptor(method), null, null);
        code.visitVarInsn(Opcodes.ALOAD, 0);
        code.visitFieldInsn(Opcodes.GETFIELD, owner, "handler", HANDLER);
        code.visitVarInsn(Opcodes.ALOAD, 0);
        code.visitFieldInsn(Opcodes.GETSTATIC, owner, "methods", "[Ljava/lang/reflect/Method;");
        code.visitLdcInsn(index);
        code.visitInsn(Opcodes.AALOAD);
        Type[] parameters = Type.getArgumentTypes(method);
        code.visitLdcInsn(parameters.length);
        code.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
        int local = 1;
        for (int i = 0; i < parameters.length; i++) {
            code.visitInsn(Opcodes.DUP);
            code.visitLdcInsn(i);
            code.visitVarInsn(parameters[i].getOpcode(Opcodes.ILOAD), local);
            box(code, parameters[i]);
            code.visitInsn(Opcodes.AASTORE);
            local += parameters[i].getSize();
        }
        code.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/lang/reflect/InvocationHandler", "invoke",
                "(Ljava/lang/Object;Ljava/lang/reflect/Method;[Ljava/lang/Object;)Ljava/lang/Object;", true);
        Type result = Type.getReturnType(method);
        if (result.getSort() == Type.VOID) {
            code.visitInsn(Opcodes.POP);
        } else if (result.getSort() >= Type.ARRAY) {
            code.visitTypeInsn(Opcodes.CHECKCAST, result.getInternalName());
        } else {
            String wrapper = wrapper(result);
            code.visitTypeInsn(Opcodes.CHECKCAST, wrapper);
            code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, wrapper, result.getClassName() + "Value", "()" + result.getDescriptor(), false);
        }
        code.visitInsn(result.getOpcode(Opcodes.IRETURN));
        code.visitMaxs(0, 0);
    }

    private static void box(MethodVisitor code, Type type) {
        if (type.getSort() >= Type.ARRAY) return;
        String wrapper = wrapper(type);
        code.visitMethodInsn(Opcodes.INVOKESTATIC, wrapper, "valueOf", "(" + type.getDescriptor() + ")L" + wrapper + ";", false);
    }

    private static String wrapper(Type type) {
        return switch (type.getSort()) {
            case Type.BOOLEAN -> "java/lang/Boolean";
            case Type.CHAR -> "java/lang/Character";
            case Type.BYTE -> "java/lang/Byte";
            case Type.SHORT -> "java/lang/Short";
            case Type.INT -> "java/lang/Integer";
            case Type.FLOAT -> "java/lang/Float";
            case Type.LONG -> "java/lang/Long";
            default -> "java/lang/Double";
        };
    }
}
