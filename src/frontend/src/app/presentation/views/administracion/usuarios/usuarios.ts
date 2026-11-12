import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  LucideCircleAlert,
  LucidePencil,
  LucidePlus,
  LucideSearch,
  LucideTrash,
  LucideUserCheck,
} from '../../../../shared/icons/lucide-icons';
import { forkJoin } from 'rxjs';

import { AuthService } from '../../../../core/auth/auth.service';
import { RolCatalogo } from '../../../../core/models/catalogo.model';
import { UsuarioResponse } from '../../../../core/models/usuario.model';
import { ArchivoService } from '../../../../core/services/archivo.service';
import { CatalogoService } from '../../../../core/services/catalogo.service';
import { UsuarioService } from '../../../../core/services/usuario.service';
import { Badge } from '../../../../shared/components/badge/badge';
import { Button } from '../../../../shared/components/button/button';
import { Dialog } from '../../../../shared/components/dialog/dialog';
import { Spinner } from '../../../../shared/components/spinner/spinner';
import { NotificationService } from '../../../../shared/services/notification.service';
import { extractApiErrorMessage } from '../../../../shared/utils/api-error.util';
import { Formulario, UsuarioFormSubmit } from './components/formulario/formulario';

type DialogMode = 'create' | 'edit' | null;
/** "pendientes": cuentas deshabilitadas, p. ej. registros con correo externo que esperan aprobación. */
type Bandeja = 'todos' | 'pendientes';

@Component({
  selector: 'app-usuarios',
  imports: [
    FormsModule,
    Badge,
    Button,
    Dialog,
    Spinner,
    Formulario,
    LucidePlus,
    LucideSearch,
    LucidePencil,
    LucideTrash,
    LucideCircleAlert,
    LucideUserCheck,
  ],
  templateUrl: './usuarios.html',
  styleUrl: './usuarios.css',
})
export class Usuarios {
  private readonly authService = inject(AuthService);
  private readonly usuarioService = inject(UsuarioService);
  private readonly archivoService = inject(ArchivoService);
  private readonly catalogoService = inject(CatalogoService);
  private readonly notifications = inject(NotificationService);

  protected readonly canCreate = this.authService.hasPermission('usuario.create');
  protected readonly canUpdate = this.authService.hasPermission('usuario.update');
  protected readonly canDelete = this.authService.hasPermission('usuario.delete');
  protected readonly currentUserId = computed(() => this.authService.user()?.id ?? null);

  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  private readonly usuarios = signal<UsuarioResponse[]>([]);
  protected readonly roles = signal<RolCatalogo[]>([]);

  protected readonly searchTerm = signal('');
  protected readonly bandeja = signal<Bandeja>('todos');
  protected readonly aprobando = signal<string | null>(null);

  protected readonly pendientes = computed(() => this.usuarios().filter((u) => u.habilitado === false));

  protected readonly filtrados = computed(() => {
    const term = this.searchTerm().trim().toLowerCase();
    const base = this.bandeja() === 'pendientes' ? this.pendientes() : this.usuarios();
    if (!term) return base;
    return base.filter(
      (item) =>
        item.email.toLowerCase().includes(term) ||
        item.nombres.toLowerCase().includes(term) ||
        item.apellidos.toLowerCase().includes(term),
    );
  });

  protected readonly dialogMode = signal<DialogMode>(null);
  protected readonly dialogTarget = signal<UsuarioResponse | null>(null);
  protected readonly formSubmitting = signal(false);

  protected readonly confirmTarget = signal<UsuarioResponse | null>(null);
  protected readonly deleteSubmitting = signal(false);
  protected readonly deleteError = signal<string | null>(null);

  constructor() {
    this.loadAll();
  }

  protected reload(): void {
    this.loadAll();
  }

  protected openCreate(): void {
    this.dialogMode.set('create');
    this.dialogTarget.set(null);
  }

  protected openEdit(usuario: UsuarioResponse): void {
    if (!this.canUpdate) return;
    this.dialogMode.set('edit');
    this.dialogTarget.set(usuario);
  }

  protected closeDialog(): void {
    this.dialogMode.set(null);
    this.dialogTarget.set(null);
  }

  protected handleFormSubmit(submission: UsuarioFormSubmit): void {
    this.formSubmitting.set(true);
    const { request, archivo, eliminarArchivo } = submission;
    const esCreacion = this.dialogMode() === 'create';

    const guardar$ = esCreacion
      ? this.usuarioService.crear(request)
      : this.usuarioService.editar(this.dialogTarget()!.id_usuario, request);

    guardar$.subscribe({
      next: (entidad) => this.gestionarArchivoYFinalizar(entidad, archivo, eliminarArchivo, esCreacion),
      error: () => this.formSubmitting.set(false),
    });
  }

  private gestionarArchivoYFinalizar(
    entidad: UsuarioResponse,
    archivo: File | null,
    eliminarArchivo: boolean,
    esCreacion: boolean,
  ): void {
    const finalizar = (actualizado: UsuarioResponse) => {
      this.usuarios.update((lista) =>
        esCreacion
          ? [...lista, actualizado]
          : lista.map((u) => (u.id_usuario === actualizado.id_usuario ? actualizado : u)),
      );
      this.formSubmitting.set(false);
      this.closeDialog();
      this.notifications.success(esCreacion ? 'Usuario creado correctamente.' : 'Usuario actualizado correctamente.');
    };

    if (archivo) {
      this.archivoService.subir<UsuarioResponse>('usuarios', entidad.id_usuario, archivo).subscribe({
        next: finalizar,
        error: () => {
          this.notifications.error('El usuario se guardó, pero no se pudo subir la foto.');
          finalizar(entidad);
        },
      });
      return;
    }

    if (eliminarArchivo) {
      this.archivoService.eliminar<UsuarioResponse>('usuarios', entidad.id_usuario).subscribe({
        next: finalizar,
        error: () => finalizar(entidad),
      });
      return;
    }

    finalizar(entidad);
  }

  /** Habilita una cuenta pendiente: desde ese momento puede iniciar sesión. */
  protected aprobar(usuario: UsuarioResponse): void {
    if (!this.canUpdate || this.aprobando()) return;
    this.aprobando.set(usuario.id_usuario);
    this.usuarioService.cambiarHabilitacion(usuario.id_usuario, true).subscribe({
      next: (actualizado) => {
        this.usuarios.update((lista) => lista.map((u) => (u.id_usuario === actualizado.id_usuario ? actualizado : u)));
        this.aprobando.set(null);
        this.notifications.success(`${usuario.nombres} ${usuario.apellidos} ya puede iniciar sesión.`);
      },
      error: () => this.aprobando.set(null),
    });
  }

  protected requestDelete(usuario: UsuarioResponse): void {
    if (usuario.id_usuario === this.currentUserId()) return;
    this.confirmTarget.set(usuario);
    this.deleteError.set(null);
  }

  protected cancelDelete(): void {
    if (this.deleteSubmitting()) return;
    this.confirmTarget.set(null);
    this.deleteError.set(null);
  }

  protected confirmDeleteAction(): void {
    const target = this.confirmTarget();
    if (!target) return;

    this.deleteSubmitting.set(true);
    this.deleteError.set(null);
    this.usuarioService.eliminar(target.id_usuario).subscribe({
      next: () => {
        this.usuarios.update((lista) => lista.filter((u) => u.id_usuario !== target.id_usuario));
        this.deleteSubmitting.set(false);
        this.confirmTarget.set(null);
        this.notifications.success('Usuario eliminado correctamente.');
      },
      error: (error: unknown) => {
        this.deleteSubmitting.set(false);
        this.deleteError.set(extractApiErrorMessage(error));
      },
    });
  }

  private loadAll(): void {
    this.loading.set(true);
    this.loadError.set(null);
    forkJoin({
      usuarios: this.usuarioService.listar(),
      roles: this.catalogoService.getRoles(),
    }).subscribe({
      next: ({ usuarios, roles }) => {
        this.usuarios.set(usuarios);
        this.roles.set(roles);
        this.loading.set(false);
      },
      error: () => {
        this.loadError.set('No se pudieron cargar los usuarios.');
        this.loading.set(false);
      },
    });
  }
}
