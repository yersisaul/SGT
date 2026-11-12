package cfbd.co.sgt.dto.request;

import java.util.List;
import java.util.UUID;

import cfbd.co.sgt.model.EventoNotificacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Cuerpo de PUT /api/configuracion/notificaciones: solo cambian los eventos enviados. */
@Getter
@Setter
public class ConfiguracionNotificacionRequest {

    @NotEmpty
    @Valid
    private List<Destinatarios> eventos;

    @Getter
    @Setter
    public static class Destinatarios {
        @NotNull
        private EventoNotificacion evento;
        /** Lista vacía = nadie recibe el correo de este evento. */
        @NotNull
        @Size(max = 50)
        private List<@NotNull UUID> id_roles;
    }
}
