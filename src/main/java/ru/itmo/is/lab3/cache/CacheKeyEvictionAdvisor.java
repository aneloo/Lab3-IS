package ru.itmo.is.lab3.cache;

import org.ehcache.config.EvictionAdvisor;
import org.eclipse.persistence.internal.identitymaps.CacheKey;

public class CacheKeyEvictionAdvisor implements EvictionAdvisor<Object, CacheKey> {

    @Override
    public boolean adviseAgainstEviction(Object key, CacheKey value) {
        return value.isAcquired();
    }
}
