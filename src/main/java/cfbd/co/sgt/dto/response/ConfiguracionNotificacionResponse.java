package cfbd.co.sgt.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Destinatarios de cada hito y el catálogo de roles para elegir (así la
 * pantalla no depende del permiso rol.read).
 */
public record ConfiguracionNotificacionResponse(List<Evento> eventos, List<RolResumen> roles_disponibles) {

    public record Evento(String evento, String etiqueta, String descripcion, List<RolResumen> roles,
                         Instant fecha_modificacion, String modificado_por) {
    }

    public record RolResumen(UUID id_rol, String nombre) {
    }
}
