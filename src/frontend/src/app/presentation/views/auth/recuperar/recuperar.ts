import { Component, DestroyRef, afterNextRender, computed, inject, signal } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { RegistroService } from '../../../../core/auth/registro.service';
import { APP_VERSION } from '../../../../core/config/app-version';
import { BrandLogo } from '../../../../shared/components/brand-logo/brand-logo';
import { Button } from '../../../../shared/components/button/button';
import { Card } from '../../../../shared/components/card/card';
import { Input } from '../../../../shared/components/input/input';
import { LucideArrowLeft, LucideCircleCheck, LucideClock, LucideMail } from '../../../../shared/icons/lucide-icons';
import { extractApiErrorMessage } from '../../../../shared/utils/api-error.util';

type Paso = 'correo' | 'codigo' | 'listo';

const ESPERA_REENVIO = 30;

const passwordsIguales = (grupo: AbstractControl): ValidationErrors | null => {
  const nueva = grupo.get('nueva')?.value;
  const confirmar = grupo.get('confirmar')?.value;
  return nueva && confirmar && nueva !== confirmar ? { distintas: true } : null;
};

/**
 * "Olvidé mi contraseña" desde el login (mejora 2026-11-12): código al correo
 * (sin guardarlo, vence en REGISTRO_CODIGO_MINUTOS) y contraseña nueva. El
 * backend responde igual exista o no la cuenta.
 */
@Component({
  selector: 'app-recuperar',
  imports: [ReactiveFormsModule, RouterLink, BrandLogo, Button, Card, Input, LucideArrowLeft, LucideCircleCheck, LucideClock, LucideMail],
  templateUrl: './recuperar.html',
  styleUrls: ['../login/login.css', '../registro/registro.css'],
})
export class Recuperar {
  private readonly registroService = inject(RegistroService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly version = APP_VERSION;
  protected readonly paso = signal<Paso>('correo');
  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  private token: string | null = null;
  private vence = 0;
  private enviadoEn = 0;
  private readonly ahora = signal(Date.now());

  protected readonly restante = computed(() => Math.max(0, Math.ceil((this.vence - this.ahora()) / 1000)));
  protected readonly vencido = computed(() => this.paso() === 'codigo' && this.restante() === 0);
  protected readonly reenvioEn = computed(() =>
    Math.max(0, ESPERA_REENVIO - Math.floor((this.ahora() - this.enviadoEn) / 1000)),
  );
  protected readonly restanteTexto = computed(() => {
    const s = this.restante();
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  });

  protected readonly correoForm = new FormGroup({
    email: new FormControl(this.route.snapshot.queryParamMap.get('email') ?? '', {
      nonNullable: true,
      validators: [Validators.required, Validators.email, Validators.maxLength(255)],
    }),
  });

  protected readonly form = new FormGroup(
    {
      codigo: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(/^\s*\d{6}\s*$/)] }),
      nueva: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), Validators.maxLength(72)],
      }),
      confirmar: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    },
    { validators: passwordsIguales },
  );

  constructor() {
    // Solo en el navegador: la ruta se prerenderiza.
    const destroyRef = inject(DestroyRef);
    afterNextRender(() => {
      const reloj = setInterval(() => this.ahora.set(Date.now()), 1000);
      destroyRef.onDestroy(() => clearInterval(reloj));
    });
  }

  protected get email(): string {
    return this.correoForm.controls.email.value.trim().toLowerCase();
  }

  protected enviarCodigo(): void {
    if (this.correoForm.invalid || this.enviando()) {
      this.correoForm.markAllAsTouched();
      return;
    }
    this.error.set(null);
    this.enviando.set(true);
    this.registroService.enviarCodigoRecuperacion(this.email).subscribe({
      next: (respuesta) => {
        this.token = respuesta.token_verificacion;
        this.enviadoEn = Date.now();
        this.vence = this.enviadoEn + respuesta.expira_en_segundos * 1000;
        this.ahora.set(Date.now());
        this.aviso.set(respuesta.mensaje);
        this.form.controls.codigo.reset('');
        this.enviando.set(false);
        this.paso.set('codigo');
      },
      error: (error: unknown) => {
        this.enviando.set(false);
        this.error.set(extractApiErrorMessage(error));
      },
    });
  }

  protected cambiarCorreo(): void {
    this.token = null;
    this.error.set(null);
    this.paso.set('correo');
  }

  protected restablecer(): void {
    if (this.vencido()) {
      this.error.set('El código venció. Solicita uno nuevo.');
      return;
    }
    if (this.form.invalid || this.enviando() || !this.token) {
      this.form.markAllAsTouched();
      return;
    }
    this.error.set(null);
    this.enviando.set(true);
    const { codigo, nueva } = this.form.getRawValue();
    this.registroService
      .recuperarPassword({ token_verificacion: this.token, codigo: codigo.trim(), password_nueva: nueva })
      .subscribe({
        next: () => {
          this.enviando.set(false);
          this.token = null;
          this.paso.set('listo');
        },
        error: (error: unknown) => {
          this.enviando.set(false);
          this.error.set(extractApiErrorMessage(error));
        },
      });
  }

  protected irAlLogin(): void {
    this.router.navigate(['/'], { queryParams: { email: this.email } });
  }

  protected errorDe(campo: 'codigo' | 'nueva' | 'confirmar'): string | null {
    const control = this.form.controls[campo];
    if (!control.touched) return null;
    if (campo === 'confirmar' && this.form.hasError('distintas')) return 'Las contraseñas no coinciden';
    if (control.valid) return null;
    switch (campo) {
      case 'codigo':
        return 'Ingresa los 6 dígitos que recibiste';
      case 'nueva':
        return 'Entre 8 y 72 caracteres';
      default:
        return 'Repite la contraseña nueva';
    }
  }
}
