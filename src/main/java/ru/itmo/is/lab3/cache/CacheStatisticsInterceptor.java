package ru.itmo.is.lab3.cache;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

import java.util.logging.Logger;

@LogCacheStatistics
@Interceptor
@Priority(Interceptor.Priority.APPLICATION + 10)
public class CacheStatisticsInterceptor {

    private static final Logger LOG = Logger.getLogger(CacheStatisticsInterceptor.class.getName());
    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    @Inject
    private CacheStatisticsLogging logging;

    @AroundInvoke
    public Object log(InvocationContext context) throws Exception {
        if (!logging.isEnabled() || ACTIVE.get() != null) {
            return context.proceed();
        }
        ACTIVE.set(Boolean.TRUE);
        CacheSnapshot before = CacheSnapshot.take();
        try {
            return context.proceed();
        } finally {
            ACTIVE.remove();
            LOG.info("L2-кэш " + context.getMethod().getDeclaringClass().getSimpleName() + "."
                    + context.getMethod().getName() + ": " + CacheSnapshot.take().describeSince(before));
        }
    }
}
