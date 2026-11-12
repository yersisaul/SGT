import { Component, DestroyRef, computed, effect, inject, input, output, signal } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';

import { RegistroService } from '../../../core/auth/registro.service';
import { MetodoCambioPassword } from '../../../core/models/auth.model';
import { LucideClock, LucideKeyRound, LucideMail } from '../../icons/lucide-icons';
import { NotificationService } from '../../services/notification.service';
import { extractApiErrorMessage } from '../../utils/api-error.util';
import { Button } from '../button/button';
import { Dialog } from '../dialog/dialog';
import { Input } from '../input/input';

const ESPERA_REENVIO = 30;

const passwordsIguales = (grupo: AbstractControl): ValidationErrors | null => {
  const nueva = grupo.get('nueva')?.value;
  const confirmar = grupo.get('confirmar')?.value;
  return nueva && confirmar && nueva !== confirmar ? { distintas: true } : null;
};

/**
 * Cambio de contraseña del usuario autenticado (mejora 2026-11-12). Verifica
 * la identidad con la contraseña actual (por defecto) o con un código que se
 * envía a su correo; solo con uno de los dos correctos se guarda la nueva.
 */
@Component({
  selector: 'app-cambiar-password',
  imports: [ReactiveFormsModule, Button, Dialog, Input, LucideClock, LucideKeyRound, LucideMail],
  templateUrl: './cambiar-password.html',
  styleUrl: './cambiar-password.css',
})
export class CambiarPassword {
  private readonly registroService = inject(RegistroService);
  private readonly notifications = inject(NotificationService);

  readonly open = input(false);
  readonly email = input('');
  readonly closed = output<void>();

  protected readonly metodo = signal<MetodoCambioPassword>('PASSWORD_ACTUAL');
  protected readonly enviando = signal(false);
  protected readonly enviandoCodigo = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  private token: string | null = null;
  private vence = 0;
  private enviadoEn = 0;
  private readonly ahora = signal(Date.now());
  protected readonly codigoEnviado = signal(false);

  protected readonly restante = computed(() => Math.max(0, Math.ceil((this.vence - this.ahora()) / 1000)));
  protected readonly vencido = computed(() => this.codigoEnviado() && this.restante() === 0);
  protected readonly reenvioEn = computed(() =>
    Math.max(0, ESPERA_REENVIO - Math.floor((this.ahora() - this.enviadoEn) / 1000)),
  );
  protected readonly restanteTexto = computed(() => {
    const s = this.restante();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  });

  protected readonly form = new FormGroup(
    {
      actual: new FormControl('', { nonNullable: true }),
      codigo: new FormControl('', { nonNullable: true }),
      nueva: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), Validators.maxLength(72)],
      }),
      confirmar: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    },
    { validators: passwordsIguales },
  );

  constructor() {
    // El reloj solo corre mientras el diálogo está abierto (y nunca en el prerender: solo se abre en el navegador).
    let reloj: ReturnType<typeof setInterval> | null = null;
    const detener = () => {
      if (reloj) clearInterval(reloj);
      reloj = null;
    };
    effect(() => {
      if (this.open()) {
        this.reiniciar();
        reloj ??= setInterval(() => this.ahora.set(Date.now()), 1000);
      } else {
        detener();
      }
    });
    inject(DestroyRef).onDestroy(detener);
  }

  protected elegir(metodo: MetodoCambioPassword): void {
    if (this.enviando()) return;
    this.metodo.set(metodo);
    this.error.set(null);
  }

  protected enviarCodigo(): void {
    if (this.enviandoCodigo()) return;
    this.error.set(null);
    this.enviandoCodigo.set(true);
    this.registroService.enviarCodigoCambioPassword().subscribe({
      next: (respuesta) => {
        this.token = respuesta.token_verificacion;
        this.enviadoEn = Date.now();
        this.vence = this.enviadoEn + respuesta.expira_en_segundos * 1000;
        this.ahora.set(Date.now());
        this.aviso.set(respuesta.mensaje);
        this.codigoEnviado.set(true);
        this.form.controls.codigo.reset('');
        this.enviandoCodigo.set(false);
      },
      error: (error: unknown) => {
        this.enviandoCodigo.set(false);
        this.error.set(extractApiErrorMessage(error));
      },
    });
  }

  protected guardar(): void {
    if (this.enviando()) return;
    this.form.markAllAsTouched();
    const { actual, codigo, nueva } = this.form.getRawValue();
    const porCodigo = this.metodo() === 'CODIGO';
    if (porCodigo && (!this.token || this.vencido())) {
      this.error.set(this.vencido() ? 'El código venció. Solicita uno nuevo.' : 'Primero solicita el código.');
      return;
    }
    if (this.verificacionInvalida() || this.form.invalid) return;

    this.error.set(null);
    this.enviando.set(true);
    const request = porCodigo
      ? { metodo: 'CODIGO' as const, token_verificacion: this.token!, codigo: codigo.trim(), password_nueva: nueva }
      : { metodo: 'PASSWORD_ACTUAL' as const, password_actual: actual, password_nueva: nueva };
    this.registroService.cambiarPassword(request).subscribe({
      next: (respuesta) => {
        this.enviando.set(false);
        this.notifications.success(respuesta.message);
        this.cerrar();
      },
      error: (error: unknown) => {
        this.enviando.set(false);
        this.error.set(extractApiErrorMessage(error));
      },
    });
  }

  protected cerrar(): void {
    if (this.enviando()) return;
    this.closed.emit();
  }

  /** Error del campo de verificación del método elegido (contraseña actual o código). */
  protected errorVerificacion(): string | null {
    const control = this.metodo() === 'CODIGO' ? this.form.controls.codigo : this.form.controls.actual;
    if (!control.touched) return null;
    return this.verificacionInvalida()
      ? this.metodo() === 'CODIGO'
        ? 'Ingresa los 6 dígitos que recibiste'
        : 'Ingresa tu contraseña actual'
      : null;
  }

  protected errorDe(campo: 'nueva' | 'confirmar'): string | null {
    const control = this.form.controls[campo];
    if (!control.touched) return null;
    if (campo === 'confirmar' && this.form.hasError('distintas')) return 'Las contraseñas no coinciden';
    if (control.valid) return null;
    return campo === 'nueva' ? 'Entre 8 y 72 caracteres' : 'Repite la contraseña nueva';
  }

  private verificacionInvalida(): boolean {
    const { actual, codigo } = this.form.getRawValue();
    return this.metodo() === 'CODIGO' ? !/^\s*\d{6}\s*$/.test(codigo) : actual.length === 0;
  }

  private reiniciar(): void {
    this.metodo.set('PASSWORD_ACTUAL');
    this.form.reset();
    this.token = null;
    this.codigoEnviado.set(false);
    this.error.set(null);
    this.aviso.set(null);
    this.enviando.set(false);
    this.enviandoCodigo.set(false);
  }
}
