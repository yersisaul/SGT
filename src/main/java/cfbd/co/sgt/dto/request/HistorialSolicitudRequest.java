package cfbd.co.sgt.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class HistorialSolicitudRequest {
    private UUID id_solicitud;
    private UUID id_estado_anterior;
    private UUID id_estado_nuevo;
    @Size(max = LimitesTexto.TEXTO_LARGO)
    private String comentario;
}
