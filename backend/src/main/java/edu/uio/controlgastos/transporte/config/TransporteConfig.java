package edu.uio.controlgastos.transporte.config;

import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import edu.uio.controlgastos.shared.servlet.HerramientasServlet;
import edu.uio.controlgastos.shared.soap.EndpointSoap;
import edu.uio.controlgastos.transporte.controller.AsignacionServlet;
import edu.uio.controlgastos.transporte.controller.RutaEscolarServlet;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import edu.uio.controlgastos.transporte.soap.AsignacionesSoap;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Publica el módulo: los dos servlets de la API y el servicio SOAP. Los tres reciben el mismo
 * {@link AsignacionService}, así las reglas no se duplican.
 */
@Configuration
public class TransporteConfig {

    @Bean
    public ServletRegistrationBean<AsignacionServlet> asignacionServlet(
            HerramientasServlet herramientas, AsignacionService service) {
        ServletRegistrationBean<AsignacionServlet> registro = new ServletRegistrationBean<>(
                new AsignacionServlet(herramientas, service), AsignacionServlet.RUTA + "/*");
        registro.setName("asignacionServlet");
        return registro;
    }

    @Bean
    public ServletRegistrationBean<RutaEscolarServlet> rutaEscolarServlet(
            HerramientasServlet herramientas, AsignacionService service) {
        ServletRegistrationBean<RutaEscolarServlet> registro = new ServletRegistrationBean<>(
                new RutaEscolarServlet(herramientas, service), RutaEscolarServlet.RUTA + "/*");
        registro.setName("rutaEscolarServlet");
        return registro;
    }

    /** Se crea con {@code new} y no como {@code @Component}: su WebServiceContext lo llena Metro, no Spring. */
    @Bean
    public EndpointSoap asignacionesSoap(AsignacionService service, ValidadorSesiones sesiones) {
        return new EndpointSoap("asignaciones", AsignacionesSoap.RUTA, new AsignacionesSoap(service, sesiones));
    }
}
