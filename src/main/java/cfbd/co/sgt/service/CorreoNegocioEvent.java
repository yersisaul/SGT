package cfbd.co.sgt.service;

import java.util.UUID;

import cfbd.co.sgt.model.EventoNotificacion;

/**
 * Hito del proceso que avisa por correo a los roles configurados
 * (configuracion_notificacion). Se publica dentro de la transacción y el
 * correo sale solo tras el commit (CorreoNegocioListener).
 *
 * @param idRecurso Solicitud, Requerimiento o Usuario según el evento
 */
public record CorreoNegocioEvent(EventoNotificacion evento, UUID idRecurso) {
}
