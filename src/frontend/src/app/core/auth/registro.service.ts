import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../config/api-config';
import {
  CambioPasswordRequest,
  CodigoRegistroRequest,
  CodigoRegistroResponse,
  RecuperarPasswordRequest,
  RegistroUsuarioRequest,
  RegistroUsuarioResponse,
} from '../models/auth.model';

/**
 * Verificación por código de correo: registro desde el login (endpoints
 * públicos de AuthController) y cambio de contraseña propio (CuentaController).
 */
@Injectable({ providedIn: 'root' })
export class RegistroService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  enviarCodigo(request: CodigoRegistroRequest): Observable<CodigoRegistroResponse> {
    return this.http.post<CodigoRegistroResponse>(`${this.apiBaseUrl}/auth/registro/codigo`, request);
  }

  registrar(request: RegistroUsuarioRequest): Observable<RegistroUsuarioResponse> {
    return this.http.post<RegistroUsuarioResponse>(`${this.apiBaseUrl}/auth/registro`, request);
  }

  /** Envía un código al correo de la cuenta autenticada. */
  enviarCodigoCambioPassword(): Observable<CodigoRegistroResponse> {
    return this.http.post<CodigoRegistroResponse>(`${this.apiBaseUrl}/auth/password/codigo`, {});
  }

  /** "Olvidé mi contraseña": misma respuesta exista o no la cuenta. */
  enviarCodigoRecuperacion(email: string): Observable<CodigoRegistroResponse> {
    return this.http.post<CodigoRegistroResponse>(`${this.apiBaseUrl}/auth/password/recuperar/codigo`, { email });
  }

  recuperarPassword(request: RecuperarPasswordRequest): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.apiBaseUrl}/auth/password/recuperar`, request);
  }

  cambiarPassword(request: CambioPasswordRequest): Observable<{ message: string }> {
    return this.http.put<{ message: string }>(`${this.apiBaseUrl}/auth/password`, request);
  }
}
