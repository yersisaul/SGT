package cfbd.co.sgt.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cfbd.co.sgt.dto.request.ConfiguracionNotificacionRequest;
import cfbd.co.sgt.dto.response.ConfiguracionNotificacionResponse;
import cfbd.co.sgt.service.ConfiguracionNotificacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Destinatarios de los correos por hito, en la misma pantalla que los SLA
 * ("Configuraciones"): por eso usa los permisos sla.read / sla.update.
 */
@RestController
@RequestMapping("/api/configuracion/notificaciones")
@RequiredArgsConstructor
public class ConfiguracionNotificacionController {

    private final ConfiguracionNotificacionService configuracionNotificacionService;

    @PreAuthorize("hasAuthority('sla.read')")
    @GetMapping
    public ConfiguracionNotificacionResponse listar() {
        return configuracionNotificacionService.listar();
    }

    @PreAuthorize("hasAuthority('sla.update')")
    @PutMapping
    public ConfiguracionNotificacionResponse actualizar(@Valid @RequestBody ConfiguracionNotificacionRequest request) {
        return configuracionNotificacionService.actualizar(request);
    }
}
