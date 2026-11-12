package cfbd.co.sgt.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cfbd.co.sgt.dto.response.ImpactoEliminacionResponse;
import cfbd.co.sgt.dto.request.GenerarOrdenRequest;
import cfbd.co.sgt.dto.request.GenerarRequerimientoRequest;
import cfbd.co.sgt.dto.request.SolicitudRequest;
import cfbd.co.sgt.dto.response.OrdenResponse;
import cfbd.co.sgt.dto.response.RequerimientoResponse;
import cfbd.co.sgt.dto.response.ResumenEstadosResponse;
import cfbd.co.sgt.dto.response.SolicitudResponse;
import cfbd.co.sgt.service.ExportacionService;
import cfbd.co.sgt.exception.ResourceNotFoundException;
import cfbd.co.sgt.service.SolicitudService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/solicitudes")
@RequiredArgsConstructor
public class SolicitudController {

    private final SolicitudService solicitudService;
    private final ExportacionService exportacionService;

    @PreAuthorize("hasAuthority('solicitud.read')")
    @GetMapping
    public List<SolicitudResponse> getAllSolicitudes() {
        return solicitudService.listarSolicitudes();
    }

    // Descarga CSV de lo que el actor ve en el listado (observación 2026-10-19).
    @PreAuthorize("hasAuthority('solicitud.read')")
    @GetMapping("/exportar")
    public ResponseEntity<String> exportar() {
        return CsvDescarga.de("solicitudes", exportacionService.exportarSolicitudes());
    }

    @PreAuthorize("hasAuthority('solicitud.read')")
    @GetMapping("/resumen-estados")
    public ResumenEstadosResponse getResumenPorEstado() {
        return solicitudService.obtenerResumenPorEstado();
    }

    @PreAuthorize("hasAuthority('solicitud.read')")
    @GetMapping("/{id}")
    public ResponseEntity<SolicitudResponse> getSolicitudById(@PathVariable UUID id) {
        SolicitudResponse solicitud = solicitudService.buscarSolicitudPorId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud not found"));
        return ResponseEntity.status(HttpStatus.OK).body(solicitud);
    }

    @PreAuthorize("hasAuthority('solicitud.create')")
    @PostMapping
    public ResponseEntity<SolicitudResponse> createSolicitud(@Valid @RequestBody SolicitudRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(solicitudService.crearSolicitud(request));
    }

    @PreAuthorize("hasAuthority('solicitud.update')")
    @PutMapping("/{id}")
    public ResponseEntity<SolicitudResponse> updateSolicitud(@Valid @RequestBody SolicitudRequest request,
                                                              @PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.OK).body(solicitudService.editarSolicitud(request, id));
    }

    // Lo que arrastraría el borrado lógico en cascada (RQ y OT derivados).
    @PreAuthorize("hasAuthority('solicitud.delete')")
    @GetMapping("/{id}/impacto-eliminacion")
    public ImpactoEliminacionResponse getImpactoEliminacion(@PathVariable UUID id) {
        return solicitudService.impactoEliminacion(id);
    }

    @PreAuthorize("hasAuthority('solicitud.delete')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSolicitud(@PathVariable UUID id) {
        solicitudService.eliminarSolicitud(id);
        return ResponseEntity.noContent().build();
    }

    // Generar una Orden de Trabajo directamente desde una Solicitud "bajo
    // contrato". Permiso de negocio distinto de solicitud.update/orden.create
    // evita que el CRUD genérico de Orden permita saltarse
    // el flujo de clasificación del Despachador.
    @PreAuthorize("hasAuthority('solicitud.generar_orden')")
    @PostMapping("/{id}/generar-orden")
    public ResponseEntity<OrdenResponse> generarOrdenDesdeSolicitud(
            @PathVariable UUID id,
            @Valid @RequestBody GenerarOrdenRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(solicitudService.generarOrdenDesdeSolicitud(id, request));
    }

    // Generar un Requerimiento desde una Solicitud "fuera de contrato".
    // Permiso de negocio propio (mismo criterio que solicitud.generar_orden):
    // ambos son las dos ramas de la misma decisión de clasificación del Despachador.
    @PreAuthorize("hasAuthority('solicitud.generar_requerimiento')")
    @PostMapping("/{id}/generar-requerimiento")
    public ResponseEntity<RequerimientoResponse> generarRequerimientoDesdeSolicitud(
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) GenerarRequerimientoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(solicitudService.generarRequerimientoDesdeSolicitud(id, request));
    }
}
