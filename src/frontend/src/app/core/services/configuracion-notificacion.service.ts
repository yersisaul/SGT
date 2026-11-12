import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../config/api-config';
import {
  ConfiguracionNotificacionRequest,
  ConfiguracionNotificacionResponse,
} from '../models/notificacion-config.model';

/** Roles que reciben el correo de cada hito (sla.read / sla.update, misma pantalla que los SLA). */
@Injectable({ providedIn: 'root' })
export class ConfiguracionNotificacionService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  listar(): Observable<ConfiguracionNotificacionResponse> {
    return this.http.get<ConfiguracionNotificacionResponse>(`${this.apiBaseUrl}/configuracion/notificaciones`);
  }

  actualizar(request: ConfiguracionNotificacionRequest): Observable<ConfiguracionNotificacionResponse> {
    return this.http.put<ConfiguracionNotificacionResponse>(`${this.apiBaseUrl}/configuracion/notificaciones`, request);
  }
}
