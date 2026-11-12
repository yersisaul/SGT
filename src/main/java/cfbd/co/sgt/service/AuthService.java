package cfbd.co.sgt.service;

import cfbd.co.sgt.dto.AuthResponse;
import cfbd.co.sgt.dto.CodigoRegistroRequest;
import cfbd.co.sgt.dto.CodigoRegistroResponse;
import cfbd.co.sgt.dto.LoginRequest;
import cfbd.co.sgt.dto.RegistroClienteRequest;
import cfbd.co.sgt.dto.RegistroUsuarioRequest;
import cfbd.co.sgt.dto.RegistroUsuarioResponse;

public interface AuthService {
    AuthResponse login(LoginRequest request);

    /** Crea un usuario "Cliente" deshabilitado; si el email ya existe no hace nada. */
    void registrarCliente(RegistroClienteRequest request);

    /** Paso 1 del registro desde el login: envía un código al correo y devuelve el token que lo acompaña. */
    CodigoRegistroResponse enviarCodigoRegistro(CodigoRegistroRequest request);

    /**
     * Paso 2: con el código correcto crea la cuenta. Correo del dominio de la
     * organización → Operaciones habilitado; externo → Cliente pendiente de aprobación.
     */
    RegistroUsuarioResponse registrarUsuario(RegistroUsuarioRequest request);
}
