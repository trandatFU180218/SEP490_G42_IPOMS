package vn.ipoms.service.order;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.mockito.Mock;
import org.mockito.Mockito;

/**
 * Builds RxOrderServiceImpl for unit tests with its real helper components (the classes in the
 * service.order sub-packages: submit, common, query, detail, warranty). Every other constructor
 * dependency comes from the test, so a test stubs repositories exactly as before the split.
 */
final class RxOrderServiceTestFactory {

    private static final String HELPER_PACKAGE = "vn.ipoms.service.order.";
    private static final Set<String> HELPER_SUBPACKAGES = Set.of("submit", "common", "query", "detail", "warranty");

    private RxOrderServiceTestFactory() {
    }

    /** Dependencies are the @Mock fields of the test; a type without such a field gets a new mock. */
    static <T> T create(Class<T> type, Object testInstance) {
        Map<Class<?>, Object> mocks = new HashMap<>();
        for (Field field : testInstance.getClass().getDeclaredFields()) {
            if (field.isAnnotationPresent(Mock.class)) {
                field.setAccessible(true);
                try {
                    mocks.put(field.getType(), field.get(testInstance));
                } catch (IllegalAccessException exception) {
                    throw new IllegalStateException(exception);
                }
            }
        }
        return create(type, dependency -> mocks.computeIfAbsent(dependency, Mockito::mock));
    }

    /** Dependencies that are not helper components come from the given lookup. */
    static <T> T create(Class<T> type, Function<Class<?>, Object> dependencies) {
        return type.cast(build(type, dependencies, new HashMap<>()));
    }

    private static Object build(Class<?> type, Function<Class<?>, Object> dependencies, Map<Class<?>, Object> built) {
        Object existing = built.get(type);
        if (existing != null) {
            return existing;
        }
        Constructor<?> constructor = type.getDeclaredConstructors()[0];
        Object[] arguments = Arrays.stream(constructor.getParameterTypes())
                .map(parameter -> isHelper(parameter) ? build(parameter, dependencies, built) : dependencies.apply(parameter))
                .toArray();
        try {
            constructor.setAccessible(true);
            Object instance = constructor.newInstance(arguments);
            built.put(type, instance);
            return instance;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot build " + type.getName(), exception);
        }
    }

    private static boolean isHelper(Class<?> type) {
        String name = type.getName();
        if (!name.startsWith(HELPER_PACKAGE)) {
            return false;
        }
        String rest = name.substring(HELPER_PACKAGE.length());
        int dot = rest.indexOf('.');
        return dot > 0 && HELPER_SUBPACKAGES.contains(rest.substring(0, dot));
    }
}
