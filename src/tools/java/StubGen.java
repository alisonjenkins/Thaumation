import java.io.IOException;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.GenericDeclaration;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.Remapper;

/**
 * Writes signature-only sources for the Minecraft classes the mod uses, so the Nix build needs no Minecraft jar.
 * Arguments: output directory, file listing constants javac inlines, compiled class directories.
 */
public final class StubGen {
    private final ClassLoader loader = StubGen.class.getClassLoader();
    private final Set<Class<?>> types = new HashSet<>();
    private final Set<Object> members = new HashSet<>();
    private final Set<Field> constants = new HashSet<>();
    private final Deque<Class<?>> queue = new ArrayDeque<>();

    public static void main(String[] args) throws Exception {
        StubGen gen = new StubGen();
        for (String line : Files.readAllLines(Path.of(args[1]))) {
            String[] parts = line.split("#");
            Field constant = gen.load(parts[0]).getDeclaredField(parts[1]);
            gen.constants.add(constant);
            gen.add(constant);
        }
        for (String dir : Arrays.copyOfRange(args, 2, args.length)) {
            try (Stream<Path> files = Files.walk(Path.of(dir))) {
                for (Path p : files.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
                    gen.scan(Files.readAllBytes(p));
                }
            }
        }
        gen.close();
        gen.write(Path.of(args[0]));
    }

    private static boolean stubbed(Class<?> c) {
        return c.getName().startsWith("net.minecraft.") || c.getName().startsWith("com.mojang.blaze3d.")
                || c.getName().startsWith("com.mojang.math.");
    }

    private Class<?> load(String name) throws ClassNotFoundException {
        return Class.forName(name.replace('/', '.'), false, loader);
    }

    private void scan(byte[] bytes) throws Exception {
        ClassReader reader = new ClassReader(bytes);
        reader.accept(new ClassRemapper(null, new Remapper() {
            @Override
            public String map(String name) {
                try {
                    use(load(name));
                } catch (ClassNotFoundException e) {
                    throw new IllegalStateException(e);
                }
                return name;
            }
        }) {
        }, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int op, String owner, String n, String d, boolean itf) {
                        useMethod(owner, n, d);
                    }

                    @Override
                    public void visitFieldInsn(int op, String owner, String n, String d) {
                        useField(owner, n);
                    }

                    @Override
                    public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... bsmArgs) {
                        String itf = org.objectweb.asm.Type.getReturnType(d).getInternalName();
                        for (Object arg : bsmArgs) {
                            if (arg instanceof Handle h) {
                                useMethod(h.getOwner(), h.getName(), h.getDesc());
                            }
                        }
                        if (bsm.getOwner().endsWith("LambdaMetafactory") && bsmArgs[0] instanceof org.objectweb.asm.Type t) {
                            useMethod(itf, n, t.getDescriptor());
                        }
                    }
                };
            }
        }, 0);

        Class<?> self = load(reader.getClassName());
        for (Method m : self.getDeclaredMethods()) {
            if (!Modifier.isStatic(m.getModifiers()) && !Modifier.isPrivate(m.getModifiers())) {
                for (Class<?> up : supers(self)) {
                    if (stubbed(up)) {
                        for (Method o : up.getDeclaredMethods()) {
                            if (o.getName().equals(m.getName()) && Arrays.equals(o.getParameterTypes(), m.getParameterTypes())
                                    && !Modifier.isPrivate(o.getModifiers())) {
                                add(o);
                            }
                        }
                    }
                }
            }
        }
    }

    private static Set<Class<?>> supers(Class<?> c) {
        Set<Class<?>> all = new LinkedHashSet<>();
        for (Class<?> up = c; up != null; up = up.getSuperclass()) {
            all.add(up);
            for (Class<?> i : up.getInterfaces()) {
                all.addAll(supers(i));
            }
        }
        return all;
    }

    private void useMethod(String owner, String name, String desc) {
        if (owner.startsWith("[")) {
            return;
        }
        try {
            Class<?> c = load(owner);
            if (name.equals("<init>")) {
                for (Constructor<?> k : c.getDeclaredConstructors()) {
                    if (org.objectweb.asm.Type.getConstructorDescriptor(k).equals(desc)) {
                        add(k);
                    }
                }
                return;
            }
            boolean found = false;
            for (Class<?> up : supers(c)) {
                for (Method m : up.getDeclaredMethods()) {
                    if (!m.getName().equals(name) || m.isSynthetic()) {
                        continue;
                    }
                    if (!stubbed(up)) {
                        if (up.getClassLoader() != null && up.getClassLoader() == loader) {
                            signature(m);
                        }
                    } else if (!found && org.objectweb.asm.Type.getMethodDescriptor(m).equals(desc)) {
                        add(m);
                        found = true;
                    }
                }
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private void useField(String owner, String name) {
        try {
            for (Class<?> up : supers(load(owner))) {
                for (Field f : up.getDeclaredFields()) {
                    if (f.getName().equals(name)) {
                        add(f);
                        return;
                    }
                }
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private void add(AnnotatedElement member) {
        if (!members.add(member)) {
            return;
        }
        if (member instanceof Field f) {
            use(f.getDeclaringClass());
            use(f.getGenericType());
        } else {
            signature((Executable) member);
        }
    }

    private void signature(Executable m) {
        use(m.getDeclaringClass());
        Arrays.stream(m.getGenericParameterTypes()).forEach(this::use);
        Arrays.stream(m.getGenericExceptionTypes()).forEach(this::use);
        bounds(m);
        if (m instanceof Method method) {
            use(method.getGenericReturnType());
        }
    }

    private void bounds(GenericDeclaration d) {
        for (TypeVariable<?> v : d.getTypeParameters()) {
            Arrays.stream(v.getBounds()).forEach(this::use);
        }
    }

    private void use(Type type) {
        switch (type) {
            case Class<?> c when c.isArray() -> use(c.getComponentType());
            case Class<?> c -> {
                if (!c.isPrimitive() && c.getClassLoader() == loader && types.add(c)) {
                    queue.add(c);
                }
            }
            case ParameterizedType p -> {
                use(p.getRawType());
                Arrays.stream(p.getActualTypeArguments()).forEach(this::use);
            }
            case GenericArrayType a -> use(a.getGenericComponentType());
            case WildcardType w -> {
                Arrays.stream(w.getUpperBounds()).forEach(this::use);
                Arrays.stream(w.getLowerBounds()).forEach(this::use);
            }
            default -> {
            }
        }
    }

    /** Every named type also needs its supertypes, or javac can't tell what it may be assigned to. */
    private void close() {
        int before;
        do {
            before = types.size() + members.size();
            while (!queue.isEmpty()) {
                Class<?> c = queue.poll();
                bounds(c);
                if (c.getGenericSuperclass() != null) {
                    use(c.getGenericSuperclass());
                }
                Arrays.stream(c.getGenericInterfaces()).forEach(this::use);
                if (c.getDeclaringClass() != null) {
                    use(c.getDeclaringClass());
                }
            }
            List.copyOf(types).stream().filter(StubGen::stubbed).forEach(this::satisfySupertypes);
        } while (types.size() + members.size() != before);
    }

    /** javac checks a stub against the library interfaces it has: their types must exist, their methods be there. */
    private void satisfySupertypes(Class<?> c) {
        Class<?> parent = c.getSuperclass();
        if (!c.isEnum() && !c.isRecord() && constructors(c).isEmpty() && parent != null && stubbed(parent)
                && !constructors(parent).isEmpty()) {
            Arrays.stream(c.getDeclaredConstructors()).min(Comparator.comparing(Constructor::toString)).ifPresent(this::add);
        }
        for (Class<?> up : supers(c)) {
            for (Method m : up.getDeclaredMethods()) {
                if (!stubbed(up) && up.getClassLoader() == loader) {
                    signature(m);
                }
                if (c.isInterface() || !Modifier.isAbstract(m.getModifiers()) || stubbed(up) && !members.contains(m)) {
                    continue;
                }
                for (Class<?> by : supers(c)) {
                    for (Method o : by.getDeclaredMethods()) {
                        if (stubbed(by) && !o.isSynthetic() && o.getName().equals(m.getName())
                                && o.getParameterCount() == m.getParameterCount() && !Modifier.isStatic(o.getModifiers())) {
                            add(o);
                        }
                    }
                }
            }
        }
    }

    private void write(Path out) throws IOException {
        TreeMap<String, Class<?>> top = new TreeMap<>();
        types.stream().filter(c -> stubbed(c) && c.getDeclaringClass() == null).forEach(c -> top.put(c.getName(), c));
        for (Class<?> c : top.values()) {
            Path file = out.resolve(c.getName().replace('.', '/') + ".java");
            Files.createDirectories(file.getParent());
            StringBuilder s = new StringBuilder("package " + c.getPackageName() + ";\n\n");
            type(s, c, "");
            Files.writeString(file, s);
        }
        System.out.println(types.stream().filter(StubGen::stubbed).count() + " types, " + members.size() + " members");
    }

    private void type(StringBuilder s, Class<?> c, String in) {
        int mods = c.getModifiers() & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE | Modifier.STATIC);
        if (c.isInterface() || c.isEnum()) {
            mods &= ~Modifier.STATIC;
        } else {
            mods |= c.getModifiers() & (Modifier.ABSTRACT | Modifier.FINAL);
        }
        s.append(in).append(word(Modifier.toString(mods)));
        s.append(c.isAnnotation() ? "@interface " : c.isInterface() ? "interface " : c.isEnum() ? "enum " : "class ");
        s.append(c.getSimpleName()).append(variables(c));
        Type up = c.getGenericSuperclass();
        if (up != null && up != Object.class && up != Record.class && !c.isEnum()) {
            s.append(" extends ").append(name(up));
        }
        if (c.getInterfaces().length > 0 && !c.isAnnotation()) {
            s.append(c.isInterface() ? " extends " : " implements ").append(names(c.getGenericInterfaces()));
        }
        s.append(" {\n");
        String deep = in + "    ";
        if (c.isEnum()) {
            s.append(deep).append(Arrays.stream(c.getDeclaredFields()).filter(f -> f.isEnumConstant() && members.contains(f))
                    .map(Field::getName).collect(Collectors.joining(", "))).append(";\n");
        }
        Set<String> lines = new TreeSet<>();
        for (Field f : c.getDeclaredFields()) {
            if (members.contains(f) && !f.isEnumConstant()) {
                lines.add(field(f));
            }
        }
        for (Method m : c.getDeclaredMethods()) {
            if (members.contains(m) && !(c.isEnum() && (m.getName().equals("values") || m.getName().equals("valueOf")))) {
                lines.add(method(m));
            }
        }
        if (!c.isEnum()) {
            constructors(c).forEach(k -> lines.add(constructor(c, k)));
        }
        lines.forEach(l -> s.append(deep).append(l).append('\n'));
        types.stream().filter(n -> n.getDeclaringClass() == c).sorted(Comparator.comparing(Class::getName))
                .forEach(n -> type(s, n, deep));
        s.append(in).append("}\n");
    }

    private List<Constructor<?>> constructors(Class<?> c) {
        List<Constructor<?>> found = new ArrayList<>();
        for (Constructor<?> k : c.getDeclaredConstructors()) {
            if (members.contains(k)) {
                found.add(k);
            }
        }
        found.sort(Comparator.comparing(Constructor::toString));
        return found;
    }

    private String field(Field f) {
        int mods = f.getModifiers() & ~Modifier.FINAL;
        String value = "";
        if (constants.contains(f)) {
            mods |= Modifier.FINAL;
            value = " = " + literal(f);
        } else if (f.getDeclaringClass().isInterface()) {
            value = " = null";
        }
        return word(Modifier.toString(mods)) + name(f.getGenericType()) + " " + f.getName() + value + ";";
    }

    private static String literal(Field f) {
        try {
            f.setAccessible(true);
            Object v = f.get(null);
            return v instanceof String str ? '"' + str.replace("\\", "\\\\").replace("\"", "\\\"") + '"'
                    : "(" + f.getType().getName() + ") " + (v instanceof Character ch ? (int) ch : v);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String method(Method m) {
        int mods = m.getModifiers() & (Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE | Modifier.STATIC
                | Modifier.ABSTRACT | Modifier.FINAL);
        boolean isAbstract = Modifier.isAbstract(mods);
        return (m.isDefault() ? "default " : "") + word(Modifier.toString(mods)) + word(variables(m))
                + name(m.getGenericReturnType()) + " " + m.getName() + parameters(m, m.getGenericParameterTypes())
                + (isAbstract ? ";" : " { throw new AssertionError(); }");
    }

    private String constructor(Class<?> c, Constructor<?> k) {
        Class<?> up = c.getSuperclass();
        String call = "";
        if (up != null && stubbed(up) && !constructors(up).isEmpty()) {
            call = " super(" + Arrays.stream(constructors(up).get(0).getParameterTypes())
                    .map(t -> t == boolean.class ? "false" : t.isPrimitive() ? "(" + t + ") 0" : "(" + name(t) + ") null")
                    .collect(Collectors.joining(", ")) + ");";
        }
        boolean inner = c.getDeclaringClass() != null && !Modifier.isStatic(c.getModifiers());
        Type[] types = k.getGenericParameterTypes();
        return word(Modifier.toString(k.getModifiers())) + word(variables(k)) + c.getSimpleName()
                + parameters(k, inner ? Arrays.copyOfRange(types, 1, types.length) : types) + " {" + call + " }";
    }

    private static String parameters(Executable m, Type[] types) {
        String list = IntStream.range(0, types.length).mapToObj(i -> {
            String t = name(types[i]);
            return (m.isVarArgs() && i == types.length - 1 ? t.substring(0, t.length() - 2) + "..." : t) + " a" + i;
        }).collect(Collectors.joining(", "));
        return "(" + list + ")" + (m.getExceptionTypes().length > 0 ? " throws " + names(m.getGenericExceptionTypes()) : "");
    }

    private static String word(String s) {
        return s.isEmpty() ? "" : s + " ";
    }

    private static String variables(GenericDeclaration d) {
        if (d.getTypeParameters().length == 0) {
            return "";
        }
        return Arrays.stream(d.getTypeParameters()).map(v -> {
            String bounds = Arrays.stream(v.getBounds()).filter(b -> b != Object.class).map(StubGen::name)
                    .collect(Collectors.joining(" & "));
            return v.getName() + (bounds.isEmpty() ? "" : " extends " + bounds);
        }).collect(Collectors.joining(", ", "<", ">"));
    }

    private static String names(Type[] types) {
        return Arrays.stream(types).map(StubGen::name).collect(Collectors.joining(", "));
    }

    private static String name(Type type) {
        return switch (type) {
            case Class<?> c -> c.getCanonicalName();
            case GenericArrayType a -> name(a.getGenericComponentType()) + "[]";
            case WildcardType w when w.getLowerBounds().length > 0 -> "? super " + name(w.getLowerBounds()[0]);
            case WildcardType w -> w.getUpperBounds()[0] == Object.class ? "?" : "? extends " + name(w.getUpperBounds()[0]);
            case ParameterizedType p -> (p.getOwnerType() instanceof ParameterizedType o
                    ? name(o) + "." + ((Class<?>) p.getRawType()).getSimpleName() : name(p.getRawType()))
                    + (p.getActualTypeArguments().length == 0 ? "" : "<" + names(p.getActualTypeArguments()) + ">");
            default -> type.getTypeName();
        };
    }
}
