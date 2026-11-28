package cfbd.co.sgt.dto.response;

import lombok.Getter;
import lombok.Setter;
import java.util.UUID;
import java.time.Instant;

@Getter 
@Setter 
public class OrdenResponse {
    public UUID id_orden;
    /** Ejecutor de Operaciones responsable de la Orden (Orden.usuario). */
    private UUID id_usuario;
    /** Nombre del ejecutor (null mientras la OT está en cola). */
    private String nombre_ejecutor;
    private UUID id_estado;
    private UUID id_especialidad;
    private UUID id_solicitud;
    private UUID id_requerimiento;
    private String numeroOrden;
    /** Descripción de la Solicitud de origen (directa o vía RQ); si la OT no
     * tiene Solicitud, la del Requerimiento. Solo lectura, para identificar
     * la OT en el tablero y la tabla sin abrir el detalle. */
    private String descripcion;
    private Instant fecha_registro;
    private Instant fecha_cierre;
    private String url_adjunto;
    /** Adjunto de la Solicitud de origen (directa o vía RQ), servido por la OT. */
    private String url_adjunto_solicitud;
    /** Adjunto del Requerimiento de origen, servido por la OT. */
    private String url_adjunto_requerimiento;
}

