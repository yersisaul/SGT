package cfbd.co.sgt.service.impl;

import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cfbd.co.sgt.dto.request.ConfiguracionNotificacionRequest;
import cfbd.co.sgt.dto.response.ConfiguracionNotificacionResponse;
import cfbd.co.sgt.dto.response.ConfiguracionNotificacionResponse.RolResumen;
import cfbd.co.sgt.exception.ResourceNotFoundException;
import cfbd.co.sgt.model.ConfiguracionNotificacion;
import cfbd.co.sgt.model.EventoNotificacion;
import cfbd.co.sgt.model.Rol;
import cfbd.co.sgt.model.Usuario;
import cfbd.co.sgt.repository.ConfiguracionNotificacionRepository;
import cfbd.co.sgt.repository.RolRepository;
import cfbd.co.sgt.repository.UsuarioRepository;
import cfbd.co.sgt.security.UsuarioActualProvider;
import cfbd.co.sgt.service.ConfiguracionNotificacionService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ConfiguracionNotificacionServiceImpl implements ConfiguracionNotificacionService {

    private static final Logger log = LoggerFactory.getLogger(ConfiguracionNotificacionServiceImpl.class);
    private static final Comparator<Rol> POR_NOMBRE = Comparator.comparing(Rol::getNombre, String.CASE_INSENSITIVE_ORDER);

    private final ConfiguracionNotificacionRepository repository;
    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioActualProvider usuarioActual;

    @Override
    @Transactional
    public void inicializar() {
        for (EventoNotificacion evento : EventoNotificacion.values()) {
            if (repository.findByEvento(evento).isPresent()) {
                continue;
            }
            ConfiguracionNotificacion nueva = new ConfiguracionNotificacion();
            nueva.setEvento(evento);
            // Solo los roles por defecto que existen ("Jefatura" en Coolify,
            // "Administrador" en local).
            evento.rolesPorDefecto().stream().map(rolRepository::findByNombre).flatMap(Optional::stream)
                    .forEach(nueva.getRoles()::add);
            repository.save(nueva);
            log.info("DataSeeder: creando destinatarios de {} = {}.", evento,
                    nueva.getRoles().stream().map(Rol::getNombre).toList());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ConfiguracionNotificacionResponse listar() {
        Map<EventoNotificacion, ConfiguracionNotificacion> filas = new EnumMap<>(EventoNotificacion.class);
        repository.findAll().forEach(fila -> filas.put(fila.getEvento(), fila));
        List<ConfiguracionNotificacionResponse.Evento> eventos = Arrays.stream(EventoNotificacion.values())
                .map(evento -> toEvento(evento, filas.get(evento))).toList();
        List<RolResumen> roles = rolRepository.findAll().stream().sorted(POR_NOMBRE).map(this::toRol).toList();
        return new ConfiguracionNotificacionResponse(eventos, roles);
    }

    @Override
    @Transactional
    public ConfiguracionNotificacionResponse actualizar(ConfiguracionNotificacionRequest request) {
        Usuario actor = usuarioActual.obtener();
        Instant ahora = Instant.now();
        for (ConfiguracionNotificacionRequest.Destinatarios destinatarios : request.getEventos()) {
            Set<UUID> ids = new HashSet<>(destinatarios.getId_roles());
            List<Rol> roles = rolRepository.findAllById(ids);
            if (roles.size() != ids.size()) {
                throw new ResourceNotFoundException("Uno o más roles no existen.");
            }
            ConfiguracionNotificacion fila = repository.findByEvento(destinatarios.getEvento()).orElseGet(() -> {
                ConfiguracionNotificacion nueva = new ConfiguracionNotificacion();
                nueva.setEvento(destinatarios.getEvento());
                return nueva;
            });
            Set<UUID> actuales = new HashSet<>(fila.getRoles().stream().map(Rol::getId_rol).toList());
            if (fila.getId_configuracion_notificacion() != null && actuales.equals(ids)) {
                continue;
            }
            log.info("Destinatarios de {} cambian a {}.", destinatarios.getEvento(),
                    roles.stream().map(Rol::getNombre).toList());
            fila.getRoles().clear();
            fila.getRoles().addAll(roles);
            fila.setFecha_modificacion(ahora);
            fila.setUsuario_modificacion(actor);
            repository.save(fila);
        }
        return listar();
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> correosDestinatarios(EventoNotificacion evento) {
        List<UUID> idsRol = repository.findByEvento(evento)
                .map(fila -> fila.getRoles().stream().map(Rol::getId_rol).toList())
                .orElse(List.of());
        if (idsRol.isEmpty()) {
            return List.of();
        }
        return usuarioRepository.findHabilitadosPorRoles(idsRol).stream().map(Usuario::getEmail).toList();
    }

    @Override
    @Transactional
    public void quitarRol(UUID idRol) {
        repository.findByRol(idRol).forEach(fila -> fila.getRoles().removeIf(rol -> rol.getId_rol().equals(idRol)));
    }

    private ConfiguracionNotificacionResponse.Evento toEvento(EventoNotificacion evento, ConfiguracionNotificacion fila) {
        if (fila == null) {
            return new ConfiguracionNotificacionResponse.Evento(evento.name(), evento.etiqueta(), evento.descripcion(),
                    List.of(), null, null);
        }
        Usuario usuario = fila.getUsuario_modificacion();
        String modificadoPor = usuario == null ? null : (usuario.getNombres() + " " + usuario.getApellidos()).trim();
        List<RolResumen> roles = fila.getRoles().stream().sorted(POR_NOMBRE).map(this::toRol).toList();
        return new ConfiguracionNotificacionResponse.Evento(evento.name(), evento.etiqueta(), evento.descripcion(),
                roles, fila.getFecha_modificacion(), modificadoPor);
    }

    private RolResumen toRol(Rol rol) {
        return new RolResumen(rol.getId_rol(), rol.getNombre());
    }
}
