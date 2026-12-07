package ru.itmo.is.lab3.cache;

import org.ehcache.Cache;
import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.internal.identitymaps.CacheKey;
import org.eclipse.persistence.internal.identitymaps.FullIdentityMap;
import org.eclipse.persistence.internal.sessions.AbstractSession;

import java.util.logging.Logger;

public class EhcacheIdentityMap extends FullIdentityMap {

    private static final Logger LOG = Logger.getLogger(EhcacheIdentityMap.class.getName());

    public EhcacheIdentityMap(int size, ClassDescriptor descriptor, AbstractSession session, boolean isolated) {
        super(size, descriptor, session, isolated);
        String region = descriptor == null ? null : descriptor.getAlias();
        Cache<Object, CacheKey> cache = region == null ? null : EntityCaches.cache(region);
        if (cache == null) {
            LOG.warning("В ehcache.xml нет региона для " + region + ", используется память EclipseLink");
            return;
        }
        setCacheKeys(new EhcacheBackedMap(cache));
    }
}
