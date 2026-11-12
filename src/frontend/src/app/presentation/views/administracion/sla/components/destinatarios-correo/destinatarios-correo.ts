import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';

import {
  EventoNotificacion,
  EventoNotificacionConfig,
  RolResumen,
} from '../../../../../../core/models/notificacion-config.model';
import { ConfiguracionNotificacionService } from '../../../../../../core/services/configuracion-notificacion.service';
import { Button } from '../../../../../../shared/components/button/button';
import { Spinner } from '../../../../../../shared/components/spinner/spinner';
import { LucideCircleAlert, LucideMail } from '../../../../../../shared/icons/lucide-icons';
import { NotificationService } from '../../../../../../shared/services/notification.service';

/**
 * Roles que reciben el correo de cada hito del proceso (mejora 2026-11-12).
 * Los avisos de OT no se configuran aquí: van siempre a los miembros de la
 * especialidad que recibe la orden.
 */
@Component({
  selector: 'app-destinatarios-correo',
  imports: [DatePipe, Button, Spinner, LucideCircleAlert, LucideMail],
  templateUrl: './destinatarios-correo.html',
  styleUrl: './destinatarios-correo.css',
})
export class DestinatariosCorreo {
  private readonly notificacionService = inject(ConfiguracionNotificacionService);
  private readonly notifications = inject(NotificationService);

  readonly canUpdate = input(false);

  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly saving = signal(false);

  protected readonly eventos = signal<EventoNotificacionConfig[]>([]);
  protected readonly roles = signal<RolResumen[]>([]);
  /** Selección editada por evento (ids de rol). */
  protected readonly borrador = signal<Partial<Record<EventoNotificacion, string[]>>>({});

  protected readonly cambios = computed(() =>
    this.eventos()
      .filter((evento) => this.modificado(evento))
      .map((evento) => ({ evento: evento.evento, id_roles: this.seleccion(evento) })),
  );

  constructor() {
    this.cargar();
  }

  protected seleccion(evento: EventoNotificacionConfig): string[] {
    return this.borrador()[evento.evento] ?? evento.roles.map((rol) => rol.id_rol);
  }

  protected marcado(evento: EventoNotificacionConfig, rol: RolResumen): boolean {
    return this.seleccion(evento).includes(rol.id_rol);
  }

  protected alternar(evento: EventoNotificacionConfig, rol: RolResumen): void {
    const actual = this.seleccion(evento);
    const siguiente = actual.includes(rol.id_rol)
      ? actual.filter((id) => id !== rol.id_rol)
      : [...actual, rol.id_rol];
    this.borrador.update((b) => ({ ...b, [evento.evento]: siguiente }));
  }

  protected modificado(evento: EventoNotificacionConfig): boolean {
    const editado = this.borrador()[evento.evento];
    if (editado === undefined) return false;
    const guardado = evento.roles.map((rol) => rol.id_rol);
    return editado.length !== guardado.length || editado.some((id) => !guardado.includes(id));
  }

  protected descartar(): void {
    this.borrador.set({});
  }

  protected guardar(): void {
    const eventos = this.cambios();
    if (eventos.length === 0 || this.saving()) return;
    this.saving.set(true);
    this.notificacionService.actualizar({ eventos }).subscribe({
      next: (respuesta) => {
        this.eventos.set(respuesta.eventos);
        this.roles.set(respuesta.roles_disponibles);
        this.borrador.set({});
        this.saving.set(false);
        this.notifications.success('Destinatarios de correo actualizados.');
      },
      error: () => this.saving.set(false),
    });
  }

  protected cargar(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.notificacionService.listar().subscribe({
      next: (respuesta) => {
        this.eventos.set(respuesta.eventos);
        this.roles.set(respuesta.roles_disponibles);
        this.borrador.set({});
        this.loading.set(false);
      },
      error: () => {
        this.loadError.set('No se pudo cargar la configuración de correos.');
        this.loading.set(false);
      },
    });
  }
}
