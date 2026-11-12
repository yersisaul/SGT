package cfbd.co.sgt.service;

import java.util.List;
import java.util.UUID;

import cfbd.co.sgt.dto.request.ConfiguracionNotificacionRequest;
import cfbd.co.sgt.dto.response.ConfiguracionNotificacionResponse;
import cfbd.co.sgt.model.EventoNotificacion;

/** Roles que reciben el correo de cada hito del proceso (mejora 2026-11-12). */
public interface ConfiguracionNotificacionService {

    /** Crea los eventos que falten con sus roles por defecto (lo invoca el DataSeeder). */
    void inicializar();

    ConfiguracionNotificacionResponse listar();

    ConfiguracionNotificacionResponse actualizar(ConfiguracionNotificacionRequest request);

    /** Correos de los usuarios habilitados cuyos roles reciben el evento. */
    List<String> correosDestinatarios(EventoNotificacion evento);

    /** Quita el rol de todos los eventos (antes de eliminarlo, por la FK de la tabla puente). */
    void quitarRol(UUID idRol);
}
