package cfbd.co.sgt.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DerivacionRequest {
    private UUID id_solicitud;
    private UUID id_usuario_destino;
    @Size(max = LimitesTexto.TEXTO_LARGO)
    private String motivo;
    @Size(max = LimitesTexto.TEXTO_LARGO)
    private String observacion;
}
