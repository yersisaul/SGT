import { Component, ElementRef, HostListener, computed, inject, input, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CambiarPassword } from '../../../shared/components/cambiar-password/cambiar-password';
import { LucideBell, LucideKeyRound, LucideLogOut, LucideMenu } from '../../../shared/icons/lucide-icons';

import { AuthService } from '../../../core/auth/auth.service';
import { NotificacionStreamService } from '../../../core/services/notificacion-stream.service';

@Component({
  selector: 'app-header',
  imports: [RouterLink, CambiarPassword, LucideBell, LucideKeyRound, LucideLogOut, LucideMenu],
  templateUrl: './header.html',
  styleUrl: './header.css',
})
export class Header {
  private readonly authService = inject(AuthService);
  private readonly stream = inject(NotificacionStreamService);
  private readonly host = inject(ElementRef<HTMLElement>);

  readonly toggleSidebar = output<void>();
  /** En el panel del sitio web no se muestran los avisos de órdenes. */
  readonly mostrarAvisos = input(true);

  readonly user = this.authService.user;

  /** La campana lleva a Órdenes: solo si el menú Órdenes está visible. */
  readonly puedeVerOrdenes = computed(() => this.mostrarAvisos() && this.authService.puedeOperarModulo('ordenes'));
  /** Mismo contador que el badge del menú (cola + asignadas sin confirmar, vía SSE). */
  readonly pendientes = this.stream.pendientes;
  readonly bellLabel = computed(() => {
    const total = this.pendientes();
    if (total === 0) return 'Notificaciones: sin órdenes pendientes';
    return `Notificaciones: ${total} ${total === 1 ? 'orden pendiente' : 'órdenes pendientes'} de acción`;
  });
  /** Menú de la cuenta (clic en el nombre): cambiar contraseña y cerrar sesión. */
  readonly menuAbierto = signal(false);
  readonly cambiandoPassword = signal(false);

  toggleMenu(): void {
    this.menuAbierto.update((abierto) => !abierto);
  }

  abrirCambioPassword(): void {
    this.menuAbierto.set(false);
    this.cambiandoPassword.set(true);
  }

  logout(): void {
    this.menuAbierto.set(false);
    this.authService.logout();
  }

  @HostListener('document:click', ['$event'])
  protected cerrarAlHacerClicFuera(event: MouseEvent): void {
    if (this.menuAbierto() && !this.host.nativeElement.querySelector('.user-menu')?.contains(event.target as Node)) {
      this.menuAbierto.set(false);
    }
  }

  @HostListener('document:keydown.escape')
  protected cerrarConEscape(): void {
    this.menuAbierto.set(false);
  }

  readonly initials = computed(() => {
    const user = this.user();
    if (!user) return '';
    return `${user.nombres.charAt(0)}${user.apellidos.charAt(0)}`.toUpperCase();
  });
}
