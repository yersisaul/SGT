package cfbd.co.sgt.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Cuerpo (opcional) de POST /ordenes/{id}/cerrar. */
@Getter
@Setter
public class CerrarOrdenRequest {
    @Size(max = LimitesTexto.TEXTO_LARGO)
    private String comentario;
}
