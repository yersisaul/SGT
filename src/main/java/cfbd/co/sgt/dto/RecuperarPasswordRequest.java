package cfbd.co.sgt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * "Olvidé mi contraseña" desde el login (paso 2). El email sale del token
 * verificado, no del body.
 */
public record RecuperarPasswordRequest(

        @NotBlank(message = "Falta el token de verificación")
        @Size(max = 2000)
        String token_verificacion,

        @NotBlank(message = "El código es obligatorio")
        @Pattern(regexp = "\\s*\\d{6}\\s*", message = "El código tiene 6 dígitos")
        String codigo,

        // BCrypt solo usa los primeros 72 bytes de la contraseña.
        @NotBlank(message = "La contraseña nueva es obligatoria")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password_nueva) {
}
