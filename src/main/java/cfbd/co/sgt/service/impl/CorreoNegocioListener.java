package cfbd.co.sgt.service.impl;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import cfbd.co.sgt.model.Requerimiento;
import cfbd.co.sgt.model.Solicitud;
import cfbd.co.sgt.model.Usuario;
import cfbd.co.sgt.repository.RequerimientoRepository;
import cfbd.co.sgt.repository.SolicitudRepository;
import cfbd.co.sgt.repository.UsuarioRepository;
import cfbd.co.sgt.service.ConfiguracionNotificacionService;
import cfbd.co.sgt.service.CorreoNegocioEvent;
import cfbd.co.sgt.service.CorreoService;

/**
 * Correos de los hitos configurables (mejora 2026-11-12): nuevo usuario,
 * nueva Solicitud y Requerimiento por aprobar, a los usuarios habilitados de
 * los roles elegidos en "Configuraciones". Solo tras el commit, para no avisar
 * algo que luego se revierte.
 */
@Component
public class CorreoNegocioListener {

    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ConfiguracionNotificacionService configuracionNotificacion;
    private final SolicitudRepository solicitudRepository;
    private final RequerimientoRepository requerimientoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CorreoService correoService;
    private final ZoneId zona;

    public CorreoNegocioListener(ConfiguracionNotificacionService configuracionNotificacion,
                                 SolicitudRepository solicitudRepository,
                                 RequerimientoRepository requerimientoRepository,
                                 UsuarioRepository usuarioRepository, CorreoService correoService,
                                 @Value("${app.kpi.zona-horaria:America/Lima}") String zonaHoraria) {
        this.configuracionNotificacion = configuracionNotificacion;
        this.solicitudRepository = solicitudRepository;
        this.requerimientoRepository = requerimientoRepository;
        this.usuarioRepository = usuarioRepository;
        this.correoService = correoService;
        this.zona = ZoneId.of(zonaHoraria);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void alConfirmar(CorreoNegocioEvent evento) {
        List<String> destinatarios = configuracionNotificacion.correosDestinatarios(evento.evento());
        if (destinatarios.isEmpty()) {
            return;
        }
        switch (evento.evento()) {
            case NUEVA_SOLICITUD -> solicitudRepository.findById(evento.idRecurso())
                    .ifPresent(solicitud -> correoService.enviar(destinatarios,
                            "Nueva solicitud " + solicitud.getNumeroSolicitud() + " por revisar",
                            "solicitud-nueva", variables(solicitud)));
            case REQUERIMIENTO_POR_APROBAR -> requerimientoRepository.findById(evento.idRecurso())
                    .ifPresent(requerimiento -> correoService.enviar(destinatarios,
                            "Requerimiento " + requerimiento.getNumeroRequerimiento() + " por aprobar",
                            "requerimiento-por-aprobar", variables(requerimiento)));
            case REGISTRO_USUARIO -> usuarioRepository.findById(evento.idRecurso())
                    .ifPresent(usuario -> correoService.enviar(destinatarios,
                            usuario.isHabilitado()
                                    ? "Nuevo usuario registrado: " + nombre(usuario)
                                    : "Cuenta por aprobar: " + nombre(usuario),
                            "usuario-registrado", variables(usuario)));
        }
    }

    private Map<String, Object> variables(Solicitud solicitud) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("numero", solicitud.getNumeroSolicitud());
        variables.put("prioridad", solicitud.getPrioridad());
        variables.put("especialidad", solicitud.getEspecialidad() == null ? null : solicitud.getEspecialidad().getNombre());
        variables.put("activo", solicitud.getActivo() == null ? null : solicitud.getActivo().getNombre());
        variables.put("solicitante", solicitud.getUsuario() == null ? null : nombre(solicitud.getUsuario()));
        variables.put("fechaRegistro", fecha(solicitud.getFecha_registro()));
        variables.put("descripcion", solicitud.getDescripcion());
        return variables;
    }

    private Map<String, Object> variables(Requerimiento requerimiento) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("numero", requerimiento.getNumeroRequerimiento());
        variables.put("especialidad", requerimiento.getEspecialidad() == null ? null : requerimiento.getEspecialidad().getNombre());
        variables.put("creadoPor", requerimiento.getUsuario() == null ? null : nombre(requerimiento.getUsuario()));
        Solicitud origen = requerimiento.getSolicitud();
        variables.put("origen", origen == null ? null : "Solicitud " + origen.getNumeroSolicitud());
        variables.put("prioridad", origen == null ? null : origen.getPrioridad());
        variables.put("fechaRegistro", fecha(requerimiento.getFecha_registro()));
        variables.put("descripcion", requerimiento.getDescripcion());
        return variables;
    }

    private Map<String, Object> variables(Usuario usuario) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("nombre", nombre(usuario));
        variables.put("email", usuario.getEmail());
        variables.put("rol", usuario.getRol().getNombre());
        variables.put("pendiente", !usuario.isHabilitado());
        return variables;
    }

    private String fecha(Instant instante) {
        return instante == null ? "" : FORMATO_FECHA.format(instante.atZone(zona));
    }

    private static String nombre(Usuario usuario) {
        return ((usuario.getNombres() == null ? "" : usuario.getNombres()) + " "
                + (usuario.getApellidos() == null ? "" : usuario.getApellidos())).trim();
    }
}
