package cfbd.co.sgt.mapper;

import org.springframework.stereotype.Component;

import cfbd.co.sgt.dto.response.OrdenResponse;
import cfbd.co.sgt.model.Orden;
import cfbd.co.sgt.model.Requerimiento;
import cfbd.co.sgt.model.Solicitud;
import cfbd.co.sgt.model.Usuario;

/** Orden → OrdenResponse. Antes estaba copiado en tres servicios. */
@Component
public class OrdenMapper {

    public OrdenResponse toResponse(Orden orden) {
        OrdenResponse response = new OrdenResponse();
        response.setId_orden(orden.getId_orden());
        Usuario ejecutor = orden.getUsuario();
        response.setId_usuario(ejecutor != null ? ejecutor.getId_usuario() : null);
        response.setNombre_ejecutor(ejecutor != null
                ? (ejecutor.getNombres() + " " + ejecutor.getApellidos()).trim() : null);
        response.setId_especialidad(orden.getEspecialidad().getId_especialidad());
        response.setId_estado(orden.getEstado().getId_estado());
        response.setId_requerimiento(orden.getRequerimiento() != null ? orden.getRequerimiento().getId_requerimiento() : null);
        response.setId_solicitud(orden.getSolicitud() != null ? orden.getSolicitud().getId_solicitud() : null);
        response.setNumeroOrden(orden.getNumeroOrden());
        response.setFecha_registro(orden.getFecha_registro());
        response.setFecha_cierre(orden.getFecha_cierre());
        response.setUrl_adjunto(orden.getUrl_adjunto() != null
                ? "/api/archivos/ordenes/" + orden.getId_orden() : null);
        // Adjuntos del origen servidos a través de la OT (observación
        // 2026-11-12): Operaciones no tiene que buscarlos en Solicitudes.
        Solicitud origen = solicitudDeOrigen(orden);
        response.setUrl_adjunto_solicitud(origen != null && origen.getUrl_adjunto() != null
                ? "/api/archivos/ordenes/" + orden.getId_orden() + "/adjunto-solicitud" : null);
        Requerimiento requerimiento = orden.getRequerimiento();
        response.setDescripcion(origen != null ? origen.getDescripcion()
                : requerimiento != null ? requerimiento.getDescripcion() : null);
        response.setUrl_adjunto_requerimiento(requerimiento != null && requerimiento.getUrl_adjunto() != null
                ? "/api/archivos/ordenes/" + orden.getId_orden() + "/adjunto-requerimiento" : null);
        return response;
    }

    /** Solicitud que originó la OT: directa (bajo contrato) o vía su Requerimiento. */
    public static Solicitud solicitudDeOrigen(Orden orden) {
        if (orden.getSolicitud() != null) {
            return orden.getSolicitud();
        }
        return orden.getRequerimiento() != null ? orden.getRequerimiento().getSolicitud() : null;
    }
}
