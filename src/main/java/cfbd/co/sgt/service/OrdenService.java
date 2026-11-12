package cfbd.co.sgt.service;

import cfbd.co.sgt.dto.request.NotaOrdenRequest;
import cfbd.co.sgt.dto.response.NotaOrdenResponse;
import cfbd.co.sgt.dto.request.CerrarOrdenRequest;
import cfbd.co.sgt.dto.request.OrdenRequest;
import cfbd.co.sgt.dto.response.OrdenResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public interface OrdenService {
    OrdenResponse crearOrden(OrdenRequest orden);
    OrdenResponse editarOrden(OrdenRequest orden, UUID id);
    List<OrdenResponse> listarOrdenes();
    Optional<OrdenResponse> buscarOrdenPorId(UUID id);
    Optional<OrdenResponse> buscarOrdenPorNumero(String numeroOrden);
    void eliminarOrden(UUID id);
    OrdenResponse cerrarOrden(UUID id, CerrarOrdenRequest request);

    OrdenResponse subirAdjunto(UUID id, MultipartFile file);
    String obtenerReferenciaAdjunto(UUID id);
    OrdenResponse eliminarAdjunto(UUID id);

    /** Bitácora de atención (observación 2026-11-12). */
    List<NotaOrdenResponse> listarNotas(UUID id);
    NotaOrdenResponse agregarNota(UUID id, NotaOrdenRequest request);

    /** Adjunto de la Solicitud (deSolicitud=true) o del Requerimiento de origen de la OT. */
    String obtenerReferenciaAdjuntoOrigen(UUID id, boolean deSolicitud);
}
