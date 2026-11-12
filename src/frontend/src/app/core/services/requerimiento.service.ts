import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../config/api-config';
import { ImpactoEliminacionResponse } from '../models/eliminacion.model';
import { GenerarOrdenRequest, OrdenResponse } from '../models/orden.model';
import {
  HistorialRequerimientoResponse,
  RequerimientoRequest,
  RequerimientoResponse,
} from '../models/requerimiento.model';

/**
 * CRUD real de Requerimiento (RequerimientoController) + generación de OT
 * (RequerimientoController.generarOrdenDesdeRequerimiento). El PUT genérico
 * solo mueve entre Pendiente/En revisión; Aprobado/Rechazado se alcanzan
 * exclusivamente vía AprobacionService.
 */
@Injectable({ providedIn: 'root' })
export class RequerimientoService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  listar(): Observable<RequerimientoResponse[]> {
    return this.http.get<RequerimientoResponse[]>(`${this.apiBaseUrl}/requerimientos`);
  }

  /** CSV con lo que el usuario ve en el listado (GET /requerimientos/exportar, requiere el permiso .read). */
  exportar(): Observable<Blob> {
    return this.http.get(`${this.apiBaseUrl}/requerimientos/exportar`, { responseType: 'blob' });
  }

  obtener(id: string): Observable<RequerimientoResponse> {
    return this.http.get<RequerimientoResponse>(`${this.apiBaseUrl}/requerimientos/${id}`);
  }

  crear(request: RequerimientoRequest): Observable<RequerimientoResponse> {
    return this.http.post<RequerimientoResponse>(`${this.apiBaseUrl}/requerimientos`, request);
  }

  editar(id: string, request: RequerimientoRequest): Observable<RequerimientoResponse> {
    return this.http.put<RequerimientoResponse>(`${this.apiBaseUrl}/requerimientos/${id}`, request);
  }

  /** Qué más se eliminaría en cascada (para la confirmación). */
  impactoEliminacion(id: string): Observable<ImpactoEliminacionResponse> {
    return this.http.get<ImpactoEliminacionResponse>(`${this.apiBaseUrl}/requerimientos/${id}/impacto-eliminacion`);
  }

  eliminar(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiBaseUrl}/requerimientos/${id}`);
  }

  /** POST /requerimientos/{id}/generar-orden — solo válido si el Requerimiento
   * está Aprobado; el backend lo valida igual (409 si no). */
  generarOrden(id: string, request: GenerarOrdenRequest): Observable<OrdenResponse> {
    return this.http.post<OrdenResponse>(`${this.apiBaseUrl}/requerimientos/${id}/generar-orden`, request);
  }

  /** Historial de un Requerimiento (filtrado en el backend por
   * id_requerimiento). Requiere historial_requerimiento.read. */
  listarHistorial(idRequerimiento: string): Observable<HistorialRequerimientoResponse[]> {
    return this.http.get<HistorialRequerimientoResponse[]>(`${this.apiBaseUrl}/historial-requerimientos`, { params: { id_requerimiento: idRequerimiento } });
  }
}
