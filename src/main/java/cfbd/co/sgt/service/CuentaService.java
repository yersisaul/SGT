package cfbd.co.sgt.service;

import cfbd.co.sgt.dto.CambioPasswordRequest;
import cfbd.co.sgt.dto.CodigoRegistroRequest;
import cfbd.co.sgt.dto.CodigoRegistroResponse;
import cfbd.co.sgt.dto.RecuperarPasswordRequest;

/** Operaciones del usuario autenticado sobre su propia cuenta (mejora 2026-11-12). */
public interface CuentaService {

    /** Envía un código al correo del usuario autenticado para verificar el cambio de contraseña. */
    CodigoRegistroResponse enviarCodigoCambioPassword();

    /** Cambia la contraseña tras verificar la actual o el código enviado al correo. */
    void cambiarPassword(CambioPasswordRequest request);

    /**
     * "Olvidé mi contraseña" (público): responde igual exista o no la cuenta;
     * solo si existe se envía el código, en segundo plano.
     */
    CodigoRegistroResponse enviarCodigoRecuperacion(CodigoRegistroRequest request);

    /** Restablece la contraseña con el código recibido en el correo. */
    void recuperarPassword(RecuperarPasswordRequest request);
}
