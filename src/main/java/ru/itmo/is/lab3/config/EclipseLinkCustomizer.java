package ru.itmo.is.lab3.config;

import org.eclipse.persistence.config.SessionCustomizer;
import org.eclipse.persistence.descriptors.ClassDescriptor;
import org.eclipse.persistence.sessions.DatasourceLogin;
import org.eclipse.persistence.sessions.JNDIConnector;
import org.eclipse.persistence.sessions.Login;
import org.eclipse.persistence.sessions.Session;
import org.eclipse.persistence.sessions.server.ConnectionPool;
import org.eclipse.persistence.sessions.server.ServerSession;
import ru.itmo.is.lab3.cache.EhcacheIdentityMap;
import ru.itmo.is.lab3.datasource.DruidPool;
import ru.itmo.is.lab3.datasource.JtaDataSource;

import javax.sql.DataSource;

public class EclipseLinkCustomizer implements SessionCustomizer {

    @Override
    public void customize(Session session) {
        DataSource dataSource = new JtaDataSource(DruidPool.get());
        useDataSource(session.getDatasourceLogin(), dataSource);
        if (session instanceof ServerSession server) {
            ConnectionPool read = server.getReadConnectionPool();
            if (read != null) {
                useDataSource(read.getLogin(), dataSource);
            }
            server.getConnectionPools().values().forEach(pool -> useDataSource(pool.getLogin(), dataSource));
        }
        for (ClassDescriptor descriptor : session.getDescriptors().values()) {
            if (descriptor.getCachePolicy().isSharedIsolation()) {
                descriptor.getCachePolicy().setIdentityMapClass(EhcacheIdentityMap.class);
            }
        }
    }

    private static void useDataSource(Login login, DataSource dataSource) {
        if (login instanceof DatasourceLogin datasourceLogin) {
            datasourceLogin.setConnector(new JNDIConnector(dataSource));
            datasourceLogin.setUsesExternalConnectionPooling(true);
            datasourceLogin.setUsesExternalTransactionController(true);
        }
    }
}
