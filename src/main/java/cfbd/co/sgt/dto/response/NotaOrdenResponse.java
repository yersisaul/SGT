package cfbd.co.sgt.dto.response;

import java.time.Instant;
import java.util.UUID;

import lombok.Getter;
import lombok.Setter;

/** Nota de la bitácora de atención de una OT (GET /ordenes/{id}/notas). */
@Getter
@Setter
public class NotaOrdenResponse {
    private UUID id_nota_orden;
    private UUID id_orden;
    private UUID id_usuario;
    private String nombre_autor;
    private String texto;
    private Instant fecha;
}
