package cfbd.co.sgt.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cfbd.co.sgt.dto.CambioPasswordRequest;
import cfbd.co.sgt.dto.CodigoRegistroRequest;
import cfbd.co.sgt.dto.CodigoRegistroResponse;
import cfbd.co.sgt.dto.RecuperarPasswordRequest;
import cfbd.co.sgt.dto.MessageResponse;
import cfbd.co.sgt.service.CuentaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Cuenta propia del usuario autenticado. No usa un permiso de negocio: el
 * recurso es siempre la cuenta del JWT (nunca un id del cliente), así que
 * basta con estar autenticado. Bajo /api/auth/** para usar el rate limit de
 * autenticación (AUTH_RATE_LIMIT_PER_MINUTE) contra la prueba de contraseñas.
 */
@RestController
@RequestMapping("/api/auth/password")
@RequiredArgsConstructor
public class CuentaController {

    private final CuentaService cuentaService;

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/codigo")
    public ResponseEntity<CodigoRegistroResponse> enviarCodigo() {
        return ResponseEntity.accepted().body(cuentaService.enviarCodigoCambioPassword());
    }

    @PreAuthorize("isAuthenticated()")
    @PutMapping
    public MessageResponse cambiar(@Valid @RequestBody CambioPasswordRequest request) {
        cuentaService.cambiarPassword(request);
        return new MessageResponse("Tu contraseña se cambió correctamente.");
    }

    // Públicos ("Olvidé mi contraseña" desde el login; permitAll en SecurityConfig).
    // Paso 1: misma respuesta exista o no la cuenta.
    @PostMapping("/recuperar/codigo")
    public ResponseEntity<CodigoRegistroResponse> enviarCodigoRecuperacion(@Valid @RequestBody CodigoRegistroRequest request) {
        return ResponseEntity.accepted().body(cuentaService.enviarCodigoRecuperacion(request));
    }

    // Paso 2: token + código + contraseña nueva.
    @PostMapping("/recuperar")
    public MessageResponse recuperar(@Valid @RequestBody RecuperarPasswordRequest request) {
        cuentaService.recuperarPassword(request);
        return new MessageResponse("Tu contraseña se restableció. Ya puedes iniciar sesión.");
    }
}
