package cfbd.co.sgt.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import cfbd.co.sgt.dto.response.ImpactoEliminacionResponse;
import cfbd.co.sgt.model.Estado;
import cfbd.co.sgt.model.Orden;
import cfbd.co.sgt.model.Requerimiento;
import cfbd.co.sgt.model.Solicitud;
import cfbd.co.sgt.model.Usuario;
import cfbd.co.sgt.repository.OrdenRepository;
import cfbd.co.sgt.repository.RequerimientoRepository;
import cfbd.co.sgt.repository.SolicitudRepository;
import lombok.RequiredArgsConstructor;

/**
 * Borrado lógico de Solicitudes, Requerimientos y OT (decisión 2026-11-12).
 *
 * Eliminar ya no se bloquea por historial: lo decide quien tiene el permiso
 * .delete. La fila se marca (eliminado_en, id_usuario_eliminado) y
 * {@code @SQLRestriction} la oculta de toda consulta JPA, así que el
 * historial, las aprobaciones y las asignaciones siguen intactos en la BD.
 *
 * Cascada: una Solicitud arrastra sus Requerimientos y OT (directas o vía
 * Requerimiento); un Requerimiento arrastra sus OT. Eliminar solo una OT
 * abierta devuelve su origen al punto de despacho para poder regenerarla.
 */
@Component
@RequiredArgsConstructor
public class BorradoLogicoService {

    private final SolicitudRepository solicitudRepository;
    private final RequerimientoRepository requerimientoRepository;
    private final OrdenRepository ordenRepository;
    private final RegistroHistorialService registro;
    private final EstadoResolver estados;

    public ImpactoEliminacionResponse impacto(Solicitud solicitud) {
        UUID id = solicitud.getId_solicitud();
        return impacto(requerimientoRepository.findBySolicitud(id),
                ordenRepository.findPorSolicitudDirectaOIndirecta(id));
    }

    public ImpactoEliminacionResponse impacto(Requerimiento requerimiento) {
        return impacto(List.of(), ordenRepository.findByRequerimiento(requerimiento.getId_requerimiento()));
    }

    public void eliminar(Solicitud solicitud, Usuario actor) {
        Instant ahora = Instant.now();
        UUID id = solicitud.getId_solicitud();
        for (Orden orden : ordenRepository.findPorSolicitudDirectaOIndirecta(id)) {
            marcar(orden, actor, ahora);
        }
        for (Requerimiento requerimiento : requerimientoRepository.findBySolicitud(id)) {
            marcar(requerimiento, actor, ahora);
        }
        solicitud.setEliminado_en(ahora);
        solicitud.setUsuario_eliminado(actor);
        solicitudRepository.save(solicitud);
    }

    public void eliminar(Requerimiento requerimiento, Usuario actor) {
        Instant ahora = Instant.now();
        for (Orden orden : ordenRepository.findByRequerimiento(requerimiento.getId_requerimiento())) {
            marcar(orden, actor, ahora);
        }
        marcar(requerimiento, actor, ahora);
    }

    /**
     * Elimina solo la OT. Si estaba abierta y su origen sigue "En progreso"
     * por ella, el origen vuelve atrás: la Solicitud a "Pendiente" (el
     * Despachador la vuelve a despachar) o el Requerimiento a "Aprobado" (la
     * OT se genera de nuevo manualmente) y su Solicitud a "En revisión".
     */
    public void eliminar(Orden orden, Usuario actor) {
        marcar(orden, actor, Instant.now());
        if (orden.getFecha_cierre() != null) {
            return;
        }
        String motivo = "Orden de trabajo " + orden.getNumeroOrden() + " eliminada";
        if (orden.getSolicitud() != null) {
            revertir(orden.getSolicitud(), EstadosNegocio.PENDIENTE, actor,
                    motivo + "; la Solicitud vuelve a Pendiente para su despacho.");
        }
        Requerimiento requerimiento = orden.getRequerimiento();
        if (requerimiento != null && EstadoResolver.es(requerimiento.getEstado(), EstadosNegocio.EN_PROGRESO)) {
            Estado anterior = requerimiento.getEstado();
            Estado aprobado = estados.porNombre(EstadosNegocio.APROBADO);
            requerimiento.setEstado(aprobado);
            requerimientoRepository.save(requerimiento);
            registro.requerimiento(requerimiento, actor, anterior, aprobado,
                    motivo + "; el Requerimiento vuelve a Aprobado para generar otra Orden.");
            if (requerimiento.getSolicitud() != null) {
                revertir(requerimiento.getSolicitud(), EstadosNegocio.EN_REVISION, actor,
                        motivo + "; la Solicitud vuelve a En revisión.");
            }
        }
    }

    private void revertir(Solicitud solicitud, String destino, Usuario actor, String comentario) {
        if (!EstadoResolver.es(solicitud.getEstado(), EstadosNegocio.EN_PROGRESO)) {
            return;
        }
        Estado anterior = solicitud.getEstado();
        Estado nuevo = estados.porNombre(destino);
        solicitud.setEstado(nuevo);
        solicitudRepository.save(solicitud);
        registro.solicitud(solicitud, actor, anterior, nuevo, comentario);
    }

    private void marcar(Orden orden, Usuario actor, Instant ahora) {
        orden.setEliminado_en(ahora);
        orden.setUsuario_eliminado(actor);
        ordenRepository.save(orden);
    }

    private void marcar(Requerimiento requerimiento, Usuario actor, Instant ahora) {
        requerimiento.setEliminado_en(ahora);
        requerimiento.setUsuario_eliminado(actor);
        requerimientoRepository.save(requerimiento);
    }

    private ImpactoEliminacionResponse impacto(List<Requerimiento> requerimientos, List<Orden> ordenes) {
        Map<UUID, Orden> unicas = new LinkedHashMap<>();
        ordenes.forEach(orden -> unicas.put(orden.getId_orden(), orden));
        return new ImpactoEliminacionResponse(
                requerimientos.stream().map(Requerimiento::getNumeroRequerimiento).toList(),
                unicas.values().stream().map(Orden::getNumeroOrden).toList(),
                unicas.values().stream().filter(o -> o.getFecha_cierre() == null).map(Orden::getNumeroOrden).toList());
    }
}
