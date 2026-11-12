package cfbd.co.sgt.model;

import java.util.List;

/**
 * Hitos del proceso de atención que envían correo a los usuarios de uno o
 * varios roles configurables desde "Configuraciones" (mejora 2026-11-12). Los
 * avisos de OT a Operaciones no están aquí: van a los miembros de la
 * especialidad que recibe la OT (CorreoOrdenListener).
 */
public enum EventoNotificacion {
    REGISTRO_USUARIO("Registro de nuevos usuarios",
            "Cuando alguien crea su cuenta desde el login. Si el correo es externo, la cuenta espera aprobación.",
            List.of("Jefatura", "Administrador", "Administración")),
    NUEVA_SOLICITUD("Nueva solicitud",
            "Cuando se registra una Solicitud de atención que debe revisar y clasificar.",
            List.of("Despachador")),
    REQUERIMIENTO_POR_APROBAR("Requerimiento por aprobar",
            "Cuando se crea un Requerimiento fuera de contrato y cuando supera su SLA de decisión.",
            List.of("Jefatura", "Administrador", "Administración"));

    private final String etiqueta;
    private final String descripcion;
    /** Roles que se asignan la primera vez, si existen con ese nombre exacto. */
    private final List<String> rolesPorDefecto;

    EventoNotificacion(String etiqueta, String descripcion, List<String> rolesPorDefecto) {
        this.etiqueta = etiqueta;
        this.descripcion = descripcion;
        this.rolesPorDefecto = rolesPorDefecto;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public String descripcion() {
        return descripcion;
    }

    public List<String> rolesPorDefecto() {
        return rolesPorDefecto;
    }
}
