package cfbd.co.sgt.service.impl;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import cfbd.co.sgt.dto.CambioPasswordRequest;
import cfbd.co.sgt.dto.CodigoRegistroRequest;
import cfbd.co.sgt.dto.CodigoRegistroResponse;
import cfbd.co.sgt.dto.RecuperarPasswordRequest;
import cfbd.co.sgt.model.Usuario;
import cfbd.co.sgt.repository.UsuarioRepository;
import cfbd.co.sgt.security.CodigoVerificacionService;
import cfbd.co.sgt.security.CodigoVerificacionService.Proposito;
import cfbd.co.sgt.security.UsuarioActualProvider;
import cfbd.co.sgt.service.CorreoService;
import cfbd.co.sgt.service.CuentaService;
import cfbd.co.sgt.service.EmailNormalizador;

@Service
public class CuentaServiceImpl implements CuentaService {

    private static final Logger log = LoggerFactory.getLogger(CuentaServiceImpl.class);
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final UsuarioActualProvider usuarioActual;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final CodigoVerificacionService codigoVerificacion;
    private final CorreoService correoService;
    private final ZoneId zona;

    public CuentaServiceImpl(UsuarioActualProvider usuarioActual, UsuarioRepository usuarioRepository,
                             PasswordEncoder passwordEncoder, CodigoVerificacionService codigoVerificacion,
                             CorreoService correoService,
                             @Value("${app.kpi.zona-horaria:America/Lima}") String zonaHoraria) {
        this.usuarioActual = usuarioActual;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.codigoVerificacion = codigoVerificacion;
        this.correoService = correoService;
        this.zona = ZoneId.of(zonaHoraria);
    }

    @Override
    public CodigoRegistroResponse enviarCodigoCambioPassword() {
        // El destino es siempre el correo de la cuenta autenticada, nunca uno enviado por el cliente.
        String email = usuarioActual.obtener().getEmail();
        CodigoVerificacionService.Emision emision = codigoVerificacion.emitir(email, Proposito.CAMBIO_PASSWORD);
        long minutos = Math.max(1, emision.vigenciaSegundos() / 60);
        correoService.enviarAhora(email, "Código para cambiar tu contraseña: " + emision.codigo(),
                "codigo-verificacion", Map.of("codigo", emision.codigo(), "minutos", minutos,
                        "motivo", "Cambio de contraseña en el Sistema de Gestión de Tickets",
                        "instruccion", "Ingresa este código para confirmar que eres tú y elegir tu nueva contraseña.",
                        "advertencia", "Si no pediste cambiar tu contraseña, ignora este correo: sin este código no se puede cambiar."));
        return new CodigoRegistroResponse(emision.token(), emision.vigenciaSegundos(),
                "Enviamos un código a " + email + ". Vence en " + minutos + " minutos.");
    }

    @Override
    @Transactional
    public void cambiarPassword(CambioPasswordRequest request) {
        Usuario usuario = usuarioActual.obtener();
        switch (request.metodo()) {
            case PASSWORD_ACTUAL -> {
                if (request.password_actual() == null || request.password_actual().isEmpty()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa tu contraseña actual.");
                }
                if (!passwordEncoder.matches(request.password_actual(), usuario.getPassword_hash())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no es correcta.");
                }
            }
            case CODIGO -> {
                if (request.token_verificacion() == null || request.codigo() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Solicita un código e ingrésalo.");
                }
                String email = codigoVerificacion.verificar(request.token_verificacion(), request.codigo(),
                        Proposito.CAMBIO_PASSWORD);
                // Un código emitido para otra cuenta no sirve aunque sea válido.
                if (!email.equals(usuario.getEmail())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "El código es incorrecto o ya venció. Solicita uno nuevo.");
                }
            }
        }
        if (passwordEncoder.matches(request.password_nueva(), usuario.getPassword_hash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La contraseña nueva debe ser distinta de la actual.");
        }
        guardarYAvisar(usuario, request.password_nueva());
        log.info("Contraseña cambiada por el propio usuario (método {}).", request.metodo());
    }

    @Override
    public CodigoRegistroResponse enviarCodigoRecuperacion(CodigoRegistroRequest request) {
        String email = EmailNormalizador.normalizar(request.email());
        // Sin correo el código nunca llegaría; se responde igual para cualquier email.
        if (!correoService.correoHabilitado()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El envío de correos no está disponible. Comunícate con el Administrador.");
        }
        // El token se emite siempre y el correo sale en segundo plano solo si
        // la cuenta existe: misma respuesta y mismo tiempo en ambos casos, así
        // no se puede averiguar qué correos están registrados.
        CodigoVerificacionService.Emision emision = codigoVerificacion.emitir(email, Proposito.RECUPERAR_PASSWORD);
        long minutos = Math.max(1, emision.vigenciaSegundos() / 60);
        if (usuarioRepository.existsByEmail(email)) {
            correoService.enviar(List.of(email), "Código para restablecer tu contraseña: " + emision.codigo(),
                    "codigo-verificacion", Map.of("codigo", emision.codigo(), "minutos", minutos,
                            "motivo", "Restablecer contraseña del Sistema de Gestión de Tickets",
                            "instruccion", "Ingresa este código en la pantalla \"Olvidé mi contraseña\" para elegir una nueva.",
                            "advertencia", "Si no pediste restablecer tu contraseña, ignora este correo: sin este código no se puede cambiar."));
        }
        return new CodigoRegistroResponse(emision.token(), emision.vigenciaSegundos(),
                "Si " + email + " tiene una cuenta, recibirás un código que vence en " + minutos + " minutos.");
    }

    @Override
    @Transactional
    public void recuperarPassword(RecuperarPasswordRequest request) {
        String email = codigoVerificacion.verificar(request.token_verificacion(), request.codigo(),
                Proposito.RECUPERAR_PASSWORD);
        // Sin cuenta, el mismo error que un código incorrecto (no se revela nada).
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "El código es incorrecto o ya venció. Solicita uno nuevo."));
        guardarYAvisar(usuario, request.password_nueva());
        log.info("Contraseña restablecida con código de recuperación.");
    }

    private void guardarYAvisar(Usuario usuario, String passwordNueva) {
        usuario.setPassword_hash(passwordEncoder.encode(passwordNueva));
        usuarioRepository.save(usuario);
        // Aviso al titular: si no fue él, se entera de inmediato (asíncrono, no bloquea).
        correoService.enviar(List.of(usuario.getEmail()), "Tu contraseña del SGT fue cambiada", "password-cambiada",
                Map.of("nombre", usuario.getNombres() == null ? "" : usuario.getNombres(),
                        "fecha", FORMATO_FECHA.format(Instant.now().atZone(zona))));
    }
}
