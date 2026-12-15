package edu.uio.controlgastos.transporte.config;

import edu.uio.controlgastos.shared.seguridad.InterceptorSesion;
import edu.uio.controlgastos.shared.seguridad.ValidadorSesiones;
import edu.uio.controlgastos.shared.soap.EndpointSoap;
import edu.uio.controlgastos.transporte.controller.AsignacionController;
import edu.uio.controlgastos.transporte.controller.RutaEscolarController;
import edu.uio.controlgastos.transporte.service.AsignacionService;
import edu.uio.controlgastos.transporte.soap.AsignacionesSoap;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Protege los controladores REST del módulo y publica su servicio SOAP. */
@Configuration
public class TransporteConfig implements WebMvcConfigurer {

    private final InterceptorSesion interceptorSesion;

    public TransporteConfig(InterceptorSesion interceptorSesion) {
        this.interceptorSesion = interceptorSesion;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(interceptorSesion)
                .addPathPatterns(AsignacionController.RUTA + "/**", RutaEscolarController.RUTA + "/**");
    }

    /**
     * Recibe el mismo {@link AsignacionService} que el controlador REST, así las reglas no se duplican.
     * Se crea con {@code new} y no como {@code @Component}: su WebServiceContext lo llena Metro, no Spring.
     */
    @Bean
    public static EndpointSoap asignacionesSoap(AsignacionService service, ValidadorSesiones sesiones) {
        return new EndpointSoap("asignaciones", AsignacionesSoap.RUTA, new AsignacionesSoap(service, sesiones));
    }
}
