package cfbd.co.sgt.dto;

/**
 * Resultado del registro: ACTIVA (correo de la organización, ya puede
 * ingresar) o PENDIENTE_APROBACION (correo externo, espera a un administrador).
 */
public record RegistroUsuarioResponse(String estado, String email, String mensaje) {

    public static final String ACTIVA = "ACTIVA";
    public static final String PENDIENTE_APROBACION = "PENDIENTE_APROBACION";
}
