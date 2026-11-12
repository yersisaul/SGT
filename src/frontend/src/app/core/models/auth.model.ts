/** Contratos reales de POST /api/auth/login (ver AuthController/AuthServiceImpl del backend). */

export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  id: string;
  email: string;
  nombres: string;
  apellidos: string;
  role: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string | null;
  user: LoginResponse;
}

/** Claims del JWT emitidas por JwtService (backend): sub, email, rol, permisos, iat, exp. */
export interface DecodedToken {
  sub: string;
  email: string;
  rol: string;
  permisos: string[];
  iat: number;
  exp: number;
}

/**
 * Vista de sesión usada por la UI: combina lo que trae el JWT (autoridad —
 * rol/permisos, siempre vigente) con el perfil que solo devuelve el login
 * (nombres/apellidos, el JWT no los incluye). Se persiste junto al token
 * para sobrevivir un recargo de página.
 */
export interface SessionUser {
  id: string;
  email: string;
  nombres: string;
  apellidos: string;
  rol: string;
  permisos: string[];
}


/** POST /api/auth/registro/codigo (paso 1 del registro desde el login). */
export interface CodigoRegistroRequest {
  email: string;
}

/** El token acompaña al código enviado por correo; no lo contiene. */
export interface CodigoRegistroResponse {
  token_verificacion: string;
  expira_en_segundos: number;
  mensaje: string;
}

/** POST /api/auth/registro (paso 2). El email sale del token, no del body. */
export interface RegistroUsuarioRequest {
  token_verificacion: string;
  codigo: string;
  nombres: string;
  apellidos: string;
  password: string;
}

export type EstadoRegistro = 'ACTIVA' | 'PENDIENTE_APROBACION';

export interface RegistroUsuarioResponse {
  estado: EstadoRegistro;
  email: string;
  mensaje: string;
}

/** PUT /api/auth/password: verificación con la contraseña actual (por defecto) o con un código al correo. */
/** POST /api/auth/password/recuperar ("Olvidé mi contraseña", público). */
export interface RecuperarPasswordRequest {
  token_verificacion: string;
  codigo: string;
  password_nueva: string;
}

export type MetodoCambioPassword = 'PASSWORD_ACTUAL' | 'CODIGO';

export interface CambioPasswordRequest {
  metodo: MetodoCambioPassword;
  password_actual?: string;
  token_verificacion?: string;
  codigo?: string;
  password_nueva: string;
}
