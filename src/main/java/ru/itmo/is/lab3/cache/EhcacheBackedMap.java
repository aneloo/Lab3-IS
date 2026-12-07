package ru.itmo.is.lab3.cache;

import org.ehcache.Cache;
import org.eclipse.persistence.internal.identitymaps.CacheKey;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;

class EhcacheBackedMap extends AbstractMap<Object, CacheKey> implements ConcurrentMap<Object, CacheKey> {

    private final Cache<Object, CacheKey> cache;

    EhcacheBackedMap(Cache<Object, CacheKey> cache) {
        this.cache = cache;
    }

    @Override
    public CacheKey get(Object key) {
        return key == null ? null : cache.get(key);
    }

    @Override
    public boolean containsKey(Object key) {
        return key != null && cache.containsKey(key);
    }

    @Override
    public CacheKey put(Object key, CacheKey value) {
        CacheKey previous = cache.get(key);
        cache.put(key, value);
        return previous;
    }

    @Override
    public CacheKey putIfAbsent(Object key, CacheKey value) {
        return cache.putIfAbsent(key, value);
    }

    @Override
    public CacheKey remove(Object key) {
        if (key == null) {
            return null;
        }
        CacheKey previous = cache.get(key);
        if (previous != null) {
            cache.remove(key, previous);
        }
        return previous;
    }

    @Override
    public boolean remove(Object key, Object value) {
        return value instanceof CacheKey cacheKey && cache.remove(key, cacheKey);
    }

    @Override
    public boolean replace(Object key, CacheKey oldValue, CacheKey newValue) {
        return cache.replace(key, oldValue, newValue);
    }

    @Override
    public CacheKey replace(Object key, CacheKey value) {
        return cache.replace(key, value);
    }

    @Override
    public void clear() {
        cache.clear();
    }

    @Override
    public Set<Entry<Object, CacheKey>> entrySet() {
        return new AbstractSet<>() {
            @Override
            public Iterator<Entry<Object, CacheKey>> iterator() {
                Iterator<Cache.Entry<Object, CacheKey>> entries = cache.iterator();
                return new Iterator<>() {
                    private Object last;

                    @Override
                    public boolean hasNext() {
                        return entries.hasNext();
                    }

                    @Override
                    public Entry<Object, CacheKey> next() {
                        Cache.Entry<Object, CacheKey> entry = entries.next();
                        last = entry.getKey();
                        return Map.entry(entry.getKey(), entry.getValue());
                    }

                    @Override
                    public void remove() {
                        cache.remove(last);
                    }
                };
            }

            @Override
            public int size() {
                int count = 0;
                for (Cache.Entry<Object, CacheKey> ignored : cache) {
                    count++;
                }
                return count;
            }
        };
    }
}
