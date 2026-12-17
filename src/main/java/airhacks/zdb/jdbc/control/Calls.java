package airhacks.zdb.jdbc.control;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import static airhacks.zdb.jdbc.Requirement.Rn.*;
import java.sql.SQLException;
import airhacks.zdb.jdbc.Requirement;

/// Answers every call of an interface of the platform with the method of the same name and parameters that its target has.
/// A call without such a method is a request that zdb has no functionality for.
public record Calls(Object target) implements InvocationHandler {

    static final String WRAPPER_QUESTION = "isWrapperFor";

    public static <T> T as(Class<T> type, Object target) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, new Calls(target)));
    }

    @Override
    public Object invoke(Object proxy, Method call, Object[] arguments) throws Throwable {
        if (call.getDeclaringClass() == Object.class) {
            return ofEveryObject(proxy, call, arguments);
        }
        if (WRAPPER_QUESTION.equals(call.getName())) {
            return false;
        }
        try {
            return answerOf(proxy, call, arguments);
        } catch (InvocationTargetException failure) {
            throw Failure.from(failure.getCause());
        }
    }

    Object answerOf(Object proxy, Method call, Object[] arguments) throws Throwable {
        try {
            return this.target.getClass().getMethod(call.getName(), call.getParameterTypes()).invoke(this.target, arguments);
        } catch (NoSuchMethodException _) {
            return withoutAnswer(proxy, call, arguments);
        }
    }

    /// The platform itself answers a call that it gives a default for.
    @Requirement({ R11_1, R11_2, R11_3, R9_3 })
    Object withoutAnswer(Object proxy, Method call, Object[] arguments) throws Throwable {
        if (call.isDefault()) {
            return InvocationHandler.invokeDefault(proxy, call, arguments);
        }
        throw notSupported(call);
    }

    static SQLException notSupported(Method call) {
        return Failure.NOT_SUPPORTED.of(call.getDeclaringClass().getSimpleName() + "." + call.getName());
    }

    Object ofEveryObject(Object proxy, Method call, Object[] arguments) {
        return switch (call.getName()) {
            case "equals" -> proxy == arguments[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> this.target.toString();
        };
    }
}
