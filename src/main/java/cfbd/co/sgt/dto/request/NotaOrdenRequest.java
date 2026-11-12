package cfbd.co.sgt.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Cuerpo de POST /ordenes/{id}/notas: detalle de la atención. */
@Getter
@Setter
public class NotaOrdenRequest {
    @NotBlank(message = "Escriba el detalle de la atención.")
    @Size(max = LimitesTexto.TEXTO_LARGO)
    private String texto;
}
