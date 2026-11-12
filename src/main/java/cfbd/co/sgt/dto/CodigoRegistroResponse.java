package cfbd.co.sgt.dto;

/**
 * Token firmado que acompaña al código enviado por correo (no contiene el
 * código). El cliente lo devuelve en POST /api/auth/registro.
 */
public record CodigoRegistroResponse(String token_verificacion, long expira_en_segundos, String mensaje) {
}
