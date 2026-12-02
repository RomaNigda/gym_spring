package io.github.romanigda.gym_spring;

import io.github.romanigda.gym_spring.config.AppConfig;
import io.github.romanigda.gym_spring.web.filter.RestRequestLoggingFilter;
import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.DelegatingWebMvcConfiguration;

import java.nio.file.Files;
import java.nio.file.Path;

public final class GymRestApplication {
    private static final Logger log = LoggerFactory.getLogger(GymRestApplication.class);

    private GymRestApplication() {
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("SERVER_PORT", "8080"));
        Path baseDir = Files.createTempDirectory("gym-tomcat-");
        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(baseDir.toString());
        tomcat.setPort(port);
        tomcat.getConnector();

        Context context = tomcat.addContext("", baseDir.toString());

        var springContext = new AnnotationConfigWebApplicationContext();
        springContext.register(AppConfig.class, DelegatingWebMvcConfiguration.class);
        Tomcat.addServlet(context, "dispatcher", new DispatcherServlet(springContext)).setLoadOnStartup(1);
        context.addServletMappingDecoded("/", "dispatcher");
        addRequestLogging(context);

        try {
            tomcat.start();
            if (!context.getState().isAvailable() || !springContext.isActive()) {
                throw new IllegalStateException("Gym REST application could not start");
            }
        } catch (Exception exception) {
            shutdown(tomcat);
            throw exception;
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> shutdown(tomcat), "gym-rest-shutdown"));
        log.info("Gym REST API listening on port {}", tomcat.getConnector().getLocalPort());
        tomcat.getServer().await();
    }

    private static void addRequestLogging(Context context) {
        FilterDef filter = new FilterDef();
        filter.setFilterName("restRequestLogging");
        filter.setFilter(new RestRequestLoggingFilter());
        context.addFilterDef(filter);

        FilterMap mapping = new FilterMap();
        mapping.setFilterName(filter.getFilterName());
        mapping.addURLPattern("/*");
        context.addFilterMap(mapping);
    }

    private static void shutdown(Tomcat tomcat) {
        try {
            tomcat.stop();
            tomcat.destroy();
        } catch (LifecycleException exception) {
            log.error("Could not shut down the REST server", exception);
        }
    }
}
