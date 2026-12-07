package ru.itmo.is.lab3.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import ru.itmo.is.lab3.cache.EntityCaches;
import ru.itmo.is.lab3.datasource.DruidPool;

@WebListener
public class InfrastructureLifecycle implements ServletContextListener {

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        EntityCaches.close();
        DruidPool.close();
    }
}
