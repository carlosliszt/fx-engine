/*
 * Copyright (c) 2026 Carlos Miguel
 * SPDX-License-Identifier: MIT
 */
package io.github.carlosliszt.fxcompat;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

/**
 * Checks that the Bukkit classes, methods and fields used by the JARs exist in each version.
 *
 * @author Carlos Miguel
 * @since 1.0.0
 */
public final class LinkCheck {

    private static final String LEGACY_LAYER = "io/github/carlosliszt/fx/platform/v1_8/";

    private static final class Api {

        final Map<String, ClassInfo> classes = new HashMap<>();

        ClassInfo find(String name) {
            return classes.get(name);
        }

        boolean has(String owner, String member, Set<String> seen) {
            ClassInfo info = find(owner);
            if (info == null) return !owner.startsWith("org/bukkit") && !owner.equals("java/lang/Object");
            if (info.members.contains(member)) return true;
            if (!seen.add(owner)) return false;
            for (String parent : info.parents) {
                if (parent.startsWith("org/bukkit") ? has(parent, member, seen) : jdkHas(parent, member)) return true;
            }
            return false;
        }

        private static boolean jdkHas(String type, String member) {
            try {
                for (Class<?> at = Class.forName(type.replace('/', '.')); at != null; at = at.getSuperclass()) {
                    for (Method method : at.getMethods()) {
                        if (member.equals(method.getName() + Type.getMethodDescriptor(method))) return true;
                    }
                }
            } catch (ClassNotFoundException exception) {
                return false;
            }
            return false;
        }
    }

    private static final class ClassInfo {

        final boolean isInterface;
        final List<String> parents = new ArrayList<>();
        final Set<String> members = new HashSet<>();

        ClassInfo(int access, String parent, String[] interfaces) {
            isInterface = (access & Opcodes.ACC_INTERFACE) != 0;
            if (parent != null) parents.add(parent);
            if (interfaces != null) Collections.addAll(parents, interfaces);
        }
    }

    /** {@code member} is null when the class itself is used. */
    private static final class Use {

        final String owner, member, from;
        final Boolean asInterface;

        Use(String owner, String member, Boolean asInterface, String from) {
            this.owner = owner;
            this.member = member;
            this.asInterface = asInterface;
            this.from = from;
        }
    }

    public static void main(String[] args) throws IOException {
        List<Use> uses = new ArrayList<>();
        uses.addAll(uses(new File(args[0])));
        uses.addAll(uses(new File(args[1])));
        int failures = 0;
        for (int i = 2; i < args.length; i += 2) {
            Api api = api(args[i + 1]);
            Set<String> missing = new TreeSet<>();
            for (Use use : uses) {
                String problem = problem(api, use);
                if (problem != null) missing.add(problem + "  <- " + use.from);
            }
            System.out.println("API " + args[i] + ": " + uses.size() + " uses, " + missing.size() + " missing");
            missing.forEach(line -> System.out.println("    " + line));
            failures += missing.size();
        }
        if (failures > 0) System.exit(1);
    }

    private static String problem(Api api, Use use) {
        ClassInfo info = api.find(use.owner);
        if (info == null) return use.owner;
        if (use.member == null) return null;
        if (!api.has(use.owner, use.member, new HashSet<>())) return use.owner + "." + use.member;
        if (use.asInterface != null && use.asInterface != info.isInterface) return use.owner + " changed between class and interface";
        return null;
    }

    private static Api api(String classpath) throws IOException {
        Api loaded = new Api();
        for (String path : classpath.split(File.pathSeparator)) {
            if (!new File(path).getName().startsWith("spigot-api")) continue;
            for (ClassReader reader : classes(new File(path))) {
                reader.accept(new ClassVisitor(Opcodes.ASM9) {
                    private ClassInfo info;

                    @Override
                    public void visit(int version, int access, String name, String signature, String parent, String[] interfaces) {
                        info = new ClassInfo(access, parent, interfaces);
                        loaded.classes.put(name, info);
                    }

                    @Override
                    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                        if ((access & Opcodes.ACC_PUBLIC) != 0) info.members.add(name + descriptor);
                        return null;
                    }

                    @Override
                    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                        if ((access & Opcodes.ACC_PUBLIC) != 0) info.members.add(name + ":" + descriptor);
                        return null;
                    }
                }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        }
        if (loaded.classes.isEmpty()) throw new IOException("API without classes: " + classpath);
        return loaded;
    }

    private static List<ClassReader> classes(File file) throws IOException {
        List<ClassReader> readers = new ArrayList<>();
        try (JarFile jar = new JarFile(file)) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                if (!entry.getName().endsWith(".class") || entry.getName().startsWith("META-INF")) continue;
                if (entry.getName().startsWith(LEGACY_LAYER)) continue;
                try (InputStream in = jar.getInputStream(entry)) {
                    readers.add(new ClassReader(in));
                }
            }
        }
        return readers;
    }

    private static List<Use> uses(File jar) throws IOException {
        List<Use> uses = new ArrayList<>();
        for (ClassReader reader : classes(jar)) {
            String from = reader.getClassName().substring(reader.getClassName().lastIndexOf('/') + 1);
            // Spigot 1.13 to 1.16 can't load bytecode newer than Java 8.
            if (reader.readShort(6) > Opcodes.V1_8) throw new IOException(from + " is not Java 8 bytecode");
            reader.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        private void add(String owner, String member, Boolean asInterface) {
                            if (owner.startsWith("org/bukkit")) uses.add(new Use(owner, member, asInterface, from));
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                            add(owner, name + descriptor, isInterface);
                        }

                        @Override
                        public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
                            add(owner, name + ":" + descriptor, null);
                        }

                        @Override
                        public void visitTypeInsn(int opcode, String type) {
                            add(type, null, null);
                        }

                        @Override
                        public void visitLdcInsn(Object value) {
                            if (value instanceof Type type && type.getSort() == Type.OBJECT) add(type.getInternalName(), null, null);
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String name, String descriptor, Handle bootstrap, Object... arguments) {
                            for (Object argument : arguments) {
                                if (argument instanceof Handle handle) {
                                    add(handle.getOwner(), handle.getName() + handle.getDesc(), handle.isInterface());
                                }
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return uses.stream().distinct().collect(Collectors.toList());
    }
}
