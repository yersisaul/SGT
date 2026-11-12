package cfbd.co.sgt.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cfbd.co.sgt.dto.AuthResponse;
import cfbd.co.sgt.dto.CodigoRegistroRequest;
import cfbd.co.sgt.dto.CodigoRegistroResponse;
import cfbd.co.sgt.dto.LoginRequest;
import cfbd.co.sgt.dto.MessageResponse;
import cfbd.co.sgt.dto.RegistroClienteRequest;
import cfbd.co.sgt.dto.RegistroUsuarioRequest;
import cfbd.co.sgt.dto.RegistroUsuarioResponse;
import cfbd.co.sgt.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    // Público (formulario del sitio web). Siempre 202 con el mismo mensaje,
    // exista o no el email; la cuenta queda deshabilitada hasta que un
    // administrador la habilite (PATCH /api/usuarios/{id}/habilitacion).
    @PostMapping("/registro-cliente")
    public ResponseEntity<MessageResponse> registrarCliente(@Valid @RequestBody RegistroClienteRequest request) {
        authService.registrarCliente(request);
        return ResponseEntity.accepted().body(new MessageResponse(
                "Registro recibido. Un administrador habilitará tu cuenta después de verificar tu compra."));
    }

    // Públicos (registro desde el login del SGT). Paso 1: envía un código de
    // 6 dígitos al correo; no se guarda, viaja con un token firmado que vence
    // en REGISTRO_CODIGO_MINUTOS. Rate limit de /api/auth/** (AUTH_RATE_LIMIT_PER_MINUTE).
    @PostMapping("/registro/codigo")
    public ResponseEntity<CodigoRegistroResponse> enviarCodigoRegistro(@Valid @RequestBody CodigoRegistroRequest request) {
        return ResponseEntity.accepted().body(authService.enviarCodigoRegistro(request));
    }

    // Paso 2: token + código + datos. Dominio interno → cuenta activa;
    // externo → pendiente de aprobación por un administrador.
    @PostMapping("/registro")
    public ResponseEntity<RegistroUsuarioResponse> registrarUsuario(@Valid @RequestBody RegistroUsuarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registrarUsuario(request));
    }
}
