package cfbd.co.sgt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cambio de contraseña del usuario autenticado (mejora 2026-11-12). Se
 * identifica de una de dos formas: PASSWORD_ACTUAL (por defecto) o CODIGO
 * enviado a su correo; el Service exige los campos del método elegido.
 */
public record CambioPasswordRequest(

        @NotNull(message = "Elige cómo verificar tu identidad")
        Metodo metodo,

        @Size(max = 72)
        String password_actual,

        @Size(max = 2000)
        String token_verificacion,

        @Size(max = 12)
        String codigo,

        // BCrypt solo usa los primeros 72 bytes de la contraseña.
        @NotBlank(message = "La contraseña nueva es obligatoria")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password_nueva) {

    public enum Metodo {
        PASSWORD_ACTUAL, CODIGO
    }
}
