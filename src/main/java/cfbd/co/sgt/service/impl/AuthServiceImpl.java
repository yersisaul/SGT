package cfbd.co.sgt.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cfbd.co.sgt.dto.AuthResponse;
import cfbd.co.sgt.dto.CodigoRegistroRequest;
import cfbd.co.sgt.dto.CodigoRegistroResponse;
import cfbd.co.sgt.dto.LoginRequest;
import cfbd.co.sgt.dto.LoginResponse;
import cfbd.co.sgt.dto.RegistroClienteRequest;
import cfbd.co.sgt.dto.RegistroUsuarioRequest;
import cfbd.co.sgt.dto.RegistroUsuarioResponse;
import cfbd.co.sgt.exception.DuplicateResourceException;
import cfbd.co.sgt.model.EventoNotificacion;
import cfbd.co.sgt.model.Rol;
import cfbd.co.sgt.model.Usuario;
import cfbd.co.sgt.repository.RolRepository;
import cfbd.co.sgt.repository.UsuarioRepository;
import cfbd.co.sgt.security.CodigoVerificacionService;
import cfbd.co.sgt.security.CodigoVerificacionService.Proposito;
import cfbd.co.sgt.security.JwtService;
import cfbd.co.sgt.security.Permisos;
import cfbd.co.sgt.service.AuthService;
import cfbd.co.sgt.service.CorreoNegocioEvent;
import cfbd.co.sgt.service.CorreoService;
import cfbd.co.sgt.service.EmailNormalizador;

@Service
public class AuthServiceImpl implements AuthService {

    /** Rol que recibe todo auto-registro desde el sitio web; nunca lo elige el cliente. */
    private static final String ROL_REGISTRO_PUBLICO = "Cliente";
    /** Rol de quien se registra desde el login con un correo de la organización (decisión 2026-11-12). */
    private static final String ROL_REGISTRO_INTERNO = "Operaciones";

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CodigoVerificacionService codigoVerificacion;
    private final CorreoService correoService;
    private final ApplicationEventPublisher eventos;
    /** Dominio cuyos correos se registran sin aprobación (REGISTRO_DOMINIO_INTERNO), en minúsculas y sin "@". */
    private final String dominioInterno;

    public AuthServiceImpl(UsuarioRepository usuarioRepository, RolRepository rolRepository,
                           PasswordEncoder passwordEncoder, JwtService jwtService,
                           CodigoVerificacionService codigoVerificacion, CorreoService correoService,
                           ApplicationEventPublisher eventos,
                           @Value("${app.registro.dominio-interno:cfbd.co}") String dominioInterno) {
        this.usuarioRepository = usuarioRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.codigoVerificacion = codigoVerificacion;
        this.correoService = correoService;
        this.eventos = eventos;
        this.dominioInterno = dominioInterno.trim().toLowerCase(Locale.ROOT).replaceFirst("^@", "");
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        // Mismo mensaje para email inexistente y password incorrecta:
        // evita revelar si un email está registrado (enumeration).
        Usuario usuario = usuarioRepository.findByEmail(EmailNormalizador.normalizar(request.email()))
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));

        if (!passwordEncoder.matches(request.password(), usuario.getPassword_hash())) {
            throw new BadCredentialsException("Credenciales inválidas");
        }

        // Solo se informa después de validar la contraseña: así no revela
        // qué emails están registrados.
        if (!usuario.isHabilitado()) {
            throw new DisabledException(
                    "Tu cuenta está a la espera de aprobación. Comunícate con el Administrador.");
        }

        List<String> permisos = Stream.concat(
                        usuario.getRol().getRolPermisos().stream().map(rp -> rp.getPermiso().getCodigo()),
                        Permisos.LECTURA_BASE.stream())
                .distinct()
                .toList();

        String accessToken = jwtService.generarToken(
                usuario.getId_usuario(), usuario.getEmail(), usuario.getRol().getNombre(), permisos);

        LoginResponse loginResponse = new LoginResponse(
                usuario.getId_usuario(),
                usuario.getEmail(),
                usuario.getNombres(),
                usuario.getApellidos(),
                usuario.getRol().getNombre());

        return new AuthResponse(accessToken, null, loginResponse);
    }

    @Override
    @Transactional
    public void registrarCliente(RegistroClienteRequest request) {
        String email = EmailNormalizador.normalizar(request.email());
        // El hash se calcula siempre, antes de la verificación, para que un
        // email ya registrado no responda más rápido que uno nuevo.
        String passwordHash = passwordEncoder.encode(request.password());

        // Email ya registrado: misma respuesta que un registro nuevo (no se
        // revela qué emails existen) y la cuenta existente no se toca.
        if (usuarioRepository.existsByEmail(email)) {
            return;
        }

        Rol rolCliente = rolRepository.findByNombre(ROL_REGISTRO_PUBLICO)
                .orElseThrow(() -> new IllegalStateException("No existe el rol " + ROL_REGISTRO_PUBLICO));

        Usuario creado = usuarioRepository.save(Usuario.builder()
                .email(email)
                .nombres(request.nombres().trim())
                .apellidos(request.apellidos().trim())
                .rol(rolCliente)
                .password_hash(passwordHash)
                .habilitado(false)
                .build());
        eventos.publishEvent(new CorreoNegocioEvent(EventoNotificacion.REGISTRO_USUARIO, creado.getId_usuario()));
    }

    @Override
    public CodigoRegistroResponse enviarCodigoRegistro(CodigoRegistroRequest request) {
        String email = EmailNormalizador.normalizar(request.email());
        // Se envía aunque el email ya tenga cuenta: responder distinto
        // revelaría qué correos están registrados. Eso se informa en el paso
        // 2, cuando ya se probó que el correo es de quien lo usa.
        CodigoVerificacionService.Emision emision = codigoVerificacion.emitir(email, Proposito.REGISTRO);
        long minutos = Math.max(1, emision.vigenciaSegundos() / 60);
        correoService.enviarAhora(email, "Tu código de verificación: " + emision.codigo(), "codigo-verificacion",
                Map.of("codigo", emision.codigo(), "minutos", minutos));
        return new CodigoRegistroResponse(emision.token(), emision.vigenciaSegundos(),
                "Enviamos un código de verificación a " + email + ". Vence en " + minutos + " minutos.");
    }

    @Override
    @Transactional
    public RegistroUsuarioResponse registrarUsuario(RegistroUsuarioRequest request) {
        String email = codigoVerificacion.verificar(request.token_verificacion(), request.codigo(), Proposito.REGISTRO);
        if (usuarioRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Este correo ya tiene una cuenta. Inicia sesión con él.");
        }
        boolean interno = email.endsWith("@" + dominioInterno);
        String nombreRol = interno ? ROL_REGISTRO_INTERNO : ROL_REGISTRO_PUBLICO;
        Rol rol = rolRepository.findByNombre(nombreRol)
                .orElseThrow(() -> new IllegalStateException("No existe el rol " + nombreRol));

        Usuario creado = usuarioRepository.save(Usuario.builder()
                .email(email)
                .nombres(request.nombres().trim())
                .apellidos(request.apellidos().trim())
                .rol(rol)
                .password_hash(passwordEncoder.encode(request.password()))
                .habilitado(interno)
                .build());
        eventos.publishEvent(new CorreoNegocioEvent(EventoNotificacion.REGISTRO_USUARIO, creado.getId_usuario()));

        return interno
                ? new RegistroUsuarioResponse(RegistroUsuarioResponse.ACTIVA, email,
                        "Tu cuenta está lista. Ya puedes iniciar sesión.")
                : new RegistroUsuarioResponse(RegistroUsuarioResponse.PENDIENTE_APROBACION, email,
                        "Tu cuenta está a la espera de aprobación. Comunícate con el Administrador.");
    }
}
