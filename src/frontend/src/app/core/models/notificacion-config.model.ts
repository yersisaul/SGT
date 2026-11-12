/** Contrato de ConfiguracionNotificacionController (GET/PUT /api/configuracion/notificaciones). */

export type EventoNotificacion = 'REGISTRO_USUARIO' | 'NUEVA_SOLICITUD' | 'REQUERIMIENTO_POR_APROBAR';

export interface RolResumen {
  id_rol: string;
  nombre: string;
}

export interface EventoNotificacionConfig {
  evento: EventoNotificacion;
  etiqueta: string;
  descripcion: string;
  roles: RolResumen[];
  fecha_modificacion: string | null;
  modificado_por: string | null;
}

export interface ConfiguracionNotificacionResponse {
  eventos: EventoNotificacionConfig[];
  roles_disponibles: RolResumen[];
}

export interface ConfiguracionNotificacionRequest {
  eventos: { evento: EventoNotificacion; id_roles: string[] }[];
}
