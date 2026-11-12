package cfbd.co.sgt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Paso 2 del registro desde el login. El email no viaja aquí: sale del token
 * verificado, así no se puede cambiar por otro distinto del que recibió el
 * código. Rol y habilitación los decide el servidor según el dominio.
 */
public record RegistroUsuarioRequest(

        @NotBlank(message = "Falta el token de verificación")
        @Size(max = 2000)
        String token_verificacion,

        @NotBlank(message = "El código es obligatorio")
        @Pattern(regexp = "\\s*\\d{6}\\s*", message = "El código tiene 6 dígitos")
        String codigo,

        @NotBlank(message = "Los nombres son obligatorios")
        @Size(max = 100, message = "Los nombres no pueden superar 100 caracteres")
        String nombres,

        @NotBlank(message = "Los apellidos son obligatorios")
        @Size(max = 100, message = "Los apellidos no pueden superar 100 caracteres")
        String apellidos,

        // BCrypt solo usa los primeros 72 bytes de la contraseña.
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password) {
}
